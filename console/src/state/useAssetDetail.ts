import { useEffect, useState } from 'react';
import { fetchAsset, fetchTrack } from '../api/client';
import type { AssetPosition, TrackPoint } from '../api/types';
import { sourceTypeOf } from '../sourceType';
import { getPosition } from './positions';

const TRACK_WINDOW_MS = 15 * 60 * 1000;
const FOLLOW_INTERVAL_MS = 1000;

export interface AssetDetailState {
  assetId: string | null;
  latest: AssetPosition | null;
  track: TrackPoint[];
  truncated: boolean;
  loading: boolean;
  error: string | null;
}

const EMPTY: AssetDetailState = {
  assetId: null,
  latest: null,
  track: [],
  truncated: false,
  loading: false,
  error: null,
};

function follow(state: AssetDetailState, latest: AssetPosition | undefined): AssetDetailState {
  if (!latest || latest === state.latest) return state;
  const last = state.track[state.track.length - 1];
  if (state.loading || (last && latest.observedAt <= last.observedAt)) return { ...state, latest };
  const { reportId, observedAt, lat, lon, source } = latest;
  return { ...state, latest, track: [...state.track, { reportId, observedAt, lat, lon, source, sourceType: sourceTypeOf(source) }] };
}

async function loadTrack(assetId: string, signal: AbortSignal) {
  const latest = getPosition(assetId) ?? (await fetchAsset(assetId, signal));
  const from = new Date(Date.parse(latest.observedAt) - TRACK_WINDOW_MS).toISOString();
  const track = await fetchTrack(assetId, from, signal);
  return { latest, track };
}

export function useAssetDetail(assetId: string | null, reloadKey: number | null): AssetDetailState {
  const [state, setState] = useState(EMPTY);

  useEffect(() => {
    if (!assetId) {
      setState(EMPTY);
      return;
    }
    const abort = new AbortController();
    setState((previous) =>
      previous.assetId === assetId
        ? { ...previous, loading: true, error: null }
        : { ...EMPTY, assetId, latest: getPosition(assetId) ?? null, loading: true },
    );
    loadTrack(assetId, abort.signal)
      .then(({ latest, track }) => {
        const loaded = { ...EMPTY, assetId, latest, track: track.items, truncated: track.truncated };
        setState(follow(loaded, getPosition(assetId)));
      })
      .catch(() => {
        if (abort.signal.aborted) return;
        setState((previous) => ({ ...previous, loading: false, error: 'The track could not be loaded.' }));
      });
    const timer = window.setInterval(
      () => setState((previous) => follow(previous, getPosition(assetId))),
      FOLLOW_INTERVAL_MS,
    );
    return () => {
      abort.abort();
      window.clearInterval(timer);
    };
  }, [assetId, reloadKey]);

  return state;
}
