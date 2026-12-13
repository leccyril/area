import type { MapOptions } from 'maplibre-gl';
import { buildGraticule, EMPTY_COLLECTION } from './geojson';

type InlineStyle = Exclude<NonNullable<MapOptions['style']>, string>;

const RESTRICTED = '#ff6b5e';
const ADVISORY = '#f2b84b';
const TRACK = '#7fe0c3';

export const mapStyle: InlineStyle = {
  version: 8,
  sources: {
    graticule: { type: 'geojson', data: buildGraticule() },
    zones: { type: 'geojson', data: EMPTY_COLLECTION },
    track: { type: 'geojson', data: EMPTY_COLLECTION },
    selected: { type: 'geojson', data: EMPTY_COLLECTION },
    assets: { type: 'geojson', data: EMPTY_COLLECTION },
  },
  layers: [
    { id: 'background', type: 'background', paint: { 'background-color': '#0a0e13' } },
    {
      id: 'graticule',
      type: 'line',
      source: 'graticule',
      paint: { 'line-color': ['case', ['get', 'major'], '#2b394b', '#172029'], 'line-width': 1 },
    },
    {
      id: 'zone-fill',
      type: 'fill',
      source: 'zones',
      paint: {
        'fill-color': ['match', ['get', 'zoneClass'], 'RESTRICTED', RESTRICTED, ADVISORY],
        'fill-opacity': 0.12,
      },
    },
    {
      id: 'zone-outline-restricted',
      type: 'line',
      source: 'zones',
      filter: ['==', ['get', 'zoneClass'], 'RESTRICTED'],
      paint: { 'line-color': RESTRICTED, 'line-width': 2 },
    },
    {
      id: 'zone-outline-advisory',
      type: 'line',
      source: 'zones',
      filter: ['==', ['get', 'zoneClass'], 'ADVISORY'],
      paint: { 'line-color': ADVISORY, 'line-width': 1.5, 'line-dasharray': [4, 3] },
    },
    {
      id: 'track-line',
      type: 'line',
      source: 'track',
      layout: { 'line-join': 'round', 'line-cap': 'round' },
      paint: { 'line-color': TRACK, 'line-width': 2 },
    },
    {
      id: 'assets',
      type: 'symbol',
      source: 'assets',
      layout: {
        'icon-image': [
          'case',
          ['has', 'heading'],
          ['case', ['get', 'alert'], 'arrow-alert', 'arrow'],
          ['case', ['get', 'alert'], 'dot-alert', 'dot'],
        ],
        'icon-rotate': ['coalesce', ['get', 'heading'], 0],
        'icon-rotation-alignment': 'map',
        'icon-size': ['interpolate', ['linear'], ['zoom'], 4, 0.55, 8, 1],
        'icon-allow-overlap': true,
        'icon-ignore-placement': true,
        'symbol-sort-key': ['case', ['get', 'alert'], 1, 0],
      },
    },
    {
      id: 'selected',
      type: 'circle',
      source: 'selected',
      paint: {
        'circle-radius': 13,
        'circle-color': 'rgba(0, 0, 0, 0)',
        'circle-stroke-color': '#ffffff',
        'circle-stroke-width': 2,
      },
    },
  ],
};
