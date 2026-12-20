// A complete response of POST /api/analyze, shared by the component tests.
export const sampleResult = {
  status: 'completed',
  filename: 'Sample.java',
  analyzedClassName: 'Sample',
  analyzedAt: '2026-01-01T10:00:00.000Z',
  compilationSuccessful: true,
  compilerAvailable: true,
  astAnalysisCompleted: true,
  durationMs: 1500,
  totalLines: 200,
  totalIssues: 3,
  qualityScore: 88,
  qualityLevel: 'Good',
  scoreIsProvisional: false,
  severityCounts: { critical: 0, high: 1, medium: 0, low: 2 },
  categoryCounts: { syntax: 0, variables: 1, logic: 1, maintainability: 1 },
  factorCounts: { Correctness: 1, Reliability: 0, Maintainability: 1, Testability: 1 },
  metrics: { linesOfCode: 200, defectsPerKloc: 15, weightedDefectsPerKloc: 50 },
  methodCount: 14,
  methodMetrics: [
    { name: 'Sample.process', line: 20, cyclomaticComplexity: 23, rating: 'High', codeLines: 40, maxNesting: 4 },
    { name: 'Sample.check', line: 80, cyclomaticComplexity: 4, rating: 'Low', codeLines: 9, maxNesting: 1 },
  ],
  issues: [
    {
      id: 'issue-1', ruleId: 'LOG-07', relatedRules: ['LOG-07'], title: 'Division by zero', category: 'Logic and Programming',
      categoryKey: 'logic', severity: 'High', confidence: 'Definite', line: 5, column: 9, description: 'Divides by zero.',
      suggestion: 'Check the divisor.', source: 'Static Analysis', qualityFactor: 'Reliability',
    },
  ],
  warnings: [],
  skippedChecks: [],
};
