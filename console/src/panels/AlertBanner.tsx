import { useAlerts } from '../state/alerts';

interface Props {
  onShowAlerts: () => void;
}

export function AlertBanner({ onShowAlerts }: Props) {
  const alerts = useAlerts();
  const open = alerts.filter((alert) => alert.status === 'OPEN').length;
  const claimed = alerts.filter((alert) => alert.status === 'CLAIMED').length;
  const unresolved = open + claimed;
  if (unresolved === 0) return null;

  return (
    <section className="alert-banner" aria-label="Unresolved alerts">
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d="M12 3 2 20h20L12 3Z M12 10v4 M12 17h.01" />
      </svg>
      <p>
        <strong>
          {unresolved} unresolved {unresolved === 1 ? 'alert' : 'alerts'}
        </strong>
        <span className="alert-banner-detail">
          {open} open, {claimed} claimed
        </span>
      </p>
      <button type="button" onClick={onShowAlerts}>
        View alerts
      </button>
    </section>
  );
}
