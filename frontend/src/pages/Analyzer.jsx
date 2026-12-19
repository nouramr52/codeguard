import { useEffect, useRef, useState } from 'react';
import { Eraser, FileText, Loader2, Play, TriangleAlert, Upload, XCircle } from 'lucide-react';
import CodeEditor from '../components/CodeEditor';
import AnalysisSummary from '../components/AnalysisSummary';
import IssuesTable from '../components/IssuesTable';
import IssueDetails from '../components/IssueDetails';
import ReportView from '../components/ReportView';
import { examples } from '../data/examples';
import { analyzeCode, fetchHealth } from '../services/analysisApi';

const FILENAME_PATTERN = /^[A-Za-z_$][A-Za-z0-9_$]*\.java$/;
// Same as LIMITS.maxFilenameLength in backend/utils/validation.js
const MAX_FILENAME_LENGTH = 100;
// Same limit as LIMITS.maxSourceLength in backend/utils/validation.js (counted in characters, not bytes)
const MAX_SOURCE_LENGTH = 200000;
// A UTF-8 character takes at most 4 bytes, so a bigger file can never fit; it is rejected without reading it
const MAX_UPLOAD_BYTES = MAX_SOURCE_LENGTH * 4;
// Same as LIMITS.maxLines in backend/utils/validation.js
const MAX_LINES = 5000;
// Java keywords, literals and restricted type names cannot be class names. Same list as
// RESERVED_CLASS_NAMES in backend/utils/validation.js; a backend test checks that both lists are identical.
const RESERVED_CLASS_NAMES = new Set([
  'abstract', 'assert', 'boolean', 'break', 'byte', 'case', 'catch', 'char', 'class', 'const', 'continue',
  'default', 'do', 'double', 'else', 'enum', 'extends', 'final', 'finally', 'float', 'for', 'goto', 'if',
  'implements', 'import', 'instanceof', 'int', 'interface', 'long', 'native', 'new', 'package', 'private',
  'protected', 'public', 'return', 'short', 'static', 'strictfp', 'super', 'switch', 'synchronized', 'this',
  'throw', 'throws', 'transient', 'try', 'void', 'volatile', 'while', 'true', 'false', 'null', '_',
  'permits', 'record', 'sealed', 'var', 'yield',
]);
// Control characters that are never valid in Java source (same pattern as CONTROL_CHARACTERS in the backend)
const CONTROL_CHARACTERS = /[\u0000-\u0008\u000B\u000E-\u001F\u007F]/;
const TOO_LONG_MESSAGE = 'The code is longer than 200,000 characters.';
const exampleGroups = [...new Set(examples.map((example) => example.group))];

const buttonClass = 'inline-flex items-center gap-1.5 rounded-md border border-slate-200 bg-white px-3 py-1.5 text-sm font-medium text-slate-700 hover:bg-slate-50 disabled:cursor-not-allowed disabled:opacity-50';

// A final line break does not start a new line of code (same rule as the backend and the analyzer)
function countLines(text) {
  return text === '' ? 0 : text.replace(/\r?\n$/, '').split('\n').length;
}

/** Returns a message when the code breaks a rule that the backend enforces (size, control characters), otherwise null. */
function sourceProblem(text) {
  if (text.length > MAX_SOURCE_LENGTH) return TOO_LONG_MESSAGE;
  if (countLines(text) > MAX_LINES) return 'The code has more than 5,000 lines.';
  if (CONTROL_CHARACTERS.test(text)) return 'The code contains control characters that Java does not allow (for example a null character).';
  return null;
}

/** Main workspace: editor on the left, summary on the right, issues below. */
function Analyzer({ settings, workspace, setWorkspace, analysis, setAnalysis }) {
  const [isAnalyzing, setIsAnalyzing] = useState(false);
  const [error, setError] = useState(null);
  const [notice, setNotice] = useState(null);
  const [selection, setSelection] = useState(null);
  const [reportOpen, setReportOpen] = useState(false);
  const [backendProblem, setBackendProblem] = useState(null);
  const fileInputRef = useRef(null);

  const { filename, sourceCode } = workspace;
  const filenameReserved = FILENAME_PATTERN.test(filename) && RESERVED_CLASS_NAMES.has(filename.slice(0, -'.java'.length));
  const filenameValid = FILENAME_PATTERN.test(filename) && filename.length <= MAX_FILENAME_LENGTH && !filenameReserved;
  const result = analysis ? analysis.result : null;

  // Results become outdated as soon as the code, file name or settings differ from the analyzed version
  const isOutdated = Boolean(analysis) && (
    analysis.snapshot.sourceCode !== sourceCode
    || analysis.snapshot.filename !== filename
    || JSON.stringify(analysis.snapshot.settings) !== JSON.stringify(settings)
  );

  // Check once whether the backend and the Java analyzer are available
  useEffect(() => {
    fetchHealth()
      .then((health) => {
        if (!health.analyzer.available) {
          setBackendProblem(!health.analyzer.javaAvailable
            ? 'Java was not found by the backend. Install JDK 17+ and set JAVA_HOME or PATH, then restart the backend.'
            : 'The Java analyzer has not been built. Run "npm run build:analyzer" and restart the backend.');
        }
      })
      .catch(() => setBackendProblem('The backend is not reachable. Start it with "npm run dev" from the project folder.'));
  }, []);

  async function handleAnalyze() {
    if (isAnalyzing || !sourceCode.trim() || !filenameValid) return;
    setIsAnalyzing(true);
    setError(null);
    setNotice(null);
    const snapshot = { sourceCode, filename, settings };
    try {
      const response = await analyzeCode(filename, sourceCode, settings);
      setAnalysis({ result: response, snapshot });
      setSelection(null);
      setBackendProblem(null);
    } catch (analysisError) {
      setError(analysisError.message);
    } finally {
      setIsAnalyzing(false);
    }
  }

  function updateCode(text) {
    setWorkspace({ ...workspace, sourceCode: text });
  }

  function loadExample(id) {
    const example = examples.find((item) => item.id === id);
    if (example) {
      setWorkspace({ filename: example.filename, sourceCode: example.code });
      setSelection(null);
      setNotice(null);
    }
  }

  async function handleUpload(event) {
    const file = event.target.files[0];
    event.target.value = ''; // allows uploading the same file again
    if (!file) return;
    // Same rule as FILENAME_PATTERN: the extension must be exactly ".java"
    if (!file.name.endsWith('.java')) {
      setNotice('Only .java files can be uploaded.');
      return;
    }
    if (file.size > MAX_UPLOAD_BYTES) {
      setNotice(`The file was not loaded. ${TOO_LONG_MESSAGE}`);
      return;
    }
    let text;
    try {
      text = await file.text();
    } catch {
      setNotice('The file could not be read. Please try again or choose another file.');
      return;
    }
    const problem = sourceProblem(text);
    if (problem) {
      setNotice(`The file was not loaded. ${problem}`);
      return;
    }
    setWorkspace({ filename: file.name, sourceCode: text });
    setSelection(null);
    setNotice(null);
  }

  function handleClear() {
    setWorkspace({ filename: 'Main.java', sourceCode: '' });
    setAnalysis(null);
    setSelection(null);
    setError(null);
    setNotice(null);
  }

  function selectIssue(issue) {
    setSelection({ issue, time: Date.now() });
  }

  const lineCount = countLines(sourceCode);
  const sourceInvalid = sourceProblem(sourceCode);
  const selectedIssue = selection ? selection.issue : null;

  return (
    <main className="mx-auto max-w-[1600px] space-y-4 px-4 py-4 sm:px-6">
      {backendProblem && (
        <div className="flex items-start gap-2 rounded-md border border-red-200 bg-red-50 px-4 py-2.5 text-sm text-red-800" role="alert">
          <XCircle size={16} className="mt-0.5 shrink-0" aria-hidden="true" /> {backendProblem}
        </div>
      )}
      {error && (
        <div className="flex items-start gap-2 rounded-md border border-red-200 bg-red-50 px-4 py-2.5 text-sm text-red-800" role="alert">
          <XCircle size={16} className="mt-0.5 shrink-0" aria-hidden="true" />
          <span><span className="font-medium">Analysis failed.</span> {error}</span>
        </div>
      )}
      {isOutdated && (
        <div className="flex items-start gap-2 rounded-md border border-amber-200 bg-amber-50 px-4 py-2.5 text-sm text-amber-900" role="status">
          <TriangleAlert size={16} className="mt-0.5 shrink-0" aria-hidden="true" />
          The code, file name or settings changed after the last analysis. The results below belong to the previous version - analyze again to update them.
        </div>
      )}

      <div className="grid gap-4 lg:grid-cols-[minmax(0,58fr)_minmax(0,42fr)]">
        {/* Left panel: editor */}
        <section className="flex flex-col rounded-lg border border-slate-200 bg-white" aria-label="Java source code">
          <div className="flex flex-wrap items-center gap-2 border-b border-slate-200 p-3">
            <div className="flex flex-col">
              <label htmlFor="filename" className="sr-only">File name</label>
              <div className="flex items-center gap-1.5">
                <FileText size={15} className="text-slate-400" aria-hidden="true" />
                <input
                  id="filename"
                  value={filename}
                  onChange={(event) => setWorkspace({ ...workspace, filename: event.target.value.trim() })}
                  aria-invalid={!filenameValid}
                  className={`w-48 rounded-md border px-2 py-1 font-mono text-sm focus:outline-none focus:ring-2 ${
                    filenameValid ? 'border-slate-200 focus:border-blue-500 focus:ring-blue-500/20' : 'border-red-400 focus:ring-red-500/20'
                  }`}
                />
              </div>
            </div>
            <div className="ml-auto flex flex-wrap items-center gap-2">
              <input ref={fileInputRef} type="file" accept=".java" onChange={handleUpload} className="hidden" aria-hidden="true" tabIndex={-1} />
              <button type="button" onClick={() => fileInputRef.current.click()} className={buttonClass}>
                <Upload size={15} aria-hidden="true" /> Upload Java File
              </button>
              <select
                value=""
                onChange={(event) => loadExample(event.target.value)}
                className="rounded-md border border-slate-200 bg-white px-2.5 py-1.5 text-sm text-slate-700 focus:border-blue-500 focus:outline-none focus:ring-2 focus:ring-blue-500/20"
                aria-label="Load example"
              >
                <option value="" disabled>Load Example...</option>
                {exampleGroups.map((group) => (
                  <optgroup key={group} label={group}>
                    {examples.filter((example) => example.group === group).map((example) => (
                      <option key={example.id} value={example.id}>{example.label}</option>
                    ))}
                  </optgroup>
                ))}
              </select>
              <button type="button" onClick={handleClear} className={buttonClass}>
                <Eraser size={15} aria-hidden="true" /> Clear
              </button>
              <button
                type="button"
                onClick={handleAnalyze}
                disabled={isAnalyzing || !sourceCode.trim() || !filenameValid || Boolean(sourceInvalid)}
                className="inline-flex items-center gap-1.5 rounded-md bg-blue-600 px-4 py-1.5 text-sm font-medium text-white hover:bg-blue-700 disabled:cursor-not-allowed disabled:bg-slate-300"
              >
                {isAnalyzing ? <Loader2 size={15} className="animate-spin" aria-hidden="true" /> : <Play size={15} aria-hidden="true" />}
                {isAnalyzing ? 'Analyzing...' : 'Analyze Code'}
              </button>
            </div>
          </div>
          {!filenameValid && (
            <p className="border-b border-slate-200 bg-red-50 px-3 py-1.5 text-xs text-red-700">
              {filenameReserved
                ? `"${filename.slice(0, -'.java'.length)}" is a reserved Java word and cannot be a class name. Choose another file name, for example Main.java.`
                : 'Enter a valid Java file name, for example Main.java (letters, digits and _ only, ending in .java, at most 100 characters).'}
            </p>
          )}
          {sourceInvalid && (
            <p className="border-b border-slate-200 bg-red-50 px-3 py-1.5 text-xs text-red-700" role="alert">
              {sourceInvalid} Correct the code to analyze it.
            </p>
          )}
          {notice && <p className="border-b border-slate-200 bg-amber-50 px-3 py-1.5 text-xs text-amber-900">{notice}</p>}

          <div className="h-[460px] lg:h-[600px]">
            <CodeEditor
              value={sourceCode}
              onChange={updateCode}
              issues={result && !isOutdated ? result.issues : []}
              selection={selection}
              onAnalyzeShortcut={sourceInvalid ? undefined : handleAnalyze}
            />
          </div>

          <div className="flex items-center gap-4 border-t border-slate-200 px-3 py-1.5 text-xs text-slate-500">
            <span>Java</span>
            <span>{lineCount} lines</span>
            <span>{sourceCode.length} characters</span>
            <span className="ml-auto hidden sm:inline">Ctrl+Enter to analyze</span>
          </div>
        </section>

        {/* Right panel: summary */}
        <div className="flex flex-col gap-3">
          <AnalysisSummary result={result} isAnalyzing={isAnalyzing} isOutdated={isOutdated} />
          {result && (
            <button type="button" onClick={() => setReportOpen(true)} className={`${buttonClass} justify-center`}>
              <FileText size={15} aria-hidden="true" /> View and Export Report
            </button>
          )}
          {result && result.warnings.length > 0 && (
            <div className="rounded-lg border border-amber-200 bg-amber-50 p-3 text-sm text-amber-900">
              <p className="mb-1 flex items-center gap-1.5 font-medium"><TriangleAlert size={14} aria-hidden="true" /> Analysis notes</p>
              <ul className="list-disc space-y-1 pl-5 text-xs leading-relaxed">
                {result.warnings.map((warning) => <li key={warning}>{warning}</li>)}
              </ul>
            </div>
          )}
        </div>
      </div>

      <div className="grid items-start gap-4 lg:grid-cols-[minmax(0,58fr)_minmax(0,42fr)]">
        <IssuesTable result={result} selectedId={selectedIssue ? selectedIssue.id : null} onSelect={selectIssue} />
        <div className="lg:sticky lg:top-18">
          <IssueDetails issue={selectedIssue} analyzedSource={analysis ? analysis.snapshot.sourceCode : ''} />
        </div>
      </div>

      {reportOpen && result && (
        <ReportView result={result} snapshot={analysis.snapshot} isOutdated={isOutdated} onClose={() => setReportOpen(false)} />
      )}
    </main>
  );
}

export default Analyzer;
