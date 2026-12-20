import { useState } from 'react';
import { CheckCircle2, CircleHelp, Clock, FileCode2, Gauge, Loader2, ScanSearch, TriangleAlert, XCircle } from 'lucide-react';
import SeverityChart from './SeverityChart';
import { CATEGORIES, QUALITY_FACTORS, SEVERITIES, SEVERITY_STYLES, formatDensity, scoreColor } from '../utils/issueUtils';

function ScoreRing({ score, provisional }) {
  const radius = 52;
  const circumference = 2 * Math.PI * radius;
  const offset = circumference * (1 - score / 100);
  const color = provisional ? '#94A3B8' : scoreColor(score);
  return (
    <svg width="128" height="128" viewBox="0 0 128 128" role="img" aria-label={`Quality score ${score} out of 100`}>
      <circle cx="64" cy="64" r={radius} fill="none" stroke="#E2E8F0" strokeWidth="10" />
      <circle
        cx="64" cy="64" r={radius} fill="none" stroke={color} strokeWidth="10" strokeLinecap="round"
        strokeDasharray={circumference} strokeDashoffset={offset} transform="rotate(-90 64 64)"
      />
      <text x="64" y="62" textAnchor="middle" className="fill-slate-900" fontSize="30" fontWeight="600">{score}</text>
      <text x="64" y="82" textAnchor="middle" className="fill-slate-500" fontSize="12">/ 100</text>
    </svg>
  );
}

function StatusRow({ icon: Icon, label, value, tone = 'text-slate-700' }) {
  return (
    <div className="flex items-center justify-between py-1.5 text-sm">
      <span className="flex items-center gap-2 text-slate-500"><Icon size={14} aria-hidden="true" />{label}</span>
      <span className={`font-medium ${tone}`}>{value}</span>
    </div>
  );
}

/** Right-hand panel: quality score, defect counts, chart and analysis status. */
function AnalysisSummary({ result, isAnalyzing, isOutdated }) {
  const [showFormula, setShowFormula] = useState(false);

  if (!result) {
    return (
      <section className="flex h-full flex-col items-center justify-center rounded-lg border border-slate-200 bg-white p-8 text-center">
        {isAnalyzing ? (
          <>
            <Loader2 className="mb-3 animate-spin text-blue-600" size={28} aria-hidden="true" />
            <p className="font-medium text-slate-900">Analyzing your code...</p>
            <p className="mt-1 text-sm text-slate-500">Compiling and inspecting the syntax tree.</p>
          </>
        ) : (
          <>
            <ScanSearch className="mb-3 text-slate-400" size={32} aria-hidden="true" />
            <p className="font-medium text-slate-900">No analysis yet</p>
            <p className="mt-1 max-w-xs text-sm text-slate-500">
              Paste Java code, upload a .java file or load an example, then select Analyze Code.
              The quality score and defect statistics will appear here.
            </p>
          </>
        )}
      </section>
    );
  }

  const provisional = result.scoreIsProvisional;
  const compilation = result.compilationSuccessful === null
    ? { label: 'Not checked', tone: 'text-slate-500', icon: CircleHelp }
    : result.compilationSuccessful
      ? { label: 'Successful', tone: 'text-green-700', icon: CheckCircle2 }
      : { label: 'Failed', tone: 'text-red-700', icon: XCircle };
  const maxCategory = Math.max(1, ...Object.values(result.categoryCounts));

  return (
    <section className={`rounded-lg border border-slate-200 bg-white ${isOutdated ? 'opacity-60' : ''}`} aria-label="Analysis summary">
      <div className="flex items-center gap-5 border-b border-slate-200 p-5">
        <ScoreRing score={result.qualityScore} provisional={provisional} />
        <div className="min-w-0 flex-1">
          <p className="text-xs font-medium uppercase tracking-wide text-slate-500">Quality score</p>
          <p className="mt-0.5 text-xl font-semibold text-slate-900">{result.qualityLevel}</p>
          {provisional && (
            <p className="mt-1 inline-flex items-center gap-1 rounded bg-amber-50 px-2 py-0.5 text-xs font-medium text-amber-800">
              <TriangleAlert size={12} aria-hidden="true" /> Provisional - analysis incomplete
            </p>
          )}
          <p className="mt-2 text-sm text-slate-600">
            <span className="font-semibold text-slate-900">{result.totalIssues}</span> {result.totalIssues === 1 ? 'defect' : 'defects'} detected
          </p>
          <button
            type="button"
            onClick={() => setShowFormula(!showFormula)}
            className="mt-1 inline-flex items-center gap-1 text-xs text-blue-700 hover:underline"
            aria-expanded={showFormula}
          >
            <CircleHelp size={12} aria-hidden="true" /> How is this calculated?
          </button>
        </div>
      </div>

      {showFormula && (
        <div className="border-b border-slate-200 bg-slate-50 px-5 py-3 text-xs leading-relaxed text-slate-600">
          <p className="font-mono text-slate-800">Score = max(0, 100 - (Critical x 15 + High x 8 + Medium x 4 + Low x 1))</p>
          <p className="mt-1">90-100 Excellent, 75-89 Good, 50-74 Needs Improvement, 0-49 Poor.</p>
          <p className="mt-1">
            This is a custom educational metric defined by the CodeGuard project, not an industry standard.
            A score of 100 means no supported rule found a defect; it does not guarantee bug-free software.
          </p>
        </div>
      )}

      <div className="grid grid-cols-4 gap-2 border-b border-slate-200 p-4">
        {SEVERITIES.map((severity) => {
          const style = SEVERITY_STYLES[severity];
          const Icon = style.icon;
          return (
            <div key={severity} className="rounded-md border border-slate-200 px-2 py-2 text-center">
              <p className="text-xl font-semibold text-slate-900">{result.severityCounts[severity.toLowerCase()]}</p>
              <p className="mt-0.5 flex items-center justify-center gap-1 text-xs font-medium" style={{ color: style.color }}>
                <Icon size={12} aria-hidden="true" />{severity}
              </p>
            </div>
          );
        })}
      </div>

      <div className="grid gap-4 border-b border-slate-200 p-4 sm:grid-cols-2">
        <div>
          <h3 className="mb-2 text-xs font-medium uppercase tracking-wide text-slate-500">By category</h3>
          <ul className="space-y-2">
            {CATEGORIES.map((category) => {
              const count = result.categoryCounts[category.key];
              return (
                <li key={category.key} className="text-sm">
                  <div className="flex justify-between text-slate-700">
                    <span>{category.label}</span>
                    <span className="font-medium text-slate-900">{count}</span>
                  </div>
                  <div className="mt-1 h-1.5 rounded-full bg-slate-100">
                    <div className="h-1.5 rounded-full bg-blue-600" style={{ width: `${(count / maxCategory) * 100}%` }} />
                  </div>
                </li>
              );
            })}
          </ul>
        </div>
        <div>
          <h3 className="mb-1 text-xs font-medium uppercase tracking-wide text-slate-500">By severity</h3>
          <SeverityChart severityCounts={result.severityCounts} />
        </div>
      </div>

      {result.factorCounts && (
        <div className="border-b border-slate-200 p-4">
          <h3 className="mb-2 text-xs font-medium uppercase tracking-wide text-slate-500">By quality factor</h3>
          <ul className="grid grid-cols-2 gap-x-6 gap-y-1">
            {QUALITY_FACTORS.map((factor) => (
              <li key={factor} className="flex justify-between text-sm text-slate-700">
                <span>{factor}</span>
                <span className="font-medium text-slate-900">{result.factorCounts[factor]}</span>
              </li>
            ))}
          </ul>
        </div>
      )}

      <div className="px-4 py-2">
        <StatusRow icon={compilation.icon} label="Compilation" value={compilation.label} tone={compilation.tone} />
        <StatusRow
          icon={FileCode2}
          label="AST analysis"
          value={result.astAnalysisCompleted ? 'Completed' : 'Not possible'}
          tone={result.astAnalysisCompleted ? 'text-green-700' : 'text-amber-700'}
        />
        <StatusRow
          icon={ScanSearch}
          label="Result"
          value={result.status === 'completed' ? 'Complete analysis' : 'Partial analysis'}
          tone={result.status === 'completed' ? 'text-slate-700' : 'text-amber-700'}
        />
        {result.metrics && (
          <StatusRow
            icon={Gauge}
            label="Defect density"
            value={`${formatDensity(result.metrics.defectsPerKloc)} (weighted ${result.metrics.weightedDefectsPerKloc ?? 'not defined'})`}
          />
        )}
        <StatusRow icon={Clock} label="Duration" value={`${(result.durationMs / 1000).toFixed(2)} s · ${result.totalLines} lines`} />
      </div>
    </section>
  );
}

export default AnalysisSummary;
