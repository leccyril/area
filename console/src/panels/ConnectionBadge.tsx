import { formatLocalTime } from '../format';
import { useConnection, type ConnectionState } from '../state/connection';

function describe(connection: ConnectionState): string {
  const since = connection.interruptedSince ? formatLocalTime(connection.interruptedSince) : '';
  switch (connection.status) {
    case 'live':
      return 'Live';
    case 'connecting':
      return 'Connecting…';
    case 'reconnecting':
      return `Reconnecting… live updates interrupted since ${since}`;
    case 'offline':
      return `Offline since ${since}. Data on screen may be out of date; retrying.`;
  }
}

export function ConnectionBadge() {
  const connection = useConnection();
  return (
    <div className={`connection connection-${connection.status}`} role="status">
      <span className="connection-mark" aria-hidden="true" />
      {describe(connection)}
    </div>
  );
}
