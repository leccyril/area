import { describe, expect, it } from 'vitest';
import type { Zone } from '../api/types';
import { zonesBounds } from './geojson';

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
