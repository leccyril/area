import type { Alert, Zone } from '../api/types';

export const NO_ACTIVE_ALERT = 'No active alert';

export function activeAlertLines(assetId: string, alerts: Alert[], zones: Zone[]): string[] {
  const lines = alerts
    .filter((alert) => alert.assetId === assetId && alert.status !== 'RESOLVED')
    .map((alert) => {
      const zoneName = zones.find((zone) => zone.zoneId === alert.zoneId)?.name ?? alert.zoneId;
      return `Active alert: ${zoneName} (${alert.status})`;
    });
  return lines.length > 0 ? lines : [NO_ACTIVE_ALERT];
}
