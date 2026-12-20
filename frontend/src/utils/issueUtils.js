// Shared helpers for displaying issues (severity styles, sorting, code snippets).
import { AlertCircle, AlertTriangle, Info, OctagonAlert } from 'lucide-react';

export const SEVERITIES = ['Critical', 'High', 'Medium', 'Low'];

export const SEVERITY_RANK = { Critical: 0, High: 1, Medium: 2, Low: 3 };

// Each severity has a color AND an icon and text label, so it does not rely on color alone
export const SEVERITY_STYLES = {
  Critical: { icon: OctagonAlert, badge: 'bg-red-50 text-red-700 ring-red-600/20', color: '#DC2626', dot: 'bg-red-600' },
  High: { icon: AlertTriangle, badge: 'bg-orange-50 text-orange-700 ring-orange-600/20', color: '#EA580C', dot: 'bg-orange-600' },
  Medium: { icon: AlertCircle, badge: 'bg-amber-50 text-amber-800 ring-amber-600/20', color: '#D97706', dot: 'bg-amber-600' },
  Low: { icon: Info, badge: 'bg-blue-50 text-blue-700 ring-blue-600/20', color: '#2563EB', dot: 'bg-blue-600' },
};

export const CATEGORIES = [
  { key: 'syntax', label: 'Syntax and Compilation' },
  { key: 'variables', label: 'Variables and Data' },
  { key: 'logic', label: 'Logic and Programming' },
  { key: 'maintainability', label: 'Code Quality' },
];

// McCall quality factors (lecture 4); the rules are assigned to them by the backend
export const QUALITY_FACTORS = ['Correctness', 'Reliability', 'Maintainability', 'Testability'];

/** Defects per 1,000 lines as text; null (code without lines) is "not defined". */
export function formatDensity(value) {
  return value === null || value === undefined ? 'not defined' : `${value} per KLOC`;
}

export function categoryLabel(key) {
  const category = CATEGORIES.find((item) => item.key === key);
  return category ? category.label : key;
}

/** Returns the source lines of an issue (at most 6), each with its line number. */
export function getCodeSnippet(sourceCode, issue) {
  if (!sourceCode || !issue || !issue.line) return [];
  const lines = sourceCode.replace(/\r\n/g, '\n').split('\n');
  const start = issue.line;
  const end = Math.min(issue.endLine || issue.line, start + 5, lines.length);
  const snippet = [];
  for (let number = start; number <= end; number += 1) {
    snippet.push({ number, text: lines[number - 1] ?? '' });
  }
  return snippet;
}

export function formatLocation(issue) {
  let text = `Line ${issue.line}`;
  if (issue.column) text += `, column ${issue.column}`;
  if (issue.endLine && issue.endLine !== issue.line) text += ` (to line ${issue.endLine})`;
  return text;
}

export function scoreColor(score) {
  if (score >= 90) return '#16A34A';
  if (score >= 75) return '#2563EB';
  if (score >= 50) return '#D97706';
  return '#DC2626';
}
