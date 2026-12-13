const STORAGE_KEY = 'area.sidePanel';
const COLLAPSED = 'collapsed';
const OPEN = 'open';

export const NARROW_QUERY = '(max-width: 760px)';

// A narrow screen always starts on the map: there the open panel covers it.
export function resolveCollapsed(stored: string | null, narrow: boolean): boolean {
  return narrow || stored === COLLAPSED;
}

export function isNarrowScreen(): boolean {
  return window.matchMedia(NARROW_QUERY).matches;
}

export function readCollapsed(): boolean {
  try {
    return resolveCollapsed(localStorage.getItem(STORAGE_KEY), isNarrowScreen());
  } catch {
    return isNarrowScreen();
  }
}

export function storeCollapsed(collapsed: boolean) {
  try {
    localStorage.setItem(STORAGE_KEY, collapsed ? COLLAPSED : OPEN);
  } catch {
    // Storage can be blocked by the browser; the choice then lasts for this page only.
  }
}
