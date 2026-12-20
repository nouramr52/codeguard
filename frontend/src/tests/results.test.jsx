import { render, screen, within } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import AnalysisSummary from '../components/AnalysisSummary';
import IssueDetails from '../components/IssueDetails';
import ReportView from '../components/ReportView';
import { formatDensity } from '../utils/issueUtils';
import { sampleResult } from './testData';

describe('TC-FE-08 defect density and quality factors in the summary', () => {
  it('formats the density, and says when it is not defined', () => {
    expect(formatDensity(15)).toBe('15 per KLOC');
    expect(formatDensity(142.9)).toBe('142.9 per KLOC');
    expect(formatDensity(0)).toBe('0 per KLOC');
    expect(formatDensity(null)).toBe('not defined');
  });

  it('shows the defect density and the weighted density', () => {
    render(<AnalysisSummary result={sampleResult} isAnalyzing={false} isOutdated={false} />);
    expect(screen.getByText('Defect density')).toBeInTheDocument();
    expect(screen.getByText(/15 per KLOC/)).toBeInTheDocument();
    expect(screen.getByText(/weighted 50/)).toBeInTheDocument();
  });

  it('lists the four quality factors with their counts', () => {
    render(<AnalysisSummary result={sampleResult} isAnalyzing={false} isOutdated={false} />);
    const block = screen.getByRole('heading', { name: 'By quality factor' }).parentElement;
    for (const [factor, count] of [['Correctness', '1'], ['Reliability', '0'], ['Maintainability', '1'], ['Testability', '1']]) {
      const row = within(block).getByText(factor).closest('li');
      expect(within(row).getByText(count)).toBeInTheDocument();
    }
  });

  it('does not break for a result without the new fields', () => {
    const { factorCounts, metrics, methodMetrics, methodCount, ...older } = sampleResult;
    render(<AnalysisSummary result={older} isAnalyzing={false} isOutdated={false} />);
    expect(screen.getByText('Quality score')).toBeInTheDocument();
  });
});

describe('TC-FE-09 quality factor and method measures in details and report', () => {
  it('shows the quality factor of a finding', () => {
    render(<IssueDetails issue={sampleResult.issues[0]} analyzedSource={'a\nb\nc\nd\ne\nf'} />);
    expect(screen.getByText('Quality factor')).toBeInTheDocument();
    expect(screen.getByText('Reliability')).toBeInTheDocument();
  });

  const snapshot = { filename: 'Sample.java', sourceCode: 'class Sample {}', settings: { maxNestingDepth: 3, maxMethodLines: 30, maxParameters: 5, minDuplicateStatements: 4 } };

  it('shows density, factor distribution and the most complex methods in the report', () => {
    render(<ReportView result={sampleResult} snapshot={snapshot} isOutdated={false} onClose={() => {}} />);
    expect(screen.getByText('Defect density')).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: /Quality factor distribution/ })).toBeInTheDocument();
    const complexity = screen.getByRole('heading', { name: /Most complex methods/ }).closest('section');
    expect(within(complexity).getByText('Sample.process')).toBeInTheDocument();
    expect(within(complexity).getByText('23')).toBeInTheDocument();
    expect(within(complexity).getByText('High')).toBeInTheDocument();
    expect(within(complexity).getByText(/14 methods/)).toBeInTheDocument();
  });

  it('says so when there are no method measures (partial analysis)', () => {
    render(<ReportView result={{ ...sampleResult, methodCount: 0, methodMetrics: [] }} snapshot={snapshot} isOutdated={false} onClose={() => {}} />);
    const complexity = screen.getByRole('heading', { name: /Most complex methods/ }).closest('section');
    expect(within(complexity).getByText(/not measured/)).toBeInTheDocument();
  });
});
