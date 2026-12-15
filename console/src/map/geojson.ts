import type { Feature, FeatureCollection } from 'geojson';
import type { Alert, AssetPosition, TrackPoint, Zone } from '../api/types';
import { displayLon } from '../format';

type Position = [number, number];

const GRATICULE = { west: 140, east: 220, south: 10, north: 60, majorEvery: 5 };

export const EMPTY_COLLECTION: FeatureCollection = { type: 'FeatureCollection', features: [] };

function graticuleLine(from: Position, to: Position, degree: number): Feature {
  return {
    type: 'Feature',
    properties: { major: degree % GRATICULE.majorEvery === 0 },
    geometry: { type: 'LineString', coordinates: [from, to] },
  };
}

export function buildGraticule(): FeatureCollection {
  const { west, east, south, north } = GRATICULE;
  const features: Feature[] = [];
  for (let lon = west; lon <= east; lon += 1) {
    features.push(graticuleLine([lon, south], [lon, north], lon));
  }
  for (let lat = south; lat <= north; lat += 1) {
    features.push(graticuleLine([west, lat], [east, lat], lat));
  }
  return { type: 'FeatureCollection', features };
}

export function zonesToGeoJson(zones: Zone[]): FeatureCollection {
  return {
    type: 'FeatureCollection',
    features: zones.map((zone) => ({
      type: 'Feature',
      properties: { zoneId: zone.zoneId, zoneClass: zone.zoneClass },
      geometry: {
        type: 'MultiPolygon',
        coordinates: zone.polygons.map((polygon) =>
          polygon.map((ring) => ring.map(([lon, lat]) => [displayLon(lon), lat])),
        ),
      },
    })),
  };
}

export function zoneLabelPosition(zone: Zone): Position | null {
  const outer = zone.polygons[0]?.[0];
  if (!outer || outer.length === 0) return null;
  const lons = outer.map((vertex) => displayLon(vertex[0]));
  const lats = outer.map((vertex) => vertex[1]);
  return [(Math.min(...lons) + Math.max(...lons)) / 2, Math.max(...lats)];
}

export function zonesBounds(zones: Zone[]): [Position, Position] | null {
  const vertices = zones.flatMap((zone) => zone.polygons.flat(2));
  if (vertices.length === 0) return null;
  const lons = vertices.map((vertex) => displayLon(vertex[0]));
  const lats = vertices.map((vertex) => vertex[1]);
  return [
    [Math.min(...lons), Math.min(...lats)],
    [Math.max(...lons), Math.max(...lats)],
  ];
}

export function positionsBounds(positions: Iterable<AssetPosition>): [Position, Position] | null {
  let bounds: [Position, Position] | null = null;
  for (const position of positions) {
    const lon = displayLon(position.lon);
    const [min, max]: [Position, Position] = bounds ?? [[lon, position.lat], [lon, position.lat]];
    bounds = [
      [Math.min(min[0], lon), Math.min(min[1], position.lat)],
      [Math.max(max[0], lon), Math.max(max[1], position.lat)],
    ];
  }
  return bounds;
}

export function activeAlertAssetIds(alerts: Alert[]): Set<string> {
  const ids = new Set<string>();
  for (const alert of alerts) {
    if (alert.status !== 'RESOLVED') ids.add(alert.assetId);
  }
  return ids;
}

export function assetsToGeoJson(
  positions: Iterable<AssetPosition>,
  alerting: Set<string>,
): FeatureCollection {
  const features: Feature[] = [];
  for (const position of positions) {
    const heading = position.headingDeg;
    features.push({
      type: 'Feature',
      properties: {
        id: position.assetId,
        alert: alerting.has(position.assetId),
        ...(heading == null ? {} : { heading }),
      },
      geometry: { type: 'Point', coordinates: [displayLon(position.lon), position.lat] },
    });
  }
  return { type: 'FeatureCollection', features };
}

export function pointToGeoJson(position: AssetPosition | undefined): FeatureCollection {
  if (!position) return EMPTY_COLLECTION;
  return {
    type: 'FeatureCollection',
    features: [
      {
        type: 'Feature',
        properties: {},
        geometry: { type: 'Point', coordinates: [displayLon(position.lon), position.lat] },
      },
    ],
  };
}

export function trackToGeoJson(track: TrackPoint[]): FeatureCollection {
  if (track.length < 2) return EMPTY_COLLECTION;
  return {
    type: 'FeatureCollection',
    features: [
      {
        type: 'Feature',
        properties: {},
        geometry: {
          type: 'LineString',
          coordinates: track.map((point) => [displayLon(point.lon), point.lat]),
        },
      },
    ],
  };
}
