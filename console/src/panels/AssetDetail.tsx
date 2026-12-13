import { formatCoordinate, formatTime } from '../format';
import { sourceTypeLabel, sourceTypeOf } from '../sourceType';
import type { AssetDetailState } from '../state/useAssetDetail';

const TABLE_ROWS = 15;

interface Props {
  detail: AssetDetailState;
  onClose: () => void;
}

function formatNumber(value: number | null | undefined, unit: string): string {
  return value == null ? 'unknown' : `${value.toFixed(1)} ${unit}`;
}

export function AssetDetail({ detail, onClose }: Props) {
  const { assetId, latest, track } = detail;
  const recent = track.slice(-TABLE_ROWS).reverse();

  return (
    <section className="asset-detail" aria-labelledby="asset-detail-title">
      <header>
        <h2 id="asset-detail-title">Asset {assetId}</h2>
        <button type="button" onClick={onClose} aria-label={`Close details of asset ${assetId}`}>
          Close
        </button>
      </header>
      {latest ? (
        <dl>
          <dt>Kind</dt>
          <dd>{latest.kind ?? 'unknown'}</dd>
          <dt>Observed</dt>
          <dd>{formatTime(latest.observedAt)} ({latest.observedAt.slice(0, 10)})</dd>
          <dt>Position</dt>
          <dd>{formatCoordinate(latest.lat, latest.lon)}</dd>
          <dt>Speed</dt>
          <dd>{formatNumber(latest.speedKn, 'kn')}</dd>
          <dt>Heading</dt>
          <dd>{formatNumber(latest.headingDeg, '°')}</dd>
          <dt>Source</dt>
          <dd>{latest.source ?? 'unknown'}</dd>
          <dt>Source type</dt>
          <dd>{sourceTypeLabel(sourceTypeOf(latest.source))}</dd>
          <dt>Report</dt>
          <dd>{latest.reportId}</dd>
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
            <th scope="col">Source</th>
            <th scope="col">Source type</th>
          </tr>
        </thead>
        <tbody>
          {recent.map((point) => (
            <tr key={point.reportId}>
              <td>{formatTime(point.observedAt)}</td>
              <td>{formatCoordinate(point.lat, point.lon)}</td>
              <td>{point.source ?? ''}</td>
              <td>{sourceTypeLabel(point.sourceType)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </section>
  );
}
