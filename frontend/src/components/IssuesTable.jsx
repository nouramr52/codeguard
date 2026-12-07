import { useMemo, useState } from 'react';
import { ArrowDownUp, ChevronRight, Search, ShieldCheck } from 'lucide-react';
import SeverityBadge from './SeverityBadge';
import { CATEGORIES, SEVERITIES, SEVERITY_RANK, categoryLabel } from '../utils/issueUtils';

const selectClass = 'rounded-md border border-slate-200 bg-white px-2.5 py-1.5 text-sm text-slate-700 focus:border-blue-500 focus:outline-none focus:ring-2 focus:ring-blue-500/20';

/** Table of findings with filtering by severity and category, text search and sorting. */
function IssuesTable({ result, selectedId, onSelect }) {
  const [severity, setSeverity] = useState('all');
  const [category, setCategory] = useState('all');
  const [search, setSearch] = useState('');
  const [sortBy, setSortBy] = useState('severity');

  const issues = result ? result.issues : [];

  const visibleIssues = useMemo(() => {
    const text = search.trim().toLowerCase();
    const filtered = issues.filter((issue) => {
      if (severity !== 'all' && issue.severity !== severity) return false;
      if (category !== 'all' && issue.categoryKey !== category) return false;
      if (text && !`${issue.title} ${issue.description} ${issue.ruleId}`.toLowerCase().includes(text)) return false;
      return true;
    });
    return [...filtered].sort((a, b) => {
      if (sortBy === 'severity') {
        return SEVERITY_RANK[a.severity] - SEVERITY_RANK[b.severity] || a.line - b.line;
      }
      return a.line - b.line || SEVERITY_RANK[a.severity] - SEVERITY_RANK[b.severity];
    });
  }, [issues, severity, category, search, sortBy]);

  let emptyMessage = null;
  if (!result) {
    emptyMessage = { title: 'No results yet', text: 'Detected defects will be listed here after the first analysis.' };
  } else if (issues.length === 0 && result.status === 'completed') {
    emptyMessage = {
      title: 'No defects found by the supported rules',
      text: 'All 22 checklist rules ran without findings. This does not guarantee that the program is free of bugs.',
      success: true,
    };
  } else if (issues.length === 0) {
    emptyMessage = { title: 'No findings from the checks that could run', text: 'The analysis was only partial, so the code cannot be considered defect-free.' };
  } else if (visibleIssues.length === 0) {
    emptyMessage = { title: 'No matching defects', text: 'No defect matches the current filters or search text.' };
  }

  return (
    <section className="rounded-lg border border-slate-200 bg-white" aria-label="Detected defects">
      <div className="flex flex-wrap items-center gap-2 border-b border-slate-200 p-3">
        <h2 className="mr-2 text-sm font-semibold text-slate-900">
          Detected defects {result && <span className="font-normal text-slate-500">({visibleIssues.length} of {issues.length})</span>}
        </h2>
        <div className="relative ml-auto">
          <Search size={14} className="pointer-events-none absolute left-2.5 top-2.5 text-slate-400" aria-hidden="true" />
          <input
            type="search"
            value={search}
            onChange={(event) => setSearch(event.target.value)}
            placeholder="Search defects"
            aria-label="Search by defect title or description"
            className={`${selectClass} w-48 pl-8`}
          />
        </div>
        <select value={severity} onChange={(event) => setSeverity(event.target.value)} className={selectClass} aria-label="Filter by severity">
          <option value="all">All severities</option>
          {SEVERITIES.map((item) => <option key={item} value={item}>{item}</option>)}
        </select>
        <select value={category} onChange={(event) => setCategory(event.target.value)} className={selectClass} aria-label="Filter by category">
          <option value="all">All categories</option>
          {CATEGORIES.map((item) => <option key={item.key} value={item.key}>{item.label}</option>)}
        </select>
        <label className="flex items-center gap-1.5 text-sm text-slate-600">
          <ArrowDownUp size={14} aria-hidden="true" />
          <span className="sr-only">Sort by</span>
          <select value={sortBy} onChange={(event) => setSortBy(event.target.value)} className={selectClass} aria-label="Sort defects">
            <option value="severity">Sort: severity</option>
            <option value="line">Sort: line number</option>
          </select>
        </label>
      </div>

      {emptyMessage ? (
        <div className="flex flex-col items-center px-6 py-10 text-center">
          {emptyMessage.success && <ShieldCheck className="mb-2 text-green-600" size={28} aria-hidden="true" />}
          <p className="font-medium text-slate-900">{emptyMessage.title}</p>
          <p className="mt-1 max-w-md text-sm text-slate-500">{emptyMessage.text}</p>
        </div>
      ) : (
        <div className="max-h-[520px] overflow-auto">
          <table className="w-full text-left text-sm">
            <thead className="sticky top-0 bg-slate-50 text-xs uppercase tracking-wide text-slate-500">
              <tr>
                <th scope="col" className="px-3 py-2 font-medium">Severity</th>
                <th scope="col" className="px-3 py-2 font-medium">Rule</th>
                <th scope="col" className="px-3 py-2 font-medium">Defect</th>
                <th scope="col" className="hidden px-3 py-2 font-medium xl:table-cell">Category</th>
                <th scope="col" className="px-3 py-2 text-right font-medium">Line</th>
                <th scope="col" className="hidden px-3 py-2 font-medium md:table-cell">Confidence</th>
                <th scope="col" className="px-3 py-2"><span className="sr-only">Details</span></th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {visibleIssues.map((issue) => {
                const selected = issue.id === selectedId;
                return (
                  <tr
                    key={issue.id}
                    onClick={() => onSelect(issue)}
                    className={`cursor-pointer ${selected ? 'bg-blue-50' : 'hover:bg-slate-50'}`}
                    aria-selected={selected}
                  >
                    <td className="whitespace-nowrap px-3 py-2"><SeverityBadge severity={issue.severity} /></td>
                    <td className="whitespace-nowrap px-3 py-2 font-mono text-xs text-slate-600">{issue.ruleId}</td>
                    <td className="px-3 py-2 text-slate-900">{issue.title}</td>
                    <td className="hidden px-3 py-2 text-slate-600 xl:table-cell">{categoryLabel(issue.categoryKey)}</td>
                    <td className="px-3 py-2 text-right font-mono text-xs text-slate-700">{issue.line}</td>
                    <td className="hidden px-3 py-2 text-slate-600 md:table-cell">{issue.confidence}</td>
                    <td className="px-3 py-2 text-right">
                      <button
                        type="button"
                        onClick={(event) => { event.stopPropagation(); onSelect(issue); }}
                        className="inline-flex items-center gap-0.5 whitespace-nowrap text-xs font-medium text-blue-700 hover:underline"
                      >
                        View details <ChevronRight size={13} aria-hidden="true" />
                      </button>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}

export default IssuesTable;
