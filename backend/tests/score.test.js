const { rules, qualityFactors } = require('../data/rules');
const {
  calculateQualityScore,
  calculateDefectDensity,
  countByQualityFactor,
  cleanMethodMetrics,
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

describe('quality factors (McCall)', () => {
  const allowed = ['Correctness', 'Reliability', 'Maintainability', 'Testability'];

  test('TC-SCORE-13: every rule has one of the four quality factors, defined with the wording of the lecture', () => {
    expect(qualityFactors.map((factor) => factor.key)).toEqual(allowed);
    for (const factor of qualityFactors) expect(factor.definition.length).toBeGreaterThan(10);
    for (const rule of rules) expect(allowed).toContain(rule.qualityFactor);
    const byId = Object.fromEntries(rules.map((rule) => [rule.id, rule.qualityFactor]));
    expect(byId['SYN-01']).toBe('Correctness');
    expect(byId['LOG-07']).toBe('Reliability');
    expect(byId['QLT-02']).toBe('Maintainability');
    expect(byId['QLT-04']).toBe('Testability');
  });

  test('TC-SCORE-14: every finding gets its factor and the factor counts add up to the number of findings', () => {
    const response = buildAnalysisResponse({
      status: 'completed', totalLines: 100,
      issues: [issue('LOG-07', 'Critical', 'logic', 3), issue('QLT-02', 'Low', 'maintainability', 5), issue('QLT-03', 'Low', 'maintainability', 6), issue('SYN-01', 'High', 'syntax', 8)],
    }, 5);
    expect(response.issues.map((item) => item.qualityFactor)).toEqual(['Reliability', 'Maintainability', 'Maintainability', 'Correctness']);
    expect(response.factorCounts).toEqual({ Correctness: 1, Reliability: 1, Maintainability: 2, Testability: 0 });
    expect(countByQualityFactor([issue('NOPE-01', 'Low', 'logic')])).toEqual({ Correctness: 0, Reliability: 0, Maintainability: 0, Testability: 0 });
  });
});

describe('defect density (defects per 1,000 lines)', () => {
  test('TC-SCORE-15: density and severity-weighted density with one decimal', () => {
    // 2 findings in 500 lines = 4 per KLOC; penalty 8 + 1 = 9 points in 500 lines = 18 per KLOC
    expect(calculateDefectDensity(counts(0, 1, 0, 1), 500)).toEqual({ linesOfCode: 500, defectsPerKloc: 4, weightedDefectsPerKloc: 18 });
    expect(calculateDefectDensity(counts(0, 0, 0, 1), 7)).toEqual({ linesOfCode: 7, defectsPerKloc: 142.9, weightedDefectsPerKloc: 142.9 });
    expect(calculateDefectDensity(counts(0, 0, 0, 0), 120)).toEqual({ linesOfCode: 120, defectsPerKloc: 0, weightedDefectsPerKloc: 0 });
  });

  test('TC-SCORE-16: without any lines the density is not defined, and the response carries it', () => {
    expect(calculateDefectDensity(counts(1, 0, 0, 0), 0)).toEqual({ linesOfCode: 0, defectsPerKloc: null, weightedDefectsPerKloc: null });
    const response = buildAnalysisResponse({ status: 'completed', totalLines: 200, issues: [issue('VAR-01', 'Low', 'variables')] }, 1);
    expect(response.metrics).toEqual({ linesOfCode: 200, defectsPerKloc: 5, weightedDefectsPerKloc: 5 });
  });
});

describe('complexity report', () => {
  const method = (name, complexity) => ({ name, line: 1, cyclomaticComplexity: complexity, rating: 'Low', codeLines: 3, maxNesting: 1 });

  test('TC-SCORE-17: the method measures of the analyzer are passed on, at most 10, with the count of all methods', () => {
    const many = Array.from({ length: 12 }, (_, index) => method(`A.m${index}`, 12 - index));
    const response = buildAnalysisResponse({ status: 'completed', totalLines: 10, issues: [], methodCount: 40, methodMetrics: many }, 1);
    expect(response.methodCount).toBe(40);
    expect(response.methodMetrics).toHaveLength(10);
    expect(response.methodMetrics[0]).toEqual(method('A.m0', 12));
  });

  test('TC-SCORE-18: missing or damaged method measures give an empty report', () => {
    expect(buildAnalysisResponse({ status: 'partial', totalLines: 3, issues: [] }, 1).methodMetrics).toEqual([]);
    expect(buildAnalysisResponse({ status: 'partial', totalLines: 3, issues: [] }, 1).methodCount).toBe(0);
    expect(cleanMethodMetrics('nonsense')).toEqual([]);
    expect(cleanMethodMetrics([method('A.ok', 2), { name: 'A.bad', cyclomaticComplexity: 'x' }, null])).toEqual([method('A.ok', 2)]);
  });
});
