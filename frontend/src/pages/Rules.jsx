import { useEffect, useState } from 'react';
import { Loader2, Link2 } from 'lucide-react';
import SeverityBadge from '../components/SeverityBadge';
import { fetchRules } from '../services/analysisApi';

function CodeBlock({ title, code, tone }) {
  return (
    <div className="min-w-0">
      <p className="mb-1 text-xs font-medium text-slate-500">{title}</p>
      <pre className={`overflow-x-auto rounded-md border p-2.5 font-mono text-xs leading-5 ${tone}`}>{code}</pre>
    </div>
  );
}

/** Lists all supported detection rules, loaded from GET /api/rules. */
function Rules() {
  const [data, setData] = useState(null);
  const [error, setError] = useState(null);
  const [category, setCategory] = useState('all');

  useEffect(() => {
    fetchRules().then(setData).catch((loadError) => setError(loadError.message));
  }, []);

  if (error) {
    return <main className="mx-auto max-w-5xl px-6 py-8 text-sm text-red-700">Could not load the rules: {error}</main>;
  }
  if (!data) {
    return (
      <main className="mx-auto flex max-w-5xl items-center gap-2 px-6 py-8 text-sm text-slate-500">
        <Loader2 size={16} className="animate-spin" aria-hidden="true" /> Loading rules...
      </main>
    );
  }

  const visibleCategories = data.categories.filter((item) => category === 'all' || item.key === category);
  const checklistCount = data.rules.filter((rule) => rule.id !== 'CMP-01').length;

  return (
    <main className="mx-auto max-w-5xl px-4 py-6 sm:px-6">
      <h1 className="text-xl font-semibold text-slate-900">Detection rules</h1>
      <p className="mt-1 max-w-3xl text-sm text-slate-600">
        CodeGuard implements all {checklistCount} checklist entries of the SWE314 project specification in four categories.
        Each rule describes how it is detected and which cases it cannot detect.
      </p>

      <div className="mt-4 flex flex-wrap gap-2" role="group" aria-label="Filter by category">
        {[{ key: 'all', name: 'All categories' }, ...data.categories].map((item) => (
          <button
            key={item.key}
            type="button"
            onClick={() => setCategory(item.key)}
            aria-pressed={category === item.key}
            className={`rounded-md border px-3 py-1.5 text-sm font-medium ${
              category === item.key ? 'border-blue-600 bg-blue-600 text-white' : 'border-slate-200 bg-white text-slate-700 hover:bg-slate-50'
            }`}
          >
            {item.name}
          </button>
        ))}
      </div>

      {visibleCategories.map((item, index) => {
        const rules = data.rules.filter((rule) => rule.categoryKey === item.key);
        return (
          <section key={item.key} className="mt-6">
            <h2 className="mb-3 text-base font-semibold text-slate-900">
              {data.categories.indexOf(item) + 1 || index + 1}. {item.name}
              <span className="ml-2 text-sm font-normal text-slate-500">{rules.filter((rule) => rule.id !== 'CMP-01').length} checklist entries</span>
            </h2>
            <div className="space-y-3">
              {rules.map((rule) => (
                <article key={rule.id} className="rounded-lg border border-slate-200 bg-white p-4">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="rounded bg-slate-100 px-1.5 py-0.5 font-mono text-xs font-medium text-slate-700">{rule.id}</span>
                    <h3 className="font-semibold text-slate-900">{rule.name}</h3>
                    <span className="ml-auto flex items-center gap-2 text-xs text-slate-500">
                      Quality factor: <span className="font-medium text-slate-700">{rule.qualityFactor}</span>
                      Detection: <span className="font-medium text-slate-700">{rule.detection}</span>
                      <SeverityBadge severity={rule.severity} />
                    </span>
                  </div>
                  {rule.sharedWith && (
                    <p className="mt-2 inline-flex items-center gap-1 rounded bg-blue-50 px-2 py-0.5 text-xs text-blue-800">
                      <Link2 size={12} aria-hidden="true" /> Shares one implementation with {rule.sharedWith}; each finding lists both IDs.
                    </p>
                  )}
                  <p className="mt-2 text-sm text-slate-700">{rule.description}</p>
                  <p className="mt-2 text-sm text-slate-600"><span className="font-medium text-slate-800">How it is detected: </span>{rule.detectionDetails}</p>
                  <div className="mt-3 grid gap-3 md:grid-cols-2">
                    <CodeBlock title="Example" code={rule.example} tone="border-red-200 bg-red-50/50 text-slate-800" />
                    <CodeBlock title="Suggested correction" code={rule.correction} tone="border-green-200 bg-green-50/60 text-slate-800" />
                  </div>
                  <p className="mt-3 text-xs leading-relaxed text-slate-500"><span className="font-medium text-slate-700">Limitations: </span>{rule.limitations}</p>
                </article>
              ))}
            </div>
          </section>
        );
      })}

      {data.qualityFactors && (
        <section className="mt-8 rounded-lg border border-slate-200 bg-white p-4 text-sm text-slate-600">
          <h2 className="mb-1 font-semibold text-slate-900">Quality factors</h2>
          <p>Every rule is assigned to the McCall quality factor it mainly protects. The assignment is a design decision of this project.</p>
          <dl className="mt-2 space-y-1">
            {data.qualityFactors.map((factor) => (
              <div key={factor.key}><dt className="inline font-medium text-slate-800">{factor.key}: </dt><dd className="inline">{factor.definition}</dd></div>
            ))}
          </dl>
        </section>
      )}

      <section className="mt-4 rounded-lg border border-slate-200 bg-white p-4 text-sm text-slate-600">
        <h2 className="mb-1 font-semibold text-slate-900">Severity and confidence</h2>
        <p><span className="font-medium text-slate-800">Critical</span> - serious defects with a high risk of failure (for example definite integer division by zero).
          {' '}<span className="font-medium text-slate-800">High</span> - compilation errors and substantial programming defects.
          {' '}<span className="font-medium text-slate-800">Medium</span> - possible logic defects and risky practices.
          {' '}<span className="font-medium text-slate-800">Low</span> - naming, documentation and maintainability issues.</p>
        <p className="mt-2"><span className="font-medium text-slate-800">Definite</span> findings are certain from the code alone.
          {' '}<span className="font-medium text-slate-800">Potential</span> findings depend on runtime values or the author's intention and need human review.</p>
      </section>
    </main>
  );
}

export default Rules;
