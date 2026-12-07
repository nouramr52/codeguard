const {
  calculateQualityScore,
  classifyScore,
  countBySeverity,
  countByCategory,
  removeDuplicateIssues,
  buildAnalysisResponse,
} = require('../services/scoreService');

const counts = (critical, high, medium, low) => ({ critical, high, medium, low });
const issue = (ruleId, severity, categoryKey, line = 1, column = 1) => ({ ruleId, severity, categoryKey, line, column, title: ruleId });

describe('calculateQualityScore', () => {
  test('TC-SCORE-01: no issues gives 100', () => {
    expect(calculateQualityScore(counts(0, 0, 0, 0))).toBe(100);
  });

  test('TC-SCORE-02: each severity deducts its documented points', () => {
    expect(calculateQualityScore(counts(1, 0, 0, 0))).toBe(85);
    expect(calculateQualityScore(counts(0, 1, 0, 0))).toBe(92);
    expect(calculateQualityScore(counts(0, 0, 1, 0))).toBe(96);
    expect(calculateQualityScore(counts(0, 0, 0, 1))).toBe(99);
  });

  test('TC-SCORE-03: deductions are added together', () => {
    // 100 - (15 + 2*8 + 3*4 + 5*1) = 52
    expect(calculateQualityScore(counts(1, 2, 3, 5))).toBe(52);
  });

  test('TC-SCORE-04: score never goes below 0', () => {
    expect(calculateQualityScore(counts(7, 0, 0, 0))).toBe(0);
    expect(calculateQualityScore(counts(0, 0, 0, 100))).toBe(0);
  });

  test('TC-SCORE-05: exactly 100 points of deductions gives 0', () => {
    expect(calculateQualityScore(counts(0, 0, 25, 0))).toBe(0);
  });
});

describe('classifyScore', () => {
  test.each([
    [100, 'Excellent'], [90, 'Excellent'], [89, 'Good'], [75, 'Good'],
    [74, 'Needs Improvement'], [50, 'Needs Improvement'], [49, 'Poor'], [0, 'Poor'],
  ])('TC-SCORE-06: score %i is %s (boundary values)', (score, level) => {
    expect(classifyScore(score)).toBe(level);
  });
});

describe('counting', () => {
  const issues = [
    issue('LOG-07', 'Critical', 'logic'),
    issue('SYN-01', 'High', 'syntax'),
    issue('VAR-02', 'High', 'variables'),
    issue('LOG-03', 'Medium', 'logic'),
    issue('QLT-03', 'Low', 'maintainability'),
  ];

  test('TC-SCORE-07: severity counts', () => {
    expect(countBySeverity(issues)).toEqual({ critical: 1, high: 2, medium: 1, low: 1 });
  });

  test('TC-SCORE-08: category counts', () => {
    expect(countByCategory(issues)).toEqual({ syntax: 1, variables: 1, logic: 2, maintainability: 1 });
  });

  test('TC-SCORE-09: empty list gives zero counts', () => {
    expect(countBySeverity([])).toEqual({ critical: 0, high: 0, medium: 0, low: 0 });
    expect(countByCategory([])).toEqual({ syntax: 0, variables: 0, logic: 0, maintainability: 0 });
  });
});

describe('removeDuplicateIssues', () => {
  test('TC-SCORE-10: identical findings are removed, different lines are kept', () => {
    const list = [issue('VAR-01', 'Low', 'variables', 3), issue('VAR-01', 'Low', 'variables', 3), issue('VAR-01', 'Low', 'variables', 4)];
    expect(removeDuplicateIssues(list)).toHaveLength(2);
  });
});

describe('buildAnalysisResponse', () => {
  const raw = {
    status: 'completed',
    filename: 'Main.java',
    compilationSuccessful: true,
    compilerAvailable: true,
    astAnalysisCompleted: true,
    totalLines: 20,
    issues: [issue('LOG-03', 'Medium', 'logic', 5), issue('LOG-03', 'Medium', 'logic', 5), issue('QLT-03', 'Low', 'maintainability', 9)],
    warnings: [],
  };

  test('TC-SCORE-11: response uses deduplicated findings for counts and score', () => {
    const response = buildAnalysisResponse(raw, 120);
    expect(response.totalIssues).toBe(2);
    expect(response.qualityScore).toBe(95);
    expect(response.qualityLevel).toBe('Excellent');
    expect(response.issues.map((i) => i.id)).toEqual(['issue-1', 'issue-2']);
    expect(response.durationMs).toBe(120);
    expect(response.scoreIsProvisional).toBe(false);
  });

  test('TC-SCORE-12: partial analysis marks the score as provisional', () => {
    const response = buildAnalysisResponse({ ...raw, status: 'partial', astAnalysisCompleted: false }, 50);
    expect(response.scoreIsProvisional).toBe(true);
    expect(response.astAnalysisCompleted).toBe(false);
  });
});
