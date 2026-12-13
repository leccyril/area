import { useSyncExternalStore } from 'react';
import { ApiError, fetchAllAlerts, fetchAllAssets, fetchZones } from '../api/client';
import { readStream, type SseEvent } from '../api/stream';
import type { Alert, AssetPosition } from '../api/types';
import { applyAlerts, beginAlertSnapshot, completeAlertSnapshot } from './alerts';
import { streamStats } from './diagnostics';
import { applyPositions } from './positions';
import { expireSession } from './session';
import { setZones } from './zones';

export type ConnectionStatus = 'connecting' | 'live' | 'reconnecting' | 'offline';

export interface ConnectionState {
  status: ConnectionStatus;
  interruptedSince: number | null;
  liveSince: number | null;
  instance: string | null;
}

const SILENCE_LIMIT_MS = 25_000;
const SNAPSHOT_TIMEOUT_MS = 20_000;
const MAX_BACKOFF_MS = 10_000;
const OFFLINE_AFTER_FAILURES = 3;
const INITIAL_STATE: ConnectionState = { status: 'connecting', interruptedSince: null, liveSince: null, instance: null };

const listeners = new Set<() => void>();
let state = INITIAL_STATE;

function setState(patch: Partial<ConnectionState>) {
  state = { ...state, ...patch };
  listeners.forEach((listener) => listener());
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

export function useConnection(): ConnectionState {
  return useSyncExternalStore(subscribe, () => state);
}

export function backoffDelay(failures: number, jitter = Math.random()): number {
  const base = Math.min(MAX_BACKOFF_MS, 1000 * 2 ** (failures - 1));
  return base + Math.round(jitter * 500);
}

function sleep(ms: number, stop: AbortSignal): Promise<void> {
  return new Promise((resolve) => {
    const done = () => {
      window.clearTimeout(timer);
      window.removeEventListener('online', done);
      stop.removeEventListener('abort', done);
      resolve();
    };
    const timer = window.setTimeout(done, ms);
    window.addEventListener('online', done);
    stop.addEventListener('abort', done);
  });
}

async function loadSnapshot(signal: AbortSignal) {
  const limited = AbortSignal.any([signal, AbortSignal.timeout(SNAPSHOT_TIMEOUT_MS)]);
  beginAlertSnapshot();
  const [assets, alerts, zones] = await Promise.all([
    fetchAllAssets(limited),
    fetchAllAlerts(limited),
    fetchZones(limited),
  ]);
  applyPositions(assets.items);
  completeAlertSnapshot(alerts);
  setZones(zones.items);
}

function handleEvent(event: SseEvent, resync: () => void) {
  switch (event.event) {
    case 'hello':
      setState({ instance: (JSON.parse(event.data) as { instance: string }).instance });
      break;
    case 'positions': {
      const items = JSON.parse(event.data) as AssetPosition[];
      streamStats.positionUpdates += items.length;
      applyPositions(items);
      break;
    }
    case 'alerts':
      applyAlerts(JSON.parse(event.data) as Alert[]);
      break;
    case 'resync':
      resync();
      break;
  }
}

async function connectOnce(stop: AbortSignal, onLive: () => void) {
  const connection = new AbortController();
  const abort = () => connection.abort();
  stop.addEventListener('abort', abort);
  let watchdog = 0;
  const armWatchdog = () => {
    window.clearTimeout(watchdog);
    watchdog = window.setTimeout(abort, SILENCE_LIMIT_MS);
  };
  let snapshot = Promise.resolve();
  const resync = () => {
    snapshot = snapshot
      .then(() => loadSnapshot(connection.signal))
      .then(() => {
        if (!connection.signal.aborted) onLive();
      }, abort);
  };
  armWatchdog();
  try {
    await readStream(connection.signal, {
      onOpen: resync,
      onActivity: armWatchdog,
      onEvent: (event) => handleEvent(event, resync),
    });
  } finally {
    window.clearTimeout(watchdog);
    stop.removeEventListener('abort', abort);
    abort();
  }
}

async function run(stop: AbortSignal) {
  let failures = 0;
  while (!stop.aborted) {
    try {
      await connectOnce(stop, () => {
        failures = 0;
        setState({ status: 'live', interruptedSince: null, liveSince: Date.now() });
      });
    } catch (error) {
      if (error instanceof ApiError && error.status === 401) {
        expireSession();
        return;
      }
    }
    if (stop.aborted) return;
    failures += 1;
    setState({
      status: failures >= OFFLINE_AFTER_FAILURES || !navigator.onLine ? 'offline' : 'reconnecting',
      interruptedSince: state.interruptedSince ?? Date.now(),
    });
    await sleep(backoffDelay(failures), stop);
  }
}

export function startLive(): () => void {
  const stop = new AbortController();
  setState(INITIAL_STATE);
  void run(stop.signal);
  return () => stop.abort();
}
