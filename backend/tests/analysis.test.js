// API tests with Supertest. The Java analyzer is replaced by a mock here so that the
// Express layer (validation, error handling, response format) is tested in isolation.
// integration.test.js runs the same endpoints against the real Java analyzer.

const request = require('supertest');
const app = require('../app');
const analyzerService = require('../services/analyzerService');

const rawResult = {
  status: 'completed',
  filename: 'Main.java',
  analyzedClassName: 'Main',
  compilationSuccessful: true,
  compilerAvailable: true,
  astAnalysisCompleted: true,
  totalLines: 8,
  issues: [{
    id: 'issue-1', ruleId: 'LOG-03', relatedRules: ['LOG-03'], title: 'Empty if branch',
    category: 'Logic and Programming', categoryKey: 'logic', severity: 'Medium', confidence: 'Definite',
    line: 5, column: 9, description: 'The if branch is empty.', suggestion: 'Implement it.', source: 'Static Analysis',
  }],
  warnings: [],
  skippedChecks: [],
};

const validBody = { filename: 'Main.java', sourceCode: 'public class Main {}', settings: { maxNestingDepth: 3 } };

afterEach(() => jest.restoreAllMocks());

describe('GET /api/health', () => {
  test('TC-API-01: returns the backend status and analyzer availability', async () => {
    jest.spyOn(analyzerService, 'checkAnalyzerHealth').mockResolvedValue({ available: true, jarFound: true, javaAvailable: true });
    const response = await request(app).get('/api/health');
    expect(response.status).toBe(200);
    expect(response.body.status).toBe('ok');
    expect(response.body.analyzer.available).toBe(true);
  });
});

describe('GET /api/rules', () => {
  test('TC-API-02: returns all 22 checklist rules in 4 categories', async () => {
    const response = await request(app).get('/api/rules');
    expect(response.status).toBe(200);
    expect(response.body.categories).toHaveLength(4);
    const checklistRules = response.body.rules.filter((rule) => rule.id !== 'CMP-01');
    expect(checklistRules).toHaveLength(22);
    for (const rule of response.body.rules) {
      expect(rule).toEqual(expect.objectContaining({
        id: expect.any(String), name: expect.any(String), description: expect.any(String),
        example: expect.any(String), limitations: expect.any(String),
      }));
    }
    expect(response.body.defaultSettings.maxParameters).toBe(5);
    expect(response.body.qualityFactors.map((factor) => factor.key)).toEqual(['Correctness', 'Reliability', 'Maintainability', 'Testability']);
    for (const rule of response.body.rules) expect(typeof rule.qualityFactor).toBe('string');
  });
});

describe('POST /api/analyze', () => {
  test('TC-API-03: valid request returns the documented response structure', async () => {
    const spy = jest.spyOn(analyzerService, 'runAnalyzer').mockResolvedValue(rawResult);
    const response = await request(app).post('/api/analyze').send(validBody);
    expect(response.status).toBe(200);
    expect(response.body).toEqual(expect.objectContaining({
      status: 'completed',
      compilationSuccessful: true,
      astAnalysisCompleted: true,
      durationMs: expect.any(Number),
      totalLines: 8,
      totalIssues: 1,
      qualityScore: 96,
      qualityLevel: 'Excellent',
      severityCounts: { critical: 0, high: 0, medium: 1, low: 0 },
      categoryCounts: { syntax: 0, variables: 0, logic: 1, maintainability: 0 },
      factorCounts: { Correctness: 1, Reliability: 0, Maintainability: 0, Testability: 0 },
      metrics: { linesOfCode: 8, defectsPerKloc: 125, weightedDefectsPerKloc: 500 },
      methodCount: 0,
      methodMetrics: [],
      warnings: [],
    }));
    expect(response.body.issues[0].ruleId).toBe('LOG-03');
    // The validated request (with default settings filled in) is passed to the analyzer
    expect(spy.mock.calls[0][0].settings).toEqual({ maxNestingDepth: 3, maxMethodLines: 30, maxParameters: 5, minDuplicateStatements: 4 });
  });

  test('TC-API-04: missing source code returns 400', async () => {
    const response = await request(app).post('/api/analyze').send({ filename: 'Main.java' });
    expect(response.status).toBe(400);
    expect(response.body.error).toBe('VALIDATION_ERROR');
  });

  test('TC-API-05: path traversal in the filename returns 400', async () => {
    const response = await request(app).post('/api/analyze').send({ ...validBody, filename: '../../etc/passwd.java' });
    expect(response.status).toBe(400);
    expect(response.body.message).toMatch(/path separators/);
  });

  test('TC-API-06: invalid settings return 400', async () => {
    const response = await request(app).post('/api/analyze').send({ ...validBody, settings: { maxParameters: 99 } });
    expect(response.status).toBe(400);
    expect(response.body.message).toMatch(/maxParameters/);
  });

  test('TC-API-07: oversized request body returns 413', async () => {
    const response = await request(app).post('/api/analyze').send({ ...validBody, sourceCode: 'x'.repeat(600 * 1024) });
    expect(response.status).toBe(413);
    expect(response.body.error).toBe('PAYLOAD_TOO_LARGE');
  });

  test('TC-API-08: malformed JSON returns 400', async () => {
    const response = await request(app).post('/api/analyze').set('Content-Type', 'application/json').send('{"sourceCode": ');
    expect(response.status).toBe(400);
    expect(response.body.error).toBe('INVALID_JSON');
  });

  test('TC-API-09: analyzer timeout returns 504 with a clear message', async () => {
    jest.spyOn(analyzerService, 'runAnalyzer')
      .mockRejectedValue(new analyzerService.AnalyzerError('The analysis took too long.', 'TIMEOUT', 504));
    const response = await request(app).post('/api/analyze').send(validBody);
    expect(response.status).toBe(504);
    expect(response.body).toEqual({ error: 'TIMEOUT', message: 'The analysis took too long.' });
  });

  test('TC-API-10: missing analyzer returns 503', async () => {
    jest.spyOn(analyzerService, 'runAnalyzer')
      .mockRejectedValue(new analyzerService.AnalyzerError('Not built.', 'ANALYZER_NOT_BUILT', 503));
    const response = await request(app).post('/api/analyze').send(validBody);
    expect(response.status).toBe(503);
  });

  test('TC-API-11: analyzer error result returns 422', async () => {
    jest.spyOn(analyzerService, 'runAnalyzer').mockResolvedValue({ status: 'error', issues: [], errorMessage: 'No source code was provided.' });
    const response = await request(app).post('/api/analyze').send(validBody);
    expect(response.status).toBe(422);
    expect(response.body.message).toBe('No source code was provided.');
  });

  test('TC-API-12: unexpected errors return 500 without internal details', async () => {
    jest.spyOn(console, 'error').mockImplementation(() => {});
    jest.spyOn(analyzerService, 'runAnalyzer').mockRejectedValue(new Error('secret internal detail'));
    const response = await request(app).post('/api/analyze').send(validBody);
    expect(response.status).toBe(500);
    expect(JSON.stringify(response.body)).not.toMatch(/secret/);
  });

  test('TC-API-13: unknown API endpoint returns 404', async () => {
    const response = await request(app).get('/api/unknown');
    expect(response.status).toBe(404);
  });
});
