import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { StreamHandlers } from '../api/stream';

const SILENCE_LIMIT_MS = 25_000;
const LONGEST_FIRST_BACKOFF_MS = 1_500;

interface OpenStream {
  signal: AbortSignal;
  handlers: StreamHandlers;
}

const streams: OpenStream[] = [];

vi.mock('../api/stream', () => ({
  readStream: vi.fn(
    (signal: AbortSignal, handlers: StreamHandlers) =>
      new Promise<void>((_resolve, reject) => {
        streams.push({ signal, handlers });
        signal.addEventListener('abort', () => reject(new Error('aborted')));
        handlers.onOpen();
      }),
  ),
}));

vi.mock('../api/client', () => ({
  ApiError: class ApiError extends Error {},
  fetchAllAssets: vi.fn(async () => ({ items: [] })),
  fetchAllAlerts: vi.fn(async () => []),
  fetchZones: vi.fn(async () => ({ items: [] })),
}));

vi.mock('./session', () => ({ expireSession: vi.fn() }));

import { fetchAllAlerts } from '../api/client';
import { startLive } from './connection';

describe('live connection', () => {
  let stopLive: () => void;

  beforeEach(() => {
    vi.useFakeTimers();
    vi.stubGlobal('window', Object.assign(new EventTarget(), { setTimeout, clearTimeout }));
    vi.stubGlobal('navigator', { onLine: true });
    streams.length = 0;
    vi.mocked(fetchAllAlerts).mockClear();
    stopLive = startLive();
  });

  afterEach(() => {
    stopLive();
    vi.useRealTimers();
    vi.unstubAllGlobals();
  });

  it('should_reload_the_snapshot_when_the_server_sends_resync', async () => {
    await vi.advanceTimersByTimeAsync(0);
    expect(fetchAllAlerts).toHaveBeenCalledTimes(1);

    streams[0]!.handlers.onEvent({ event: 'resync', data: '{}' });
    await vi.advanceTimersByTimeAsync(0);

    expect(fetchAllAlerts).toHaveBeenCalledTimes(2);
    expect(streams).toHaveLength(1);
  });

  it('should_open_a_new_stream_when_the_current_one_is_silent_for_too_long', async () => {
    await vi.advanceTimersByTimeAsync(SILENCE_LIMIT_MS - 1);
    expect(streams[0]!.signal.aborted).toBe(false);

    await vi.advanceTimersByTimeAsync(1);
    expect(streams[0]!.signal.aborted).toBe(true);
    await vi.advanceTimersByTimeAsync(LONGEST_FIRST_BACKOFF_MS);

    expect(streams).toHaveLength(2);
    expect(fetchAllAlerts).toHaveBeenCalledTimes(2);
  });

  it('should_keep_the_stream_when_a_heartbeat_arrives_before_the_limit', async () => {
    await vi.advanceTimersByTimeAsync(SILENCE_LIMIT_MS - 1);
    streams[0]!.handlers.onActivity();

    await vi.advanceTimersByTimeAsync(SILENCE_LIMIT_MS - 1);

    expect(streams[0]!.signal.aborted).toBe(false);
    expect(streams).toHaveLength(1);
  });
});
