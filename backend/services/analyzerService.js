// Runs the standalone Java analysis engine as a child process.
// The source code is sent as JSON through standard input and the result is read
// as JSON from standard output. No shell is used, so user input can never become a command.

const { spawn, execFile } = require('child_process');
const fs = require('fs');
const path = require('path');

// Fixed location of the analyzer JAR built by Maven (never taken from user input)
const ANALYZER_JAR = path.resolve(__dirname, '..', '..', 'java-analyzer', 'target', 'codeguard-analyzer.jar');
const DEFAULT_TIMEOUT_MS = Number(process.env.ANALYZER_TIMEOUT_MS) || 30000;
const MAX_OUTPUT_BYTES = 5 * 1024 * 1024;
const JVM_OPTIONS = ['-Xmx512m', '-Xss8m', '-XX:+UseSerialGC'];

class AnalyzerError extends Error {
  constructor(message, code, httpStatus) {
    super(message);
    this.name = 'AnalyzerError';
    this.code = code;
    this.httpStatus = httpStatus;
  }
}

/** Uses JAVA_HOME when it is set, otherwise the "java" command from PATH. */
function getJavaCommand() {
  if (process.env.JAVA_HOME) {
    const executable = process.platform === 'win32' ? 'java.exe' : 'java';
    const candidate = path.join(process.env.JAVA_HOME, 'bin', executable);
    if (fs.existsSync(candidate)) {
      return candidate;
    }
  }
  return 'java';
}

/** Parses the analyzer's standard output and checks that it has the expected shape. */
function parseAnalyzerOutput(output) {
  let result;
  try {
    result = JSON.parse(output);
  } catch (error) {
    throw new AnalyzerError('The analyzer returned output that is not valid JSON.', 'INVALID_RESPONSE', 502);
  }
  if (!result || typeof result !== 'object' || typeof result.status !== 'string' || !Array.isArray(result.issues)) {
    throw new AnalyzerError('The analyzer returned JSON in an unexpected format.', 'INVALID_RESPONSE', 502);
  }
  return result;
}

/**
 * Runs the analyzer for one request and resolves with its parsed JSON result.
 * options.command / options.args / options.jarPath exist so tests can replace the Java process.
 */
function runAnalyzer(request, options = {}) {
  const jarPath = options.jarPath || ANALYZER_JAR;
  const timeoutMs = options.timeoutMs || DEFAULT_TIMEOUT_MS;
  const command = options.command || getJavaCommand();
  const args = options.args || [...JVM_OPTIONS, '-jar', jarPath];

  if (!options.args && !fs.existsSync(jarPath)) {
    return Promise.reject(new AnalyzerError(
      'The Java analyzer has not been built yet. Run "npm run build:analyzer" in the project folder.',
      'ANALYZER_NOT_BUILT', 503));
  }

  return new Promise((resolve, reject) => {
    const child = spawn(command, args, { shell: false, windowsHide: true });
    const stdoutChunks = [];
    let stdoutBytes = 0;
    let stderrText = '';
    let finished = false;

    const timer = setTimeout(() => {
      child.kill();
      finish(new AnalyzerError(`The analysis took longer than ${timeoutMs / 1000} seconds and was stopped.`, 'TIMEOUT', 504));
    }, timeoutMs);

    // Settles the promise only once, even if several events fire
    function finish(error, value) {
      if (finished) return;
      finished = true;
      clearTimeout(timer);
      if (error) reject(error);
      else resolve(value);
    }

    child.on('error', (error) => {
      if (error.code === 'ENOENT') {
        finish(new AnalyzerError(
          'Java was not found. Install JDK 17 or newer and add it to PATH (or set JAVA_HOME).', 'JAVA_NOT_FOUND', 503));
      } else {
        finish(new AnalyzerError(`Could not start the analyzer: ${error.message}`, 'ANALYZER_START_FAILED', 500));
      }
    });

    child.stdout.on('data', (chunk) => {
      stdoutBytes += chunk.length;
      if (stdoutBytes > MAX_OUTPUT_BYTES) {
        child.kill();
        finish(new AnalyzerError('The analyzer produced too much output.', 'OUTPUT_TOO_LARGE', 502));
        return;
      }
      stdoutChunks.push(chunk);
    });

    child.stderr.on('data', (chunk) => {
      // Diagnostic messages from Java; kept short and only used for error reports
      if (stderrText.length < 4000) stderrText += chunk.toString();
    });

    child.on('close', (exitCode) => {
      if (finished) return;
      const output = Buffer.concat(stdoutChunks).toString('utf8').trim();
      if (!output) {
        const detail = stderrText.trim().split('\n')[0] || `exit code ${exitCode}`;
        finish(new AnalyzerError(`The analyzer stopped without returning a result (${detail}).`, 'ANALYZER_FAILED', 500));
        return;
      }
      try {
        finish(null, parseAnalyzerOutput(output));
      } catch (error) {
        finish(error);
      }
    });

    // Writing fails if the process already exited; the close handler reports that case
    child.stdin.on('error', () => {});
    child.stdin.end(JSON.stringify(request), 'utf8');
  });
}

/** Checks whether the JAR exists and Java can be started. Used by GET /api/health. */
function checkAnalyzerHealth() {
  const jarFound = fs.existsSync(ANALYZER_JAR);
  return new Promise((resolve) => {
    execFile(getJavaCommand(), ['-version'], { timeout: 10000, windowsHide: true }, (error, stdout, stderr) => {
      const javaAvailable = !error;
      // "java -version" prints to standard error, for example: openjdk version "17.0.2"
      const versionLine = (stderr || stdout || '').split('\n')[0].trim();
      resolve({
        available: jarFound && javaAvailable,
        jarFound,
        javaAvailable,
        javaVersion: javaAvailable ? versionLine : null,
      });
    });
  });
}

module.exports = { runAnalyzer, parseAnalyzerOutput, checkAnalyzerHealth, getJavaCommand, AnalyzerError, ANALYZER_JAR };
