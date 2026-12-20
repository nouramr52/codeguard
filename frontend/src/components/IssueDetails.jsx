import { useState } from 'react';
import { Check, Copy, MousePointerClick } from 'lucide-react';
import SeverityBadge from './SeverityBadge';
import { categoryLabel, formatLocation, getCodeSnippet } from '../utils/issueUtils';

function Section({ title, children }) {
  return (
    <div className="border-t border-slate-200 px-4 py-3">
      <h3 className="mb-1 text-xs font-medium uppercase tracking-wide text-slate-500">{title}</h3>
      {children}
    </div>
  );
}

/** Explanation, problematic code and suggested fix of the selected finding. */
function IssueDetails({ issue, analyzedSource }) {
  const [copied, setCopied] = useState(false);

  if (!issue) {
    return (
      <section className="flex h-full min-h-48 flex-col items-center justify-center rounded-lg border border-slate-200 bg-white p-6 text-center">
        <MousePointerClick className="mb-2 text-slate-400" size={26} aria-hidden="true" />
        <p className="font-medium text-slate-900">Select a defect</p>
        <p className="mt-1 max-w-xs text-sm text-slate-500">
          Choose a row in the table to see its explanation and suggested fix. The editor jumps to the affected line.
        </p>
      </section>
    );
  }

  const snippet = getCodeSnippet(analyzedSource, issue);

  async function copySuggestedCode() {
    try {
      await navigator.clipboard.writeText(issue.exampleFix);
      setCopied(true);
      setTimeout(() => setCopied(false), 1500);
    } catch {
      setCopied(false);
    }
  }

  return (
    <section className="rounded-lg border border-slate-200 bg-white" aria-label="Defect details">
      <div className="px-4 py-3">
        <div className="flex flex-wrap items-center gap-2">
          <SeverityBadge severity={issue.severity} />
          <span className="font-mono text-xs text-slate-500">{issue.ruleId}</span>
          {issue.relatedRules && issue.relatedRules.length > 1 && (
            <span className="text-xs text-slate-500">also covers {issue.relatedRules.filter((id) => id !== issue.ruleId).join(', ')}</span>
          )}
        </div>
        <h2 className="mt-2 text-base font-semibold text-slate-900">{issue.title}</h2>
        <dl className="mt-2 grid grid-cols-[auto_1fr] gap-x-3 gap-y-1 text-sm">
          <dt className="text-slate-500">Category</dt><dd className="text-slate-800">{categoryLabel(issue.categoryKey)}</dd>
          <dt className="text-slate-500">Location</dt>
          <dd className="text-slate-800">
            {formatLocation(issue)}{issue.relatedLine ? ` · related: line ${issue.relatedLine}` : ''}
          </dd>
          <dt className="text-slate-500">Confidence</dt><dd className="text-slate-800">{issue.confidence}</dd>
          {issue.qualityFactor && (
            <>
              <dt className="text-slate-500">Quality factor</dt><dd className="text-slate-800">{issue.qualityFactor}</dd>
            </>
          )}
          <dt className="text-slate-500">Detected by</dt><dd className="text-slate-800">{issue.source}</dd>
        </dl>
      </div>

      {snippet.length > 0 && (
        <Section title="Problematic code">
          <pre className="overflow-x-auto rounded-md bg-slate-900 p-3 font-mono text-xs leading-5 text-slate-100">
            {snippet.map((line) => (
              <div key={line.number}>
                <span className="mr-3 inline-block w-7 select-none text-right text-slate-500">{line.number}</span>
                {line.text}
              </div>
            ))}
          </pre>
        </Section>
      )}

      <Section title="Explanation">
        <p className="text-sm leading-relaxed text-slate-700">{issue.description}</p>
      </Section>

      {issue.whyItMatters && (
        <Section title="Why it matters">
          <p className="text-sm leading-relaxed text-slate-700">{issue.whyItMatters}</p>
        </Section>
      )}

      <Section title="Suggested fix">
        <p className="text-sm leading-relaxed text-slate-700">{issue.suggestion}</p>
        {issue.exampleFix && (
          <div className="mt-2">
            <div className="flex items-center justify-between">
              <span className="text-xs text-slate-500">Corrected example</span>
              <button
                type="button"
                onClick={copySuggestedCode}
                className="inline-flex items-center gap-1 rounded border border-slate-200 px-2 py-0.5 text-xs font-medium text-slate-700 hover:bg-slate-50"
              >
                {copied ? <Check size={12} aria-hidden="true" /> : <Copy size={12} aria-hidden="true" />}
                {copied ? 'Copied' : 'Copy suggested code'}
              </button>
            </div>
            <pre className="mt-1 overflow-x-auto rounded-md border border-green-200 bg-green-50 p-3 font-mono text-xs leading-5 text-green-900">{issue.exampleFix}</pre>
          </div>
        )}
      </Section>
    </section>
  );
}

export default IssueDetails;
