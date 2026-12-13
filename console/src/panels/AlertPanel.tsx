import { useEffect, useRef, useState } from 'react';
import type { Alert, AlertAction, User } from '../api/types';
import { formatTime } from '../format';
import { useAlerts } from '../state/alerts';
import { useAlertCommands } from '../state/useAlertCommands';
import { useZones } from '../state/zones';
import { ResolveDialog } from './ResolveDialog';

type Filter = 'active' | 'open' | 'claimed' | 'mine' | 'resolved' | 'all';

const PAGE_SIZE = 100;
const COLUMN_COUNT = 6;
const FILTER_LABELS: Record<Filter, string> = {
  active: 'Open and claimed',
  open: 'Open',
  claimed: 'Claimed',
  mine: 'Claimed by me',
  resolved: 'Resolved',
  all: 'All',
};

interface Props {
  user: User;
  onSelectAsset: (assetId: string) => void;
}

function matches(alert: Alert, filter: Filter, username: string): boolean {
  switch (filter) {
    case 'active':
      return alert.status !== 'RESOLVED';
    case 'open':
      return alert.status === 'OPEN';
    case 'claimed':
      return alert.status === 'CLAIMED';
    case 'mine':
      return alert.status === 'CLAIMED' && alert.claimedBy === username;
    case 'resolved':
      return alert.status === 'RESOLVED';
    case 'all':
      return true;
  }
}

function countByStatus(alerts: Alert[]) {
  const counts = { OPEN: 0, CLAIMED: 0, RESOLVED: 0 };
  for (const alert of alerts) counts[alert.status] += 1;
  return counts;
}

interface RowProps {
  alert: Alert;
  zoneName: string;
  canManage: boolean;
  busy: boolean;
  message: string | undefined;
  onSelectAsset: (assetId: string) => void;
  onAction: (alert: Alert, action: AlertAction) => void;
  onDismiss: (alertId: string) => void;
}

function AlertRow(props: RowProps) {
  const { alert, zoneName, canManage, busy, message, onSelectAsset, onAction, onDismiss } = props;
  const subject = `alert ${alert.alertId}, asset ${alert.assetId} in ${zoneName}`;
  const action = (name: AlertAction, label: string) => (
    <button
      type="button"
      aria-label={`${label} ${subject}`}
      aria-disabled={busy}
      onClick={() => onAction(alert, name)}
    >
      {label}
    </button>
  );

  return (
    <>
      <tr role="row" data-alert-id={alert.alertId} aria-busy={busy}>
        <td role="cell">
          <span className={`status status-${alert.status.toLowerCase()}`}>{alert.status}</span>
        </td>
        <td role="cell">
          {zoneName} <span className="muted nowrap">{alert.zoneId}</span>
        </td>
        <td role="cell">
          <button type="button" className="link" onClick={() => onSelectAsset(alert.assetId)}>
            {alert.assetId}
          </button>
        </td>
        <td role="cell" data-label="Owner">{alert.resolvedBy ?? alert.claimedBy ?? <span className="muted">none</span>}</td>
        <td role="cell" data-label="Opened">{formatTime(alert.openedAt)}</td>
        <td role="cell" className="alert-actions">
          {alert.status === 'OPEN' && action('claim', 'Claim')}
          {canManage && action('release', 'Release')}
          {canManage && action('resolve', 'Resolve')}
        </td>
      </tr>
      {(message || alert.resolutionNote) && (
        <tr role="row" className="alert-extra">
          <td role="cell" colSpan={COLUMN_COUNT}>
            {alert.resolutionNote && <p className="muted">Note: {alert.resolutionNote}</p>}
            {message && (
              <p className="error" role="alert">
                {message}{' '}
                <button type="button" onClick={() => onDismiss(alert.alertId)}>
                  Dismiss<span className="visually-hidden"> message about alert {alert.alertId}</span>
                </button>
              </p>
            )}
          </td>
        </tr>
      )}
    </>
  );
}

export function AlertPanel({ user, onSelectAsset }: Props) {
  const alerts = useAlerts();
  const zones = useZones();
  const [filter, setFilter] = useState<Filter>('active');
  const [visibleCount, setVisibleCount] = useState(PAGE_SIZE);
  const [resolving, setResolving] = useState<Alert | null>(null);
  const [settledAlertId, setSettledAlertId] = useState<string | null>(null);
  const commands = useAlertCommands(setSettledAlertId);
  const panelRef = useRef<HTMLElement>(null);
  const headingRef = useRef<HTMLHeadingElement>(null);

  // A finished command can remove the button that had focus; put focus back on the same row.
  useEffect(() => {
    if (!settledAlertId) return;
    setSettledAlertId(null);
    if (document.activeElement && document.activeElement !== document.body) return;
    const row = panelRef.current?.querySelector(`tr[data-alert-id="${CSS.escape(settledAlertId)}"]`);
    const target = row?.querySelector<HTMLElement>('.alert-actions button') ?? row?.querySelector('button');
    (target ?? headingRef.current)?.focus();
  }, [settledAlertId]);

  const counts = countByStatus(alerts);
  const zoneNames = new Map(zones.map((zone) => [zone.zoneId, zone.name]));
  // A row with an explanation stays listed, even when the alert no longer matches the filter.
  const filtered = alerts.filter(
    (alert) => matches(alert, filter, user.username) || commands.messageFor(alert) !== undefined,
  );
  const visible = filtered.slice(0, visibleCount);

  function handleAction(alert: Alert, action: AlertAction) {
    if (commands.pending.has(alert.alertId)) return;
    if (action === 'resolve') setResolving(alert);
    else void commands.run(alert.alertId, action);
  }

  return (
    <section ref={panelRef} className="panel" aria-labelledby="alerts-title">
      <header className="panel-header">
        <h2 id="alerts-title" ref={headingRef} tabIndex={-1}>
          Alerts
        </h2>
        <p className="muted">
          {counts.OPEN} open, {counts.CLAIMED} claimed, {counts.RESOLVED} resolved
        </p>
        <label>
          Show{' '}
          <select
            value={filter}
            onChange={(event) => {
              setFilter(event.target.value as Filter);
              setVisibleCount(PAGE_SIZE);
            }}
          >
            {Object.entries(FILTER_LABELS).map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </select>
        </label>
      </header>
      <div className="panel-body">
        {/* The narrow layout lays the rows out as a grid, which drops the native table semantics; the roles keep them. */}
        <table role="table" className="alert-table">
          <caption className="visually-hidden">
            {FILTER_LABELS[filter]} alerts, oldest first: {filtered.length}
          </caption>
          <thead role="rowgroup">
            <tr role="row">
              <th role="columnheader" scope="col">Status</th>
              <th role="columnheader" scope="col">Zone</th>
              <th role="columnheader" scope="col">Asset</th>
              <th role="columnheader" scope="col">Owner</th>
              <th role="columnheader" scope="col">Opened</th>
              <th role="columnheader" scope="col">Actions</th>
            </tr>
          </thead>
          <tbody role="rowgroup">
            {visible.map((alert) => (
              <AlertRow
                key={alert.alertId}
                alert={alert}
                zoneName={zoneNames.get(alert.zoneId) ?? alert.zoneId}
                canManage={
                  alert.status === 'CLAIMED' &&
                  (alert.claimedBy === user.username || user.role === 'SUPERVISOR')
                }
                busy={commands.pending.has(alert.alertId)}
                message={commands.messageFor(alert)}
                onSelectAsset={onSelectAsset}
                onAction={handleAction}
                onDismiss={commands.dismiss}
              />
            ))}
          </tbody>
        </table>
        {filtered.length === 0 && <p className="empty">No alerts match this filter.</p>}
        {filtered.length > visible.length && (
          <button type="button" className="more" onClick={() => setVisibleCount(visibleCount + PAGE_SIZE)}>
            Show {Math.min(PAGE_SIZE, filtered.length - visible.length)} more of {filtered.length}
          </button>
        )}
      </div>
      {resolving && (
        <ResolveDialog
          alert={resolving}
          onClose={() => setResolving(null)}
          onSubmit={(note) => void commands.run(resolving.alertId, 'resolve', note)}
        />
      )}
    </section>
  );
}
