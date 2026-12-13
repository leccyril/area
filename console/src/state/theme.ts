import { useSyncExternalStore } from 'react';

export type Theme = 'dark' | 'light';

const STORAGE_KEY = 'perimeter.theme';
const LIGHT_QUERY = '(prefers-color-scheme: light)';

const listeners = new Set<() => void>();
let theme: Theme = 'dark';

export function resolveTheme(stored: string | null, prefersLight: boolean): Theme {
  if (stored === 'dark' || stored === 'light') return stored;
  return prefersLight ? 'light' : 'dark';
}

export function otherTheme(current: Theme): Theme {
  return current === 'dark' ? 'light' : 'dark';
}

function readStored(): string | null {
  try {
    return localStorage.getItem(STORAGE_KEY);
  } catch {
    return null;
  }
}

function writeStored(next: Theme) {
  try {
    localStorage.setItem(STORAGE_KEY, next);
  } catch {
    // Storage can be blocked by the browser; the choice then lasts for this page only.
  }
}

function apply(next: Theme) {
  theme = next;
  document.documentElement.dataset.theme = next;
  listeners.forEach((listener) => listener());
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

export function initTheme() {
  apply(resolveTheme(readStored(), window.matchMedia(LIGHT_QUERY).matches));
}

export function toggleTheme() {
  const next = otherTheme(theme);
  writeStored(next);
  apply(next);
}

export function useTheme(): Theme {
  return useSyncExternalStore(subscribe, () => theme);
}
