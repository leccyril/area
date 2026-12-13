import type { ExpressionSpecification, Map as MapLibreMap, MapOptions } from 'maplibre-gl';
import type { Theme } from '../state/theme';
import { buildGraticule, EMPTY_COLLECTION } from './geojson';

type InlineStyle = Exclude<NonNullable<MapOptions['style']>, string>;

interface MapPalette {
  background: string;
  graticuleMajor: string;
  graticuleMinor: string;
  restricted: string;
  advisory: string;
  track: string;
  selection: string;
}

const PALETTES: Record<Theme, MapPalette> = {
  dark: {
    background: '#0a0e13',
    graticuleMajor: '#2b394b',
    graticuleMinor: '#172029',
    restricted: '#ff6b5e',
    advisory: '#f2b84b',
    track: '#7fe0c3',
    selection: '#ffffff',
  },
  light: {
    background: '#e6ecf2',
    graticuleMajor: '#b3c0cf',
    graticuleMinor: '#d2dbe5',
    restricted: '#c62f22',
    advisory: '#8a5a00',
    track: '#0f7a5f',
    selection: '#16202b',
  },
};

function graticuleColour(palette: MapPalette): ExpressionSpecification {
  return ['case', ['get', 'major'], palette.graticuleMajor, palette.graticuleMinor];
}

function zoneFillColour(palette: MapPalette): ExpressionSpecification {
  return ['match', ['get', 'zoneClass'], 'RESTRICTED', palette.restricted, palette.advisory];
}

export function applyMapTheme(map: MapLibreMap, theme: Theme) {
  const palette = PALETTES[theme];
  map.setPaintProperty('background', 'background-color', palette.background);
  map.setPaintProperty('graticule', 'line-color', graticuleColour(palette));
  map.setPaintProperty('zone-fill', 'fill-color', zoneFillColour(palette));
  map.setPaintProperty('zone-outline-restricted', 'line-color', palette.restricted);
  map.setPaintProperty('zone-outline-advisory', 'line-color', palette.advisory);
  map.setPaintProperty('track-line', 'line-color', palette.track);
  map.setPaintProperty('selected', 'circle-stroke-color', palette.selection);
}

const RESTRICTED = PALETTES.dark.restricted;
const ADVISORY = PALETTES.dark.advisory;
const TRACK = PALETTES.dark.track;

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
