import { useEffect, useState } from 'react';
import { getAlerts, takeUnannouncedCount } from '../state/alerts';

const ANNOUNCE_INTERVAL_MS = 10_000;

export function Announcer() {
  const [message, setMessage] = useState('');

  useEffect(() => {
    const timer = window.setInterval(() => {
      const added = takeUnannouncedCount();
      if (added === 0) return;
      const open = getAlerts().filter((alert) => alert.status === 'OPEN').length;
      setMessage(`${added} new ${added === 1 ? 'alert' : 'alerts'}, ${open} open`);
    }, ANNOUNCE_INTERVAL_MS);
    return () => window.clearInterval(timer);
  }, []);

  return (
    <div className="visually-hidden" aria-live="polite" aria-atomic="true">
      {message}
    </div>
  );
}
