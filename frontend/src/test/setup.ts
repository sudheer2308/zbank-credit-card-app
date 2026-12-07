import '@testing-library/jest-dom/vitest';
import { afterEach } from 'vitest';
import { cleanup } from '@testing-library/react';

function memoryStorage(): Storage {
  const values = new Map<string, string>();
  return {
    get length() { return values.size; },
    clear: () => values.clear(),
    getItem: (key) => values.get(String(key)) ?? null,
    key: (index) => Array.from(values.keys())[index] ?? null,
    removeItem: (key) => { values.delete(String(key)); },
    setItem: (key, value) => { values.set(String(key), String(value)); },
  };
}

// Node 26 exposes an experimental global localStorage that can shadow jsdom's
// browser storage. Provide deterministic per-test storage when jsdom omits it.
if (!window.localStorage) Object.defineProperty(window, 'localStorage', { value: memoryStorage() });
if (!window.sessionStorage) Object.defineProperty(window, 'sessionStorage', { value: memoryStorage() });

afterEach(() => {
  cleanup();
  window.sessionStorage.clear();
  window.localStorage.clear();
});
