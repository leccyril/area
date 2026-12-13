import { useSyncExternalStore } from 'react';
import type { Zone } from '../api/types';

const listeners = new Set<() => void>();
let zones: Zone[] = [];

function subscribe(listener: () => void) {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

export function setZones(next: Zone[]) {
  zones = next;
  listeners.forEach((listener) => listener());
}

export function useZones(): Zone[] {
  return useSyncExternalStore(subscribe, () => zones);
}
