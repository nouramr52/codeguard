import { useState } from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import Analyzer from '../pages/Analyzer';
import { analyzeCode } from '../services/analysisApi';

// The Monaco editor needs a real browser, so a plain text area stands in for it
vi.mock('../components/CodeEditor', () => ({
  default: ({ value, onChange }) => (
    <textarea aria-label="code" value={value} onChange={(event) => onChange(event.target.value)} />
  ),
}));
// A complete response of POST /api/analyze for clean code
const cleanResult = {
  status: 'completed',
  filename: 'Main.java',
  analyzedClassName: 'Main',
  compilationSuccessful: true,
  compilerAvailable: true,
  astAnalysisCompleted: true,
  durationMs: 5,
  totalLines: 1,
  totalIssues: 0,
  qualityScore: 100,
  qualityLevel: 'Excellent',
  scoreIsProvisional: false,
  severityCounts: { critical: 0, high: 0, medium: 0, low: 0 },
  categoryCounts: { syntax: 0, variables: 0, logic: 0, maintainability: 0 },
  issues: [],
  warnings: [],
  skippedChecks: [],
};
vi.mock('../services/analysisApi', () => ({
  fetchHealth: vi.fn(() => Promise.resolve({ analyzer: { available: true, javaAvailable: true } })),
  analyzeCode: vi.fn(),
}));

const settings = { maxNestingDepth: 3, maxMethodLines: 30, maxParameters: 5, minDuplicateStatements: 4 };
let workspaceHistory;

/** Keeps the workspace in state like App.jsx does, and records every value that was set. */
function Harness({ initial }) {
  const [workspace, setWorkspace] = useState(initial);
  const [analysis, setAnalysis] = useState(null);
  workspaceHistory.push(workspace);
  return (
    <Analyzer settings={settings} workspace={workspace} setWorkspace={setWorkspace} analysis={analysis} setAnalysis={setAnalysis} />
  );
}

function renderAnalyzer(initial = { filename: 'Main.java', sourceCode: 'public class Main {}' }) {
  workspaceHistory = [];
  return render(<Harness initial={initial} />);
}

const analyzeButton = () => screen.getByRole('button', { name: /analyze code/i });
const fileInput = (container) => container.querySelector('input[type="file"]');

beforeEach(() => {
  vi.clearAllMocks();
  analyzeCode.mockResolvedValue(cleanResult);
});

describe('TC-FE-05 file name rules', () => {
  it('enables Analyze for a valid file name and code', async () => {
    renderAnalyzer();
    await waitFor(() => expect(analyzeButton()).toBeEnabled());
  });

  it('disables Analyze and explains a file name with a reserved Java word', () => {
    renderAnalyzer({ filename: 'class.java', sourceCode: 'public class Main {}' });
    expect(analyzeButton()).toBeDisabled();
    expect(screen.getByText(/reserved Java word/)).toBeInTheDocument();
  });

  it('disables Analyze for a file name without .java', () => {
    renderAnalyzer({ filename: 'Main.txt', sourceCode: 'x' });
    expect(analyzeButton()).toBeDisabled();
    expect(screen.getByText(/Enter a valid Java file name/)).toBeInTheDocument();
  });

  it('disables Analyze for a file name of 101 characters', () => {
    renderAnalyzer({ filename: `${'A'.repeat(96)}.java`, sourceCode: 'x' });
    expect(analyzeButton()).toBeDisabled();
  });

  it('accepts a file name of exactly 100 characters', () => {
    renderAnalyzer({ filename: `${'A'.repeat(95)}.java`, sourceCode: 'x' });
    expect(analyzeButton()).toBeEnabled();
  });
});

describe('TC-FE-06 source code limits', () => {
  it('disables Analyze and shows an alert when the code is longer than 200,000 characters', () => {
    renderAnalyzer({ filename: 'Main.java', sourceCode: 'a'.repeat(200001) });
    expect(analyzeButton()).toBeDisabled();
    expect(screen.getByRole('alert')).toHaveTextContent('longer than 200,000 characters');
  });

  it('accepts exactly 200,000 characters', () => {
    renderAnalyzer({ filename: 'Main.java', sourceCode: 'a'.repeat(200000) });
    expect(analyzeButton()).toBeEnabled();
  });

  it('counts a final line break as part of the last line, not as an extra line', () => {
    renderAnalyzer({ filename: 'Main.java', sourceCode: `${'x\n'.repeat(5000)}` });
    expect(analyzeButton()).toBeEnabled();
    expect(screen.getByText('5000 lines')).toBeInTheDocument();
  });

  it('rejects 5,001 lines', () => {
    renderAnalyzer({ filename: 'Main.java', sourceCode: 'x\n'.repeat(5000) + 'x' });
    expect(analyzeButton()).toBeDisabled();
    expect(screen.getByRole('alert')).toHaveTextContent('more than 5,000 lines');
  });

  it('rejects control characters such as a null character', () => {
    renderAnalyzer({ filename: 'Main.java', sourceCode: 'int x;\u0000' });
    expect(analyzeButton()).toBeDisabled();
    expect(screen.getByRole('alert')).toHaveTextContent('control characters');
  });

  it('allows tabs and line breaks', () => {
    renderAnalyzer({ filename: 'Main.java', sourceCode: 'class A {\r\n\tint x;\r\n}' });
    expect(analyzeButton()).toBeEnabled();
  });
});

describe('TC-FE-07 analyzing and uploading', () => {
  it('sends the file name, code and settings to the backend', async () => {
    renderAnalyzer();
    await userEvent.click(analyzeButton());
    await waitFor(() => expect(analyzeCode).toHaveBeenCalledWith('Main.java', 'public class Main {}', settings));
    expect(await screen.findByText('Excellent')).toBeInTheDocument();
  });

  it('shows the error message of a failed analysis', async () => {
    analyzeCode.mockRejectedValueOnce(new Error('The analysis took longer than 30 seconds and was stopped.'));
    renderAnalyzer();
    await userEvent.click(analyzeButton());
    expect(await screen.findByText(/took longer than 30 seconds/)).toBeInTheDocument();
  });

  it('refuses a file that does not end in .java, also in capital letters', async () => {
    const { container } = renderAnalyzer();
    await userEvent.upload(fileInput(container), new File(['class A {}'], 'A.JAVA'), { applyAccept: false });
    expect(await screen.findByText('Only .java files can be uploaded.')).toBeInTheDocument();
    expect(workspaceHistory.at(-1).filename).toBe('Main.java');
  });

  it('loads a valid .java file into the editor', async () => {
    const { container } = renderAnalyzer();
    await userEvent.upload(fileInput(container), new File(['class Loaded {}'], 'Loaded.java'));
    await waitFor(() => expect(workspaceHistory.at(-1)).toEqual({ filename: 'Loaded.java', sourceCode: 'class Loaded {}' }));
  });

  it('refuses a file that is too long and keeps the current code', async () => {
    const { container } = renderAnalyzer();
    await userEvent.upload(fileInput(container), new File(['a'.repeat(200001)], 'Big.java'));
    expect(await screen.findByText(/The file was not loaded\. The code is longer than 200,000 characters\./)).toBeInTheDocument();
    expect(workspaceHistory.at(-1).sourceCode).toBe('public class Main {}');
  });

  it('refuses a file with a null character', async () => {
    const { container } = renderAnalyzer();
    await userEvent.upload(fileInput(container), new File(['int x;\u0000'], 'Bad.java'));
    expect(await screen.findByText(/The file was not loaded\. The code contains control characters/)).toBeInTheDocument();
  });

  it('Clear resets the file name and the code', async () => {
    renderAnalyzer({ filename: 'Other.java', sourceCode: 'class Other {}' });
    await userEvent.click(screen.getByRole('button', { name: /clear/i }));
    expect(workspaceHistory.at(-1)).toEqual({ filename: 'Main.java', sourceCode: '' });
  });
});
