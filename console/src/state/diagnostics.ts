export const longTasks = { supported: false, count: 0, maxMs: 0 };
export const streamStats = { positionUpdates: 0 };

export function startLongTaskObserver() {
  if (typeof PerformanceObserver === 'undefined') return;
  if (!PerformanceObserver.supportedEntryTypes.includes('longtask')) return;
  longTasks.supported = true;
  const observer = new PerformanceObserver((list) => {
    for (const entry of list.getEntries()) {
      longTasks.count += 1;
      longTasks.maxMs = Math.max(longTasks.maxMs, entry.duration);
    }
  });
  observer.observe({ entryTypes: ['longtask'] });
}

export function resetLongTasks() {
  longTasks.count = 0;
  longTasks.maxMs = 0;
}
