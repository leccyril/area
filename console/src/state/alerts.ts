import { useSyncExternalStore } from 'react';
import type { Alert } from '../api/types';

const alerts = new Map<string, Alert>();
const listeners = new Set<() => void>();
const collator = new Intl.Collator('en', { numeric: true });

let sorted: Alert[] = [];
let loaded = false;
let unannounced = 0;
let changedDuringSnapshot: Set<string> | null = null;

function publish() {
  sorted = [...alerts.values()].sort(
    (a, b) => a.openedAt.localeCompare(b.openedAt) || collator.compare(a.alertId, b.alertId),
  );
  listeners.forEach((listener) => listener());
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

export function applyAlerts(items: Alert[]) {
  for (const item of items) {
    if (loaded && !alerts.has(item.alertId)) unannounced += 1;
    alerts.set(item.alertId, item);
    changedDuringSnapshot?.add(item.alertId);
  }
  publish();
}

export function beginAlertSnapshot() {
  changedDuringSnapshot = new Set();
}

export function completeAlertSnapshot(items: Alert[]) {
  const changed = changedDuringSnapshot ?? new Set<string>();
  changedDuringSnapshot = null;
  // Alerts carry no version: one that changed while the snapshot was loading keeps that newer state.
  const kept = [...alerts.values()].filter((alert) => changed.has(alert.alertId));
  const known = new Set(alerts.keys());
  alerts.clear();
  for (const item of items) {
    if (loaded && !known.has(item.alertId)) unannounced += 1;
    alerts.set(item.alertId, item);
  }
  for (const alert of kept) alerts.set(alert.alertId, alert);
  loaded = true;
  publish();
}

export function clearAlerts() {
  alerts.clear();
  loaded = false;
  unannounced = 0;
  changedDuringSnapshot = null;
  publish();
}

export function takeUnannouncedCount(): number {
  const count = unannounced;
  unannounced = 0;
  return count;
}

export function getAlerts(): Alert[] {
  return sorted;
}

export function useAlerts(): Alert[] {
  return useSyncExternalStore(subscribe, getAlerts);
}
