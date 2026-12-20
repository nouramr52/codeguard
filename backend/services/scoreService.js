// Turns the raw analyzer result into the API response:
// removes duplicate findings, counts them and calculates the quality score.
//
// The quality score is a custom educational metric defined by this project,
// not an official industry standard.

const { rules, qualityFactors } = require('../data/rules');

const SEVERITY_PENALTIES = { Critical: 15, High: 8, Medium: 4, Low: 1 };
const SEVERITY_ORDER = ['Critical', 'High', 'Medium', 'Low'];
const CATEGORY_KEYS = ['syntax', 'variables', 'logic', 'maintainability'];
const FACTOR_BY_RULE = Object.fromEntries(rules.map((rule) => [rule.id, rule.qualityFactor]));
const MAX_REPORTED_METHODS = 10;

/** Penalty points of all findings: Critical x 15 + High x 8 + Medium x 4 + Low x 1 (not limited to 100). */
function calculatePenalty(severityCounts) {
  return severityCounts.critical * SEVERITY_PENALTIES.Critical
    + severityCounts.high * SEVERITY_PENALTIES.High
    + severityCounts.medium * SEVERITY_PENALTIES.Medium
    + severityCounts.low * SEVERITY_PENALTIES.Low;
}

/** Quality Score = max(0, 100 - (Critical x 15 + High x 8 + Medium x 4 + Low x 1)) */
function calculateQualityScore(severityCounts) {
  return Math.max(0, 100 - calculatePenalty(severityCounts));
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

/** Number of findings per McCall quality factor; a finding of an unknown rule is not counted. */
function countByQualityFactor(issues) {
  const counts = Object.fromEntries(qualityFactors.map((factor) => [factor.key, 0]));
  for (const issue of issues) {
    const factor = FACTOR_BY_RULE[issue.ruleId];
    if (factor in counts) counts[factor] += 1;
  }
  return counts;
}

const roundToOneDecimal = (value) => Math.round(value * 10) / 10;

/**
 * Error density (lecture 3): findings per 1,000 lines, and the same weighted by severity (sum of the penalty
 * points per 1,000 lines). Both are null for code without lines.
 */
function calculateDefectDensity(severityCounts, totalLines) {
  if (!totalLines || totalLines < 1) {
    return { linesOfCode: 0, defectsPerKloc: null, weightedDefectsPerKloc: null };
  }
  const kloc = totalLines / 1000;
  const defects = severityCounts.critical + severityCounts.high + severityCounts.medium + severityCounts.low;
  const penalty = calculatePenalty(severityCounts);
  return {
    linesOfCode: totalLines,
    defectsPerKloc: roundToOneDecimal(defects / kloc),
    weightedDefectsPerKloc: roundToOneDecimal(penalty / kloc),
  };
}

/** Keeps the well-formed method measures of the analyzer (at most 10); anything else is dropped. */
function cleanMethodMetrics(methodMetrics) {
  if (!Array.isArray(methodMetrics)) return [];
  return methodMetrics
    .filter((metric) => metric && typeof metric.name === 'string' && Number.isInteger(metric.cyclomaticComplexity))
    .slice(0, MAX_REPORTED_METHODS);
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
    qualityFactor: FACTOR_BY_RULE[issue.ruleId],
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
    factorCounts: countByQualityFactor(issues),
    metrics: calculateDefectDensity(severityCounts, rawResult.totalLines || 0),
    methodCount: Number.isInteger(rawResult.methodCount) ? rawResult.methodCount : 0,
    methodMetrics: cleanMethodMetrics(rawResult.methodMetrics),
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
  countByQualityFactor,
  calculateDefectDensity,
  cleanMethodMetrics,
  removeDuplicateIssues,
  buildAnalysisResponse,
  SEVERITY_PENALTIES,
  SEVERITY_ORDER,
};
