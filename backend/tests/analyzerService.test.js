const path = require('path');
const { runAnalyzer, parseAnalyzerOutput, AnalyzerError } = require('../services/analyzerService');

const fixture = (name) => path.join(__dirname, 'fixtures', name);
const request = { filename: 'Main.java', sourceCode: 'class Main {}', settings: { maxNestingDepth: 3 } };

describe('parseAnalyzerOutput', () => {
  test('TC-SRV-01: valid analyzer JSON is parsed', () => {
    const result = parseAnalyzerOutput('{"status":"completed","issues":[]}');
    expect(result.status).toBe('completed');
  });

  test('TC-SRV-02: output that is not JSON is rejected', () => {
    expect(() => parseAnalyzerOutput('Exception in thread main')).toThrow(AnalyzerError);
  });

  test('TC-SRV-03: JSON with the wrong shape is rejected', () => {
    expect(() => parseAnalyzerOutput('{"status":"completed"}')).toThrow(/unexpected format/);
    expect(() => parseAnalyzerOutput('[1,2,3]')).toThrow(/unexpected format/);
  });
});

describe('runAnalyzer with replacement processes', () => {
  const node = process.execPath;

  test('TC-SRV-04: request is sent through stdin and the JSON result is returned', async () => {
    const result = await runAnalyzer(request, { command: node, args: [fixture('echoAnalyzer.js')] });
    expect(result.status).toBe('completed');
    expect(result.receivedSettings).toEqual({ maxNestingDepth: 3 });
  });

  test('TC-SRV-05: a process that does not answer is stopped after the timeout', async () => {
    await expect(runAnalyzer(request, { command: node, args: [fixture('slowAnalyzer.js')], timeoutMs: 500 }))
      .rejects.toMatchObject({ code: 'TIMEOUT', httpStatus: 504 });
  });

  test('TC-SRV-06: invalid analyzer output is reported', async () => {
    await expect(runAnalyzer(request, { command: node, args: [fixture('invalidOutput.js')] }))
      .rejects.toMatchObject({ code: 'INVALID_RESPONSE', httpStatus: 502 });
  });

  test('TC-SRV-07: a crash without output is reported with the error detail', async () => {
    await expect(runAnalyzer(request, { command: node, args: [fixture('crashAnalyzer.js')] }))
      .rejects.toMatchObject({ code: 'ANALYZER_FAILED' });
  });

  test('TC-SRV-08: missing Java installation is reported', async () => {
    await expect(runAnalyzer(request, { command: 'codeguard-no-such-java-command', args: ['-version'] }))
      .rejects.toMatchObject({ code: 'JAVA_NOT_FOUND', httpStatus: 503 });
  });

  test('TC-SRV-09: missing analyzer JAR is reported before starting Java', async () => {
    await expect(runAnalyzer(request, { jarPath: path.join(__dirname, 'missing.jar') }))
      .rejects.toMatchObject({ code: 'ANALYZER_NOT_BUILT', httpStatus: 503 });
  });
});
