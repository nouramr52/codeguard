import { describe, expect, it } from 'vitest';
import { categoryLabel, formatLocation, getCodeSnippet, scoreColor } from '../utils/issueUtils';

describe('TC-FE-01 issue display helpers', () => {
  it('names the four categories and falls back to the key for an unknown one', () => {
    expect(categoryLabel('syntax')).toBe('Syntax and Compilation');
    expect(categoryLabel('maintainability')).toBe('Code Quality');
    expect(categoryLabel('other')).toBe('other');
  });

  it('formats a location with line, column and end line', () => {
    expect(formatLocation({ line: 4 })).toBe('Line 4');
    expect(formatLocation({ line: 4, column: 9 })).toBe('Line 4, column 9');
    expect(formatLocation({ line: 4, column: 9, endLine: 12 })).toBe('Line 4, column 9 (to line 12)');
    expect(formatLocation({ line: 4, endLine: 4 })).toBe('Line 4');
  });

  it('colours the score at the exact boundaries of the four quality levels', () => {
    expect(scoreColor(90)).toBe('#16A34A');
    expect(scoreColor(89)).toBe('#2563EB');
    expect(scoreColor(75)).toBe('#2563EB');
    expect(scoreColor(74)).toBe('#D97706');
    expect(scoreColor(50)).toBe('#D97706');
    expect(scoreColor(49)).toBe('#DC2626');
  });
});

describe('TC-FE-02 code snippets', () => {
  const code = ['a', 'b', 'c', 'd', 'e', 'f', 'g', 'h', 'i'].join('\n');

  it('returns nothing without source code or without a line', () => {
    expect(getCodeSnippet('', { line: 1 })).toEqual([]);
    expect(getCodeSnippet(code, null)).toEqual([]);
    expect(getCodeSnippet(code, { line: 0 })).toEqual([]);
  });

  it('returns one numbered line for a single-line issue', () => {
    expect(getCodeSnippet(code, { line: 3 })).toEqual([{ number: 3, text: 'c' }]);
  });

  it('shows at most 6 lines, even for a long issue', () => {
    const snippet = getCodeSnippet(code, { line: 1, endLine: 9 });
    expect(snippet).toHaveLength(6);
    expect(snippet[5]).toEqual({ number: 6, text: 'f' });
  });

  it('stops at the end of the file and understands Windows line breaks', () => {
    const snippet = getCodeSnippet('x\r\ny\r\nz', { line: 2, endLine: 5 });
    expect(snippet).toEqual([{ number: 2, text: 'y' }, { number: 3, text: 'z' }]);
  });
});
