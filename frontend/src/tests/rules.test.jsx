import { render, screen } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import Rules from '../pages/Rules';

const data = {
  categories: [{ key: 'logic', name: 'Logic and Programming Defects' }],
  qualityFactors: [
    { key: 'Correctness', definition: 'The extent to which a program fulfills its specification.' },
    { key: 'Reliability', definition: 'The ability of the program not to fail.' },
  ],
  rules: [{
    id: 'LOG-07', categoryKey: 'logic', name: 'Possible division by zero', description: 'Divides by zero.', detection: 'AST',
    detectionDetails: 'Checks divisors.', severity: 'Critical', qualityFactor: 'Reliability', example: 'a / 0', correction: 'check', limitations: 'Local values only.',
  }],
  defaultSettings: {},
};

vi.mock('../services/analysisApi', () => ({ fetchRules: vi.fn(() => Promise.resolve(data)) }));

describe('TC-FE-10 quality factors on the Rules page', () => {
  it('shows the factor of each rule and the definitions of the factors', async () => {
    render(<Rules />);
    expect(await screen.findByText('Possible division by zero')).toBeInTheDocument();
    expect(screen.getByText(/Quality factor:/)).toBeInTheDocument();
    expect(screen.getByText('Reliability')).toBeInTheDocument();            // the factor of the rule
    expect(screen.getByText(/^Reliability:/)).toBeInTheDocument();          // its entry in the explanation
    expect(screen.getByText('The extent to which a program fulfills its specification.')).toBeInTheDocument();
  });
});
