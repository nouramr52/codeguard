import { useEffect, useRef } from 'react';
import Editor from '@monaco-editor/react';

// Monaco marker severities (numbers defined by Monaco)
const MARKER_SEVERITY = { Critical: 8, High: 8, Medium: 4, Low: 2 };

/**
 * Java code editor based on Monaco (the editor used in VS Code).
 * Shows squiggly underlines for the latest findings and highlights the selected issue.
 */
function CodeEditor({ value, onChange, issues, selection, onAnalyzeShortcut }) {
  const editorRef = useRef(null);
  const monacoRef = useRef(null);
  const decorationsRef = useRef(null);
  const shortcutRef = useRef(onAnalyzeShortcut);
  shortcutRef.current = onAnalyzeShortcut;

  function handleMount(editor, monaco) {
    editorRef.current = editor;
    monacoRef.current = monaco;
    decorationsRef.current = editor.createDecorationsCollection([]);
    // Ctrl+Enter (Cmd+Enter on macOS) starts the analysis
    editor.addCommand(monaco.KeyMod.CtrlCmd | monaco.KeyCode.Enter, () => shortcutRef.current?.());
    updateMarkers(issues);
  }

  function updateMarkers(currentIssues) {
    const editor = editorRef.current;
    const monaco = monacoRef.current;
    if (!editor || !monaco || !editor.getModel()) return;
    const model = editor.getModel();
    const markers = (currentIssues || []).map((issue) => {
      const line = Math.min(Math.max(issue.line, 1), model.getLineCount());
      return {
        startLineNumber: line,
        startColumn: issue.column || 1,
        endLineNumber: line,
        endColumn: model.getLineMaxColumn(line),
        message: `${issue.ruleId}: ${issue.title}\n${issue.description}`,
        severity: MARKER_SEVERITY[issue.severity] || 2,
      };
    });
    monaco.editor.setModelMarkers(model, 'codeguard', markers);
  }

  // Refresh the underlines whenever the list of issues changes
  useEffect(() => {
    updateMarkers(issues);
  }, [issues]);

  // Highlight and scroll to the selected issue (selection.time changes on every click)
  useEffect(() => {
    const editor = editorRef.current;
    const monaco = monacoRef.current;
    if (!editor || !monaco || !decorationsRef.current) return;
    const selectedIssue = selection?.issue;
    if (!selectedIssue) {
      decorationsRef.current.clear();
      return;
    }
    const model = editor.getModel();
    const lastLine = model.getLineCount();
    const start = Math.min(Math.max(selectedIssue.line, 1), lastLine);
    const end = Math.min(Math.max(selectedIssue.endLine || start, start), lastLine);
    const decorations = [{
      range: new monaco.Range(start, 1, end, 1),
      options: { isWholeLine: true, className: 'cg-selected-line', glyphMarginClassName: 'cg-selected-glyph' },
    }];
    if (selectedIssue.relatedLine && selectedIssue.relatedLine <= lastLine) {
      decorations.push({
        range: new monaco.Range(selectedIssue.relatedLine, 1, selectedIssue.relatedLine, 1),
        options: { isWholeLine: true, className: 'cg-related-line' },
      });
    }
    decorationsRef.current.set(decorations);
    editor.revealLineInCenter(start);
    editor.setPosition({ lineNumber: start, column: selectedIssue.column || 1 });
    editor.focus();
  }, [selection]);

  return (
    <Editor
      height="100%"
      language="java"
      value={value}
      onChange={(text) => onChange(text ?? '')}
      onMount={handleMount}
      loading={<div className="p-4 text-sm text-slate-500">Loading editor...</div>}
      options={{
        fontFamily: 'Consolas, "Cascadia Code", "Courier New", monospace',
        fontSize: 13.5,
        lineHeight: 20,
        minimap: { enabled: false },
        glyphMargin: true,
        tabSize: 4,
        insertSpaces: true,
        scrollBeyondLastLine: false,
        automaticLayout: true,
        renderLineHighlight: 'line',
        padding: { top: 10, bottom: 10 },
      }}
    />
  );
}

export default CodeEditor;
