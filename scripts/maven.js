// Runs the Maven Wrapper inside java-analyzer with the given arguments.
// Windows uses mvnw.cmd, macOS and Linux use ./mvnw. Maven itself is downloaded on first use.
const { spawnSync } = require('child_process');
const path = require('path');

const analyzerFolder = path.join(__dirname, '..', 'java-analyzer');
const isWindows = process.platform === 'win32';
const args = process.argv.slice(2); // only fixed arguments from package.json scripts

// On Windows a .cmd file must be started through cmd.exe. The full path is used (and quoted,
// in case the project folder contains spaces) because cmd.exe may not search the current folder.
const result = isWindows
  ? spawnSync(`"${path.join(analyzerFolder, 'mvnw.cmd')}"`, args, { cwd: analyzerFolder, stdio: 'inherit', shell: true })
  : spawnSync(path.join(analyzerFolder, 'mvnw'), args, { cwd: analyzerFolder, stdio: 'inherit' });

if (result.error) {
  console.error(`Could not run the Maven Wrapper: ${result.error.message}`);
}
if (result.status !== 0) {
  console.error('Maven failed. Make sure JDK 17 or newer is installed and JAVA_HOME points to it.');
}
process.exit(result.status === null ? 1 : result.status);
