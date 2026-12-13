import { beforeEach, describe, expect, it } from 'vitest';
import type { AssetPosition } from '../api/types';
import { applyPositions, clearPositions, getPosition, positionCount, positionsRevision } from './positions';

function position(assetId: string, observedAt: string, lat: number): AssetPosition {
  return { assetId, reportId: `${assetId}-${observedAt}`, observedAt, lat, lon: 170 };
}

describe('position store', () => {
  beforeEach(clearPositions);

  it('should_replace_position_when_report_is_newer', () => {
    applyPositions([position('AST-1', '2026-11-02T06:00:00.000Z', 1)]);
    applyPositions([position('AST-1', '2026-11-02T06:00:10.000Z', 2)]);

    expect(getPosition('AST-1')?.lat).toBe(2);
  });

  it('should_keep_current_position_when_report_is_older', () => {
    applyPositions([position('AST-1', '2026-11-02T06:00:10.000Z', 2)]);
    const revision = positionsRevision();
    applyPositions([position('AST-1', '2026-11-02T06:00:00.000Z', 1)]);

    expect(getPosition('AST-1')?.lat).toBe(2);
    expect(positionsRevision()).toBe(revision);
  });

  it('should_keep_current_position_when_report_has_same_time', () => {
    applyPositions([position('AST-1', '2026-11-02T06:00:10.000Z', 2)]);
    applyPositions([position('AST-1', '2026-11-02T06:00:10.000Z', 3)]);

    expect(getPosition('AST-1')?.lat).toBe(2);
  });

  it('should_store_each_asset_when_batch_has_several_assets', () => {
    applyPositions([
      position('AST-1', '2026-11-02T06:00:00.000Z', 1),
      position('AST-2', '2026-11-02T06:00:00.000Z', 2),
    ]);

    expect(positionCount()).toBe(2);
  });
});
