import { useEffect } from 'react';
import { createPortal } from 'react-dom';
import { Download, Printer, ShieldCheck, TriangleAlert, X } from 'lucide-react';
import { CATEGORIES, QUALITY_FACTORS, SEVERITIES, SEVERITY_RANK, categoryLabel, formatDensity, formatLocation } from '../utils/issueUtils';
import { SETTING_FIELDS } from '../utils/settings';

const GENERAL_LIMITATIONS = [
  'CodeGuard performs static analysis only; the program is never executed, so defects that depend on runtime input are not detected.',
  'Each rule detects a documented subset of cases (see the Rules page). Findings labeled "Potential" depend on runtime values and need human review.',
  'External libraries are not loaded; code that depends on them may produce warnings instead of findings.',
  'The quality score is a custom educational metric of this project, not an industry standard. A high score does not guarantee bug-free software.',
];

function Table({ rows }) {
  return (
    <table className="w-full text-sm">
      <tbody>
        {rows.map(([label, value]) => (
          <tr key={label} className="border-b border-slate-100 last:border-0">
            <th scope="row" className="w-48 py-1.5 pr-4 text-left font-medium text-slate-500">{label}</th>
            <td className="py-1.5 text-slate-900">{value}</td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}

/** Printable quality report of the latest analysis, with print and JSON export. */
function ReportView({ result, snapshot, isOutdated, onClose }) {
  // Escape closes the preview, like the settings dialog
  useEffect(() => {
    const closeOnEscape = (event) => { if (event.key === 'Escape') onClose(); };
    window.addEventListener('keydown', closeOnEscape, true);
    return () => window.removeEventListener('keydown', closeOnEscape, true);
  }, [onClose]);

  const analyzedAt = new Date(result.analyzedAt);
  const issues = [...result.issues].sort((a, b) => SEVERITY_RANK[a.severity] - SEVERITY_RANK[b.severity] || a.line - b.line);
  const completeness = result.status === 'completed'
    ? 'Complete (compiler and AST analysis performed)'
    : 'Partial - some checks could not be performed';

  function downloadJson() {
    const report = {
      tool: 'CodeGuard - Java Static Code Analysis',
      generatedAt: new Date().toISOString(),
      filename: snapshot.filename,
      settings: snapshot.settings,
      analysis: result,
      sourceCode: snapshot.sourceCode,
    };
    const blob = new Blob([JSON.stringify(report, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = `codeguard-report-${snapshot.filename.replace(/\.java$/, '')}.json`;
    link.click();
    // Released a moment later so the browser has started the download
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }

  return createPortal(
    <div className="fixed inset-0 z-40 overflow-auto bg-slate-100 print:static print:overflow-visible print:bg-white" role="dialog" aria-modal="true" aria-label="Analysis report">
      <div className="sticky top-0 z-10 border-b border-slate-200 bg-white print:hidden">
        <div className="mx-auto flex max-w-4xl items-center gap-2 px-4 py-2.5">
          <span className="text-sm font-semibold text-slate-900">Report preview</span>
          {isOutdated && (
            <span className="inline-flex items-center gap-1 rounded bg-amber-50 px-2 py-0.5 text-xs font-medium text-amber-800">
              <TriangleAlert size={12} aria-hidden="true" /> Shows the last analyzed version, not the current editor content
            </span>
          )}
          <div className="ml-auto flex gap-2">
            <button type="button" onClick={() => window.print()} className="inline-flex items-center gap-1.5 rounded-md bg-blue-600 px-3 py-1.5 text-sm font-medium text-white hover:bg-blue-700">
              <Printer size={15} aria-hidden="true" /> Print / Save as PDF
            </button>
            <button type="button" onClick={downloadJson} className="inline-flex items-center gap-1.5 rounded-md border border-slate-200 px-3 py-1.5 text-sm font-medium text-slate-700 hover:bg-slate-50">
              <Download size={15} aria-hidden="true" /> Download JSON
            </button>
            <button type="button" onClick={onClose} className="rounded-md p-1.5 text-slate-500 hover:bg-slate-100" aria-label="Close report">
              <X size={18} aria-hidden="true" />
            </button>
          </div>
        </div>
      </div>

      <article className="mx-auto my-6 max-w-4xl rounded-lg border border-slate-200 bg-white p-10 print:m-0 print:max-w-none print:border-0 print:p-0">
        <header className="flex items-start justify-between border-b-2 border-slate-900 pb-4">
          <div>
            <p className="flex items-center gap-2 text-sm font-semibold text-blue-700"><ShieldCheck size={16} aria-hidden="true" /> CodeGuard</p>
            <h1 className="mt-1 text-2xl font-semibold text-slate-900">Java Code Quality Report</h1>
            <p className="mt-1 text-sm text-slate-500">Automated static analysis of {snapshot.filename}</p>
          </div>
          <div className="text-right">
            <p className="text-4xl font-semibold text-slate-900">{result.qualityScore}<span className="text-lg text-slate-400">/100</span></p>
            <p className="text-sm font-medium text-slate-700">{result.qualityLevel}{result.scoreIsProvisional ? ' (provisional)' : ''}</p>
          </div>
        </header>

        <section className="mt-6 break-inside-avoid">
          <h2 className="mb-2 text-sm font-semibold uppercase tracking-wide text-slate-500">1. Analysis overview</h2>
          <Table rows={[
            ['File', snapshot.filename],
            ['Analysis date and time', analyzedAt.toLocaleString()],
            ['Compilation status', result.compilationSuccessful === null ? 'Not checked (compiler unavailable)' : result.compilationSuccessful ? 'Compiled successfully' : 'Compilation failed'],
            ['Analysis completeness', completeness],
            ['Lines of code', result.totalLines],
            ['Total defects', result.totalIssues],
            ...(result.metrics ? [['Defect density', `${formatDensity(result.metrics.defectsPerKloc)}; weighted by severity: ${result.metrics.weightedDefectsPerKloc ?? 'not defined'} penalty points per KLOC`]] : []),
            ['Quality score', `${result.qualityScore} / 100 - ${result.qualityLevel}${result.scoreIsProvisional ? ' (provisional, analysis incomplete)' : ''}`],
            ['Thresholds', SETTING_FIELDS.map((field) => `${field.label}: ${snapshot.settings[field.name]}`).join('; ')],
          ]} />
        </section>

        <section className="mt-6 grid grid-cols-3 gap-6 break-inside-avoid">
          <div>
            <h2 className="mb-2 text-sm font-semibold uppercase tracking-wide text-slate-500">2. Severity distribution</h2>
            <Table rows={SEVERITIES.map((severity) => [severity, result.severityCounts[severity.toLowerCase()]])} />
          </div>
          <div>
            <h2 className="mb-2 text-sm font-semibold uppercase tracking-wide text-slate-500">3. Category distribution</h2>
            <Table rows={CATEGORIES.map((category) => [category.label, result.categoryCounts[category.key]])} />
          </div>
          {result.factorCounts && (
            <div>
              <h2 className="mb-2 text-sm font-semibold uppercase tracking-wide text-slate-500">4. Quality factor distribution</h2>
              <Table rows={QUALITY_FACTORS.map((factor) => [factor, result.factorCounts[factor]])} />
            </div>
          )}
        </section>

        <section className="mt-6">
          <h2 className="mb-2 text-sm font-semibold uppercase tracking-wide text-slate-500">5. Detected defects</h2>
          {issues.length === 0 ? (
            <p className="text-sm text-slate-700">
              {result.status === 'completed'
                ? 'No defects were found by the supported rules.'
                : 'No defects were found by the checks that could run. Because the analysis was partial, this does not mean the code is free of defects.'}
            </p>
          ) : (
            <ol className="space-y-3">
              {issues.map((issue, index) => (
                <li key={issue.id} className="break-inside-avoid rounded-md border border-slate-200 p-3">
                  <div className="flex flex-wrap items-baseline gap-x-3 gap-y-1">
                    <span className="text-sm font-semibold text-slate-900">{index + 1}. {issue.title}</span>
                    <span className="text-xs font-medium text-slate-700">[{issue.severity} · {issue.confidence}]</span>
                    <span className="font-mono text-xs text-slate-500">{issue.ruleId}</span>
                  </div>
                  <p className="mt-1 text-xs text-slate-500">
                    {formatLocation(issue)} · {categoryLabel(issue.categoryKey)} · detected by {issue.source}
                  </p>
                  <p className="mt-2 text-sm text-slate-800">{issue.description}</p>
                  <p className="mt-1 text-sm text-slate-800"><span className="font-medium">Suggested solution:</span> {issue.suggestion}</p>
                  {issue.exampleFix && (
                    <pre className="mt-2 overflow-x-auto rounded bg-slate-50 p-2 font-mono text-xs text-slate-800">{issue.exampleFix}</pre>
                  )}
                </li>
              ))}
            </ol>
          )}
        </section>

        <section className="mt-6 break-inside-avoid">
          <h2 className="mb-2 text-sm font-semibold uppercase tracking-wide text-slate-500">6. Most complex methods</h2>
          {result.methodMetrics && result.methodMetrics.length > 0 ? (
            <>
              <p className="mb-2 text-xs text-slate-500">
                Cyclomatic complexity (McCabe) of the {result.methodMetrics.length} most complex of {result.methodCount} methods.
                This is information about the code, not a defect. Bands: Low up to 10, Moderate 11-20, High 21-50, Very high above 50.
              </p>
              <table className="w-full text-sm">
                <thead>
                  <tr className="border-b border-slate-200 text-left text-xs uppercase text-slate-500">
                    <th scope="col" className="py-1 pr-3 font-medium">Method</th>
                    <th scope="col" className="py-1 pr-3 font-medium">Line</th>
                    <th scope="col" className="py-1 pr-3 font-medium">Complexity</th>
                    <th scope="col" className="py-1 pr-3 font-medium">Rating</th>
                    <th scope="col" className="py-1 pr-3 font-medium">Code lines</th>
                    <th scope="col" className="py-1 font-medium">Nesting</th>
                  </tr>
                </thead>
                <tbody>
                  {result.methodMetrics.map((method) => (
                    <tr key={`${method.name}:${method.line}`} className="border-b border-slate-100 last:border-0">
                      <td className="py-1 pr-3 font-mono text-xs text-slate-900">{method.name}</td>
                      <td className="py-1 pr-3 text-slate-700">{method.line}</td>
                      <td className="py-1 pr-3 text-slate-900">{method.cyclomaticComplexity}</td>
                      <td className="py-1 pr-3 text-slate-700">{method.rating}</td>
                      <td className="py-1 pr-3 text-slate-700">{method.codeLines}</td>
                      <td className="py-1 text-slate-700">{method.maxNesting}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </>
          ) : (
            <p className="text-sm text-slate-700">Methods were not measured because the code could not be converted into a syntax tree.</p>
          )}
        </section>

        <section className="mt-6 break-inside-avoid">
          <h2 className="mb-2 text-sm font-semibold uppercase tracking-wide text-slate-500">7. Analysis warnings and limitations</h2>
          <ul className="list-disc space-y-1 pl-5 text-sm text-slate-700">
            {result.warnings.map((warning) => <li key={warning}>{warning}</li>)}
            {GENERAL_LIMITATIONS.map((text) => <li key={text}>{text}</li>)}
          </ul>
        </section>

        <footer className="mt-8 border-t border-slate-200 pt-3 text-xs text-slate-500">
          Generated by CodeGuard - SWE314 Software Quality Assurance and Evolution project, Fall 2026-2027.
          Score = max(0, 100 - (Critical x 15 + High x 8 + Medium x 4 + Low x 1)).
        </footer>
      </article>
    </div>,
    document.body,
  );
}

export default ReportView;
