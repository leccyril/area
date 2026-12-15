import { describe, expect, it } from 'vitest';
import type { AssetPosition, Zone } from '../api/types';
import { positionsBounds, zonesBounds } from './geojson';

function zone(zoneId: string, ring: [number, number][]): Zone {
  return { zoneId, name: zoneId, zoneClass: 'RESTRICTED', polygons: [[ring]] };
}

describe('zone bounds', () => {
  it('should_return_nothing_when_there_is_no_zone', () => {
    const bounds = zonesBounds([]);

    expect(bounds).toBeNull();
  });

  it('should_cover_every_zone_when_several_are_given', () => {
    const zones = [zone('Z-01', [[170, 35], [172, 35], [172, 37]]), zone('Z-02', [[174, 33], [176, 40], [175, 34]])];

    const bounds = zonesBounds(zones);

    expect(bounds).toEqual([[170, 33], [176, 40]]);
  });

  it('should_stay_narrow_when_a_zone_crosses_the_antimeridian', () => {
    const zones = [zone('Z-08', [[179.3, 36], [-179.4, 36], [-179.4, 37]])];

    const bounds = zonesBounds(zones);

    expect(bounds).toEqual([[179.3, 36], [180.6, 37]]);
  });
});

function position(assetId: string, lon: number, lat: number): AssetPosition {
  return { assetId, reportId: assetId, observedAt: '2026-01-01T00:00:00.000Z', lat, lon };
}

describe('position bounds', () => {
  it('should_return_nothing_when_there_is_no_position', () => {
    const bounds = positionsBounds([]);

    expect(bounds).toBeNull();
  });

  it('should_cover_every_position_when_several_are_given', () => {
    const positions = [position('A-1', 170, 35), position('A-2', 176, 33), position('A-3', 172, 40)];

    const bounds = positionsBounds(positions);

    expect(bounds).toEqual([[170, 33], [176, 40]]);
  });

  it('should_stay_narrow_when_positions_sit_on_both_sides_of_the_antimeridian', () => {
    const positions = [position('A-1', 179.5, 36), position('A-2', -179.5, 37)];

    const bounds = positionsBounds(positions);

    expect(bounds).toEqual([[179.5, 36], [180.5, 37]]);
  });
});
