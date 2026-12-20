// End-to-end tests: Express + the real Java analyzer JAR (no mocks).
// These tests prove that defect detection works through the complete backend.
// They require Java and a built analyzer ("npm run build:analyzer").

const fs = require('fs');
const path = require('path');
const request = require('supertest');
const app = require('../app');
const { ANALYZER_JAR } = require('../services/analyzerService');

const EXAMPLES = path.resolve(__dirname, '..', '..', 'examples');
const analyzerBuilt = fs.existsSync(ANALYZER_JAR);

if (!analyzerBuilt) {
  console.warn(`Integration tests skipped: ${ANALYZER_JAR} does not exist. Run "npm run build:analyzer" first.`);
}

const describeIfBuilt = analyzerBuilt ? describe : describe.skip;

async function analyzeExample(fileName) {
  const sourceCode = fs.readFileSync(path.join(EXAMPLES, fileName), 'utf8');
  const response = await request(app).post('/api/analyze').send({ filename: fileName, sourceCode });
  expect(response.status).toBe(200);
  return response.body;
}

function ruleIds(result) {
  const ids = new Set();
  for (const issue of result.issues) {
    ids.add(issue.ruleId);
    (issue.relatedRules || []).forEach((id) => ids.add(id));
  }
  return ids;
}

describeIfBuilt('Integration with the real Java analyzer', () => {
  test('TC-INT-01: health check finds Java and the analyzer JAR', async () => {
    const response = await request(app).get('/api/health');
    expect(response.body.analyzer).toEqual(expect.objectContaining({ available: true, jarFound: true, javaAvailable: true }));
  });

  test('TC-INT-02: clean code gets score 100 and no findings', async () => {
    const result = await analyzeExample('CleanCode.java');
    expect(result.status).toBe('completed');
    expect(result.totalIssues).toBe(0);
    expect(result.qualityScore).toBe(100);
    expect(result.scoreIsProvisional).toBe(false);
  });

  test('TC-INT-03: syntax error gives a partial analysis with a provisional score', async () => {
    const result = await analyzeExample('SyntaxMissingSemicolon.java');
    expect(result.status).toBe('partial');
    expect(result.compilationSuccessful).toBe(false);
    expect(result.astAnalysisCompleted).toBe(false);
    expect(result.scoreIsProvisional).toBe(true);
    expect(result.issues[0]).toEqual(expect.objectContaining({ ruleId: 'SYN-01', line: 4, severity: 'High', source: 'Compiler' }));
  });

  test('TC-INT-08: code nested far too deeply gives a partial analysis, not an error', async () => {
    const nested = `${'('.repeat(20000)}1${')'.repeat(20000)}`;
    const sourceCode = `/** Test class. */\npublic class Main {\n    int value = ${nested};\n}\n`;
    const response = await request(app).post('/api/analyze').send({ filename: 'Main.java', sourceCode });
    expect(response.status).toBe(200);
    expect(response.body.status).toBe('partial');
    expect(response.body.scoreIsProvisional).toBe(true);
    expect(response.body.warnings.join(' ')).toMatch(/nested too deeply/);
  });

  test('TC-INT-09: defect density, quality factors and method measures come through the real analyzer', async () => {
    const result = await analyzeExample('MixedDefects.java');
    expect(result.metrics.linesOfCode).toBe(result.totalLines);
    expect(result.metrics.defectsPerKloc).toBeCloseTo((result.totalIssues / result.totalLines) * 1000, 1);
    const factorTotal = Object.values(result.factorCounts).reduce((sum, count) => sum + count, 0);
    expect(factorTotal).toBe(result.totalIssues);
    expect(result.issues.every((item) => typeof item.qualityFactor === 'string')).toBe(true);
    expect(result.methodCount).toBeGreaterThan(0);
    expect(result.methodMetrics.length).toBeGreaterThan(0);
    const complexities = result.methodMetrics.map((method) => method.cyclomaticComplexity);
    expect(complexities).toEqual([...complexities].sort((a, b) => b - a));
    const partial = await analyzeExample('SyntaxMissingSemicolon.java');
    expect(partial.methodMetrics).toEqual([]);
    expect(partial.methodCount).toBe(0);
  });

  test('TC-INT-04: all four categories are detected through the API', async () => {
    const syntax = ruleIds(await analyzeExample('SyntaxUnclosedString.java'));
    const variables = ruleIds(await analyzeExample('VariableDefects.java'));
    const logic = ruleIds(await analyzeExample('LogicDefects.java'));
    const quality = ruleIds(await analyzeExample('MaintainabilityIssues.java'));
    expect(syntax.has('SYN-02')).toBe(true);
    expect([...variables]).toEqual(expect.arrayContaining(['VAR-01', 'VAR-02', 'VAR-03', 'VAR-04', 'VAR-05', 'VAR-06']));
    expect([...logic]).toEqual(expect.arrayContaining(['LOG-01', 'LOG-02', 'LOG-03', 'LOG-04', 'LOG-05', 'LOG-06', 'LOG-07']));
    expect([...quality]).toEqual(expect.arrayContaining(['QLT-01', 'QLT-02', 'QLT-03', 'QLT-04', 'QLT-05', 'QLT-06']));
  });

  test('TC-INT-05: score and counts are consistent with the returned findings', async () => {
    const result = await analyzeExample('LogicDefects.java');
    const total = Object.values(result.severityCounts).reduce((sum, value) => sum + value, 0);
    expect(total).toBe(result.totalIssues);
    expect(result.issues).toHaveLength(result.totalIssues);
    const expected = Math.max(0, 100 - (result.severityCounts.critical * 15 + result.severityCounts.high * 8
      + result.severityCounts.medium * 4 + result.severityCounts.low));
    expect(result.qualityScore).toBe(expected);
  });

  test('TC-INT-06: settings sent through the API change the analyzer thresholds', async () => {
    const sourceCode = fs.readFileSync(path.join(EXAMPLES, 'MaintainabilityIssues.java'), 'utf8');
    const response = await request(app).post('/api/analyze')
      .send({ filename: 'MaintainabilityIssues.java', sourceCode, settings: { maxParameters: 10, maxMethodLines: 100 } });
    const ids = ruleIds(response.body);
    expect(ids.has('QLT-06')).toBe(false);
    expect(ids.has('QLT-05')).toBe(false);
  });

  test('TC-INT-07: the analyzer never executes the submitted program', async () => {
    const sourceCode = 'public class Main {\n    static { System.exit(1); }\n    public static void main(String[] a) { while (true) { } }\n}\n';
    const response = await request(app).post('/api/analyze').send({ filename: 'Main.java', sourceCode });
    expect(response.status).toBe(200);
    expect(response.body.compilationSuccessful).toBe(true);
  });
});
