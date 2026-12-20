import { describe, expect, it } from 'vitest';
import { DEFAULT_SETTINGS, loadSettings, saveSettings } from '../utils/settings';

const KEY = 'codeguard-settings';

describe('TC-FE-03 saved analysis settings', () => {
  it('uses the defaults when nothing is saved', () => {
    expect(loadSettings()).toEqual(DEFAULT_SETTINGS);
  });

  it('loads valid saved values', () => {
    saveSettings({ maxNestingDepth: 5, maxMethodLines: 50, maxParameters: 7, minDuplicateStatements: 3 });
    expect(loadSettings()).toEqual({ maxNestingDepth: 5, maxMethodLines: 50, maxParameters: 7, minDuplicateStatements: 3 });
  });

  it('falls back to the defaults for damaged data', () => {
    localStorage.setItem(KEY, '{not json');
    expect(loadSettings()).toEqual(DEFAULT_SETTINGS);
    localStorage.setItem(KEY, 'null');
    expect(loadSettings()).toEqual(DEFAULT_SETTINGS);
  });

  it('replaces each invalid value separately and keeps the valid ones', () => {
    localStorage.setItem(KEY, JSON.stringify({ maxNestingDepth: 99, maxMethodLines: 'long', maxParameters: 6.5, minDuplicateStatements: 2 }));
    expect(loadSettings()).toEqual({ ...DEFAULT_SETTINGS, minDuplicateStatements: 2 });
  });

  it('accepts the smallest and largest allowed values', () => {
    localStorage.setItem(KEY, JSON.stringify({ maxNestingDepth: 1, maxMethodLines: 500, maxParameters: 20, minDuplicateStatements: 20 }));
    expect(loadSettings()).toEqual({ maxNestingDepth: 1, maxMethodLines: 500, maxParameters: 20, minDuplicateStatements: 20 });
  });
});
