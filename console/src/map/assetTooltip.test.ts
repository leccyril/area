import { describe, expect, it } from 'vitest';
import type { Alert, AlertStatus, Zone } from '../api/types';
import { activeAlertLines, NO_ACTIVE_ALERT } from './assetTooltip';

const ZONES: Zone[] = [{ zoneId: 'Z-01', name: 'North range', zoneClass: 'RESTRICTED', polygons: [] }];

function alert(alertId: string, assetId: string, zoneId: string, status: AlertStatus): Alert {
  return { alertId, assetId, zoneId, status, openedAt: '2026-01-01T00:00:00.000Z', triggerReportId: 'R-1' };
}

describe('asset tooltip', () => {
  it('should_say_no_active_alert_when_the_asset_has_none', () => {
    const alerts = [alert('1', 'A-2', 'Z-01', 'OPEN')];

    const lines = activeAlertLines('A-1', alerts, ZONES);

    expect(lines).toEqual([NO_ACTIVE_ALERT]);
  });

  it('should_say_no_active_alert_when_every_alert_is_resolved', () => {
    const alerts = [alert('1', 'A-1', 'Z-01', 'RESOLVED')];

    const lines = activeAlertLines('A-1', alerts, ZONES);

    expect(lines).toEqual([NO_ACTIVE_ALERT]);
  });

  it('should_name_the_zone_and_the_status_when_an_alert_is_active', () => {
    const alerts = [alert('1', 'A-1', 'Z-01', 'CLAIMED')];

    const lines = activeAlertLines('A-1', alerts, ZONES);

    expect(lines).toEqual(['Active alert: North range (CLAIMED)']);
  });

  it('should_fall_back_to_the_zone_id_when_the_zone_is_unknown', () => {
    const alerts = [alert('1', 'A-1', 'Z-09', 'OPEN')];

    const lines = activeAlertLines('A-1', alerts, ZONES);

    expect(lines).toEqual(['Active alert: Z-09 (OPEN)']);
  });
});
