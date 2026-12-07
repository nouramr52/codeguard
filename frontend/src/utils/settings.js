// Analysis settings (maintainability thresholds), stored in the browser with localStorage.

const STORAGE_KEY = 'codeguard-settings';

export const DEFAULT_SETTINGS = {
  maxNestingDepth: 3,
  maxMethodLines: 30,
  maxParameters: 5,
  minDuplicateStatements: 4,
};

// The same ranges are validated again by the backend
export const SETTING_FIELDS = [
  { name: 'maxNestingDepth', label: 'Maximum nesting depth', min: 1, max: 10, help: 'Nested if, loop, switch or try levels allowed in one method (QLT-04).' },
  { name: 'maxMethodLines', label: 'Maximum method length', min: 5, max: 500, help: 'Lines of code per method; blank and comment-only lines are not counted (QLT-05).' },
  { name: 'maxParameters', label: 'Maximum method parameters', min: 1, max: 20, help: 'Parameters allowed per method or constructor (QLT-06).' },
  { name: 'minDuplicateStatements', label: 'Minimum duplicate block length', min: 2, max: 20, help: 'Consecutive identical statements needed to report duplicate code (QLT-01).' },
];

export function loadSettings() {
  try {
    const saved = JSON.parse(localStorage.getItem(STORAGE_KEY));
    if (saved && typeof saved === 'object') {
      const settings = { ...DEFAULT_SETTINGS };
      for (const field of SETTING_FIELDS) {
        const value = saved[field.name];
        if (Number.isInteger(value) && value >= field.min && value <= field.max) {
          settings[field.name] = value;
        }
      }
      return settings;
    }
  } catch {
    // Invalid saved data: fall back to the defaults
  }
  return { ...DEFAULT_SETTINGS };
}

export function saveSettings(settings) {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(settings));
}
