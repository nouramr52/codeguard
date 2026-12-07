// Turns the raw analyzer result into the API response:
// removes duplicate findings, counts them and calculates the quality score.
//
// The quality score is a custom educational metric defined by this project,
// not an official industry standard.

const SEVERITY_PENALTIES = { Critical: 15, High: 8, Medium: 4, Low: 1 };
const SEVERITY_ORDER = ['Critical', 'High', 'Medium', 'Low'];
const CATEGORY_KEYS = ['syntax', 'variables', 'logic', 'maintainability'];

/** Quality Score = max(0, 100 - (Critical x 15 + High x 8 + Medium x 4 + Low x 1)) */
function calculateQualityScore(severityCounts) {
  const penalty = severityCounts.critical * SEVERITY_PENALTIES.Critical
    + severityCounts.high * SEVERITY_PENALTIES.High
    + severityCounts.medium * SEVERITY_PENALTIES.Medium
    + severityCounts.low * SEVERITY_PENALTIES.Low;
  return Math.max(0, 100 - penalty);
}

function classifyScore(score) {
  if (score >= 90) return 'Excellent';
  if (score >= 75) return 'Good';
  if (score >= 50) return 'Needs Improvement';
  return 'Poor';
}

function countBySeverity(issues) {
  const counts = { critical: 0, high: 0, medium: 0, low: 0 };
  for (const issue of issues) {
    const key = String(issue.severity).toLowerCase();
    if (key in counts) counts[key] += 1;
  }
  return counts;
}

function countByCategory(issues) {
  const counts = { syntax: 0, variables: 0, logic: 0, maintainability: 0 };
  for (const issue of issues) {
    if (CATEGORY_KEYS.includes(issue.categoryKey)) counts[issue.categoryKey] += 1;
  }
  return counts;
}

/**
 * Removes findings that describe the same problem twice (same rule, line and column).
 * The analyzer already merges compiler and AST results; this is a final safety check.
 */
function removeDuplicateIssues(issues) {
  const seen = new Set();
  const unique = [];
  for (const issue of issues) {
    const key = `${issue.ruleId}|${issue.line}|${issue.column}|${issue.title}`;
    if (!seen.has(key)) {
      seen.add(key);
      unique.push(issue);
    }
  }
  return unique;
}

/** Builds the final JSON response for POST /api/analyze. */
function buildAnalysisResponse(rawResult, durationMs) {
  const issues = removeDuplicateIssues(rawResult.issues || []).map((issue, index) => ({
    ...issue,
    id: `issue-${index + 1}`,
  }));
  const severityCounts = countBySeverity(issues);
  const qualityScore = calculateQualityScore(severityCounts);
  const isComplete = rawResult.status === 'completed' && rawResult.compilerAvailable !== false;

  return {
    status: rawResult.status,
    filename: rawResult.filename,
    analyzedClassName: rawResult.analyzedClassName,
    analyzedAt: new Date().toISOString(),
    compilationSuccessful: rawResult.compilationSuccessful ?? null,
    compilerAvailable: rawResult.compilerAvailable !== false,
    astAnalysisCompleted: Boolean(rawResult.astAnalysisCompleted),
    durationMs,
    totalLines: rawResult.totalLines || 0,
    totalIssues: issues.length,
    qualityScore,
    qualityLevel: classifyScore(qualityScore),
    scoreIsProvisional: !isComplete,
    severityCounts,
    categoryCounts: countByCategory(issues),
    issues,
    warnings: rawResult.warnings || [],
    skippedChecks: rawResult.skippedChecks || [],
  };
}

module.exports = {
  calculateQualityScore,
  classifyScore,
  countBySeverity,
  countByCategory,
  removeDuplicateIssues,
  buildAnalysisResponse,
  SEVERITY_PENALTIES,
  SEVERITY_ORDER,
};
