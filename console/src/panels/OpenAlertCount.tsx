import { useAlerts } from '../state/alerts';

export function OpenAlertCount() {
  const openCount = useAlerts().filter((alert) => alert.status === 'OPEN').length;
  return (
    <span className={openCount > 0 ? 'side-count side-count-open' : 'side-count'}>
      {openCount}
      <span className="visually-hidden"> open alerts</span>
    </span>
  );
}
