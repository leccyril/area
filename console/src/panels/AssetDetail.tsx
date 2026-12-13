import type { ReactNode } from 'react';
import { formatCoordinate, formatTime } from '../format';
import { sourceTypeLabel, sourceTypeOf } from '../sourceType';
import type { AssetDetailState } from '../state/useAssetDetail';

const TABLE_ROWS = 15;
const CLOSE_ICON = 'M6 6l12 12 M18 6 6 18';

interface Props {
  detail: AssetDetailState;
  onClose: () => void;
}

function formatNumber(value: number | null | undefined, unit: string): string {
  return value == null ? 'unknown' : `${value.toFixed(1)} ${unit}`;
}

function Coordinate({ lat, lon }: { lat: number; lon: number }) {
  const [latitude, longitude] = formatCoordinate(lat, lon).split(' ');
  return (
    <>
      <span className="nowrap">{latitude}</span> <span className="nowrap">{longitude}</span>
    </>
  );
}

function Fact({ label, wide, children }: { label: string; wide?: boolean; children: ReactNode }) {
  return (
    <div className={wide ? 'fact fact-wide' : 'fact'}>
      <dt>{label}</dt>
      <dd>{children}</dd>
    </div>
  );
}

export function AssetDetail({ detail, onClose }: Props) {
  const { assetId, latest, track } = detail;
  const recent = track.slice(-TABLE_ROWS).reverse();

  return (
    <section className="asset-detail" aria-labelledby="asset-detail-title">
      <header>
        <h2 id="asset-detail-title">
          <span className="visually-hidden">Asset </span>
          {assetId}
        </h2>
        {latest?.kind && <span className="asset-kind">{latest.kind}</span>}
        <button
          type="button"
          className="asset-close"
          onClick={onClose}
          title="Close"
          aria-label={`Close details of asset ${assetId}`}
        >
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <path d={CLOSE_ICON} />
          </svg>
        </button>
      </header>
      {latest ? (
        <dl className="asset-facts">
          <Fact label="Observed">
            {formatTime(latest.observedAt)} <span className="muted nowrap">{latest.observedAt.slice(0, 10)}</span>
          </Fact>
          <Fact label="Source">
            {latest.source ?? 'unknown'}{' '}
            <span className="muted nowrap">{sourceTypeLabel(sourceTypeOf(latest.source))}</span>
          </Fact>
          <Fact label="Position" wide>
            <Coordinate lat={latest.lat} lon={latest.lon} />
          </Fact>
          <Fact label="Speed">{formatNumber(latest.speedKn, 'kn')}</Fact>
          <Fact label="Heading">{formatNumber(latest.headingDeg, '°')}</Fact>
          <Fact label="Report" wide>
            {latest.reportId}
          </Fact>
        </dl>
      ) : (
        <p>{detail.loading ? 'Loading…' : 'No report is known for this asset.'}</p>
      )}
      {detail.error && <p className="error" role="alert">{detail.error}</p>}
      <table>
        <caption>
          Recent track: {track.length} {track.length === 1 ? 'point' : 'points'} in the last 15 minutes
          {detail.truncated ? ' (truncated by the server)' : ''}, newest first
          {track.length > TABLE_ROWS ? `, showing ${TABLE_ROWS}` : ''}
        </caption>
        <thead>
          <tr>
            <th scope="col">Observed</th>
            <th scope="col">Position</th>
            <th scope="col">Source and type</th>
          </tr>
        </thead>
        <tbody>
          {recent.map((point) => (
            <tr key={point.reportId}>
              <td className="nowrap">{formatTime(point.observedAt)}</td>
              <td>
                <Coordinate lat={point.lat} lon={point.lon} />
              </td>
              <td>
                {point.source ?? ''} <span className="muted nowrap">{sourceTypeLabel(point.sourceType)}</span>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </section>
  );
}
