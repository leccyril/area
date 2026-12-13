import { beforeEach, describe, expect, it } from 'vitest';
import type { Alert, AlertStatus } from '../api/types';
import {
  applyAlerts,
  beginAlertSnapshot,
  clearAlerts,
  completeAlertSnapshot,
  getAlerts,
  takeUnannouncedCount,
} from './alerts';

function alert(alertId: string, status: AlertStatus): Alert {
  return {
    alertId,
    assetId: 'AST-1',
    zoneId: 'Z-01',
    status,
    openedAt: '2026-12-13T06:00:00.000Z',
    triggerReportId: 'r1',
  };
}

describe('alert store', () => {
  beforeEach(clearAlerts);

  it('should_keep_stream_state_when_alert_changed_while_snapshot_was_loading', () => {
    beginAlertSnapshot();
    applyAlerts([alert('1', 'CLAIMED')]);
    completeAlertSnapshot([alert('1', 'OPEN'), alert('2', 'OPEN')]);

    expect(getAlerts().map((item) => item.status)).toEqual(['CLAIMED', 'OPEN']);
  });

  it('should_drop_alert_when_snapshot_no_longer_contains_it', () => {
    completeAlertSnapshot([alert('1', 'OPEN'), alert('2', 'OPEN')]);
    beginAlertSnapshot();
    completeAlertSnapshot([alert('2', 'OPEN')]);

    expect(getAlerts().map((item) => item.alertId)).toEqual(['2']);
  });

  it('should_order_ids_numerically_when_opened_at_is_equal', () => {
    completeAlertSnapshot([alert('10', 'OPEN'), alert('9', 'OPEN')]);

    expect(getAlerts().map((item) => item.alertId)).toEqual(['9', '10']);
  });

  it('should_count_only_new_alerts_when_first_snapshot_is_already_loaded', () => {
    completeAlertSnapshot([alert('1', 'OPEN')]);
    applyAlerts([alert('1', 'CLAIMED'), alert('2', 'OPEN'), alert('3', 'OPEN')]);

    expect(takeUnannouncedCount()).toBe(2);
    expect(takeUnannouncedCount()).toBe(0);
  });
});
