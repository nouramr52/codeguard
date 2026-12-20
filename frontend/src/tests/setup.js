// Test setup: adds the jest-dom matchers (toBeDisabled, toBeInTheDocument, ...) and cleans up after every test.
import '@testing-library/jest-dom/vitest';
import { cleanup } from '@testing-library/react';
import { afterEach } from 'vitest';

afterEach(() => {
  cleanup();
  localStorage.clear();
});

// jsdom has no ResizeObserver, which the Recharts charts need; this stand-in does nothing
globalThis.ResizeObserver = class {
  observe() {}
  unobserve() {}
  disconnect() {}
};
