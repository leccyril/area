import { Fragment, useEffect, useState } from 'react';
import { fetchZoneAssets } from '../api/client';
import type { Zone } from '../api/types';
import { formatLocalTime } from '../format';
import { useZones } from '../state/zones';

const REFRESH_INTERVAL_MS = 15_000;

interface ZoneAssets {
  assetIds: string[];
  truncated: boolean;
}

interface Props {
  onSelectAsset: (assetId: string) => void;
}

async function loadZoneAssets(zones: Zone[], signal: AbortSignal): Promise<Map<string, ZoneAssets>> {
  const lists = await Promise.all(zones.map((zone) => fetchZoneAssets(zone.zoneId, signal)));
  const byZone = new Map<string, ZoneAssets>();
  zones.forEach((zone, index) => {
    const list = lists[index];
    if (list) {
      byZone.set(zone.zoneId, { assetIds: list.items.map((item) => item.assetId), truncated: list.truncated });
    }
  });
  return byZone;
}

export function ZoneTable({ onSelectAsset }: Props) {
  const zones = useZones();
  const [assetsByZone, setAssetsByZone] = useState<ReadonlyMap<string, ZoneAssets>>(new Map());
  const [expanded, setExpanded] = useState<ReadonlySet<string>>(new Set());
  const [asOf, setAsOf] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [refreshCount, setRefreshCount] = useState(0);

  useEffect(() => {
    if (zones.length === 0) return;
    const abort = new AbortController();
    const load = () =>
      loadZoneAssets(zones, abort.signal)
        .then((byZone) => {
          setAssetsByZone(byZone);
          setAsOf(Date.now());
          setError(null);
        })
        .catch(() => {
          if (!abort.signal.aborted) setError('Zone contents could not be refreshed.');
        });
    void load();
    const timer = window.setInterval(load, REFRESH_INTERVAL_MS);
    return () => {
      abort.abort();
      window.clearInterval(timer);
    };
  }, [zones, refreshCount]);

  function toggle(zoneId: string) {
    const next = new Set(expanded);
    if (!next.delete(zoneId)) next.add(zoneId);
    setExpanded(next);
  }

  return (
    <section className="panel" aria-labelledby="zones-title">
      <header className="panel-header">
        <h2 id="zones-title">Zones</h2>
        <p className="muted" role="status">
          {asOf ? `As of ${formatLocalTime(asOf)}` : 'Loading…'}
        </p>
        <button type="button" onClick={() => setRefreshCount(refreshCount + 1)}>
          Refresh
        </button>
      </header>
      <div className="panel-body">
        {error && <p className="error" role="alert">{error}</p>}
        <table>
          <caption className="visually-hidden">Assets currently inside each zone</caption>
          <thead>
            <tr>
              <th scope="col">Zone</th>
              <th scope="col">Class</th>
              <th scope="col">Assets inside</th>
              <th scope="col">Asset list</th>
            </tr>
          </thead>
          <tbody>
            {zones.map((zone) => {
              const inside = assetsByZone.get(zone.zoneId);
              const isOpen = expanded.has(zone.zoneId);
              return (
                <Fragment key={zone.zoneId}>
                  <tr>
                    <th scope="row">
                      {zone.name} <span className="muted nowrap">{zone.zoneId}</span>
                    </th>
                    <td>
                      <span className={`zone-class zone-class-${zone.zoneClass.toLowerCase()}`}>
                        {zone.zoneClass}
                      </span>
                    </td>
                    <td>{inside ? `${inside.assetIds.length}${inside.truncated ? '+' : ''}` : ''}</td>
                    <td>
                      <button
                        type="button"
                        aria-expanded={isOpen}
                        aria-controls={`zone-assets-${zone.zoneId}`}
                        aria-label={`${isOpen ? 'Hide' : 'Show'} assets inside ${zone.name}`}
                        onClick={() => toggle(zone.zoneId)}
                      >
                        {isOpen ? 'Hide' : 'Show'}
                      </button>
                    </td>
                  </tr>
                  {isOpen && (
                    <tr id={`zone-assets-${zone.zoneId}`} className="zone-assets">
                      <td colSpan={4}>
                        {inside && inside.assetIds.length > 0 ? (
                          <ul aria-label={`Assets inside ${zone.name}`}>
                            {inside.assetIds.map((assetId) => (
                              <li key={assetId}>
                                <button type="button" className="link" onClick={() => onSelectAsset(assetId)}>
                                  {assetId}
                                </button>
                              </li>
                            ))}
                          </ul>
                        ) : (
                          <p className="muted">No asset inside this zone.</p>
                        )}
                      </td>
                    </tr>
                  )}
                </Fragment>
              );
            })}
          </tbody>
        </table>
      </div>
    </section>
  );
}
