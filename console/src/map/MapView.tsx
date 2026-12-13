import { useEffect, useRef, useState } from 'react';
import type { FeatureCollection } from 'geojson';
import {
  Map as MapLibreMap,
  Marker,
  NavigationControl,
  setWorkerUrl,
  type GeoJSONSource,
  type PointLike,
} from 'maplibre-gl';
import workerUrl from 'maplibre-gl/dist/maplibre-gl-worker.mjs?url';
import 'maplibre-gl/dist/maplibre-gl.css';
import type { TrackPoint } from '../api/types';
import { displayLon, formatCoordinate } from '../format';
import { getAlerts } from '../state/alerts';
import { isNarrowScreen } from '../state/sidePanel';
import { allPositions, getPosition, positionsRevision } from '../state/positions';
import { useTheme } from '../state/theme';
import { useZones } from '../state/zones';
import {
  activeAlertAssetIds,
  assetsToGeoJson,
  pointToGeoJson,
  trackToGeoJson,
  zoneLabelPosition,
  zonesBounds,
  zonesToGeoJson,
} from './geojson';
import { setAssetIcons } from './icons';
import { applyMapTheme, mapStyle } from './style';

const REFRESH_INTERVAL_MS = 500;
const CLICK_TOLERANCE_PX = 6;
// The zone labels stand above and beside their zone, so the fit leaves them room.
const FIT_PADDING_PX = { top: 70, bottom: 24, left: 64, right: 64 };
const INITIAL_CENTER: [number, number] = [173.5, 36.5];

// The bundler renames the worker file, so MapLibre cannot find it next to its own module.
setWorkerUrl(workerUrl);

interface Props {
  selectedAssetId: string | null;
  track: TrackPoint[];
  onSelect: (assetId: string) => void;
}

function setSourceData(map: MapLibreMap, sourceId: string, data: FeatureCollection) {
  void map.getSource<GeoJSONSource>(sourceId)?.setData(data);
}

function createMap(container: HTMLDivElement): MapLibreMap {
  const map = new MapLibreMap({
    container,
    style: mapStyle,
    center: INITIAL_CENTER,
    zoom: 5,
    minZoom: 3,
    maxZoom: 13,
    attributionControl: false,
    dragRotate: false,
    pitchWithRotate: false,
    touchPitch: false,
  });
  map.touchZoomRotate.disableRotation();
  map.keyboard.disableRotation();
  map.addControl(new NavigationControl({ showCompass: false }), 'top-right');
  return map;
}

function bindPointerHandlers(map: MapLibreMap, onSelect: (assetId: string) => void, readout: HTMLElement | null) {
  map.on('click', (event) => {
    const { x, y } = event.point;
    const box: [PointLike, PointLike] = [
      [x - CLICK_TOLERANCE_PX, y - CLICK_TOLERANCE_PX],
      [x + CLICK_TOLERANCE_PX, y + CLICK_TOLERANCE_PX],
    ];
    const assetId: unknown = map.queryRenderedFeatures(box, { layers: ['assets'] })[0]?.properties.id;
    if (typeof assetId === 'string') onSelect(assetId);
  });
  map.on('mouseenter', 'assets', () => {
    map.getCanvas().style.cursor = 'pointer';
  });
  map.on('mouseleave', 'assets', () => {
    map.getCanvas().style.cursor = '';
  });
  map.on('mousemove', (event) => {
    if (readout) readout.textContent = formatCoordinate(event.lngLat.lat, event.lngLat.lng);
  });
}

function createZoneLabel(name: string, zoneClass: string): HTMLElement {
  const element = document.createElement('div');
  element.className = `zone-label zone-label-${zoneClass.toLowerCase()}`;
  const nameLine = document.createElement('span');
  nameLine.textContent = name;
  const classLine = document.createElement('span');
  classLine.className = 'zone-label-class';
  classLine.textContent = zoneClass;
  element.append(nameLine, classLine);
  return element;
}

export function MapView({ selectedAssetId, track, onSelect }: Props) {
  const containerRef = useRef<HTMLDivElement>(null);
  const readoutRef = useRef<HTMLDivElement>(null);
  const mapRef = useRef<MapLibreMap | null>(null);
  const selectedRef = useRef(selectedAssetId);
  const onSelectRef = useRef(onSelect);
  const [ready, setReady] = useState(false);
  const zones = useZones();
  const theme = useTheme();
  const themeRef = useRef(theme);
  const fittedRef = useRef(false);

  useEffect(() => {
    selectedRef.current = selectedAssetId;
    themeRef.current = theme;
    onSelectRef.current = onSelect;
  });

  useEffect(() => {
    if (!containerRef.current) return;
    const map = createMap(containerRef.current);
    mapRef.current = map;
    let drawnRevision = -1;
    let drawnAlerts: unknown = null;
    let drawnSelection: string | null = null;

    const refresh = () => {
      const alerts = getAlerts();
      const selection = selectedRef.current;
      if (positionsRevision() === drawnRevision && alerts === drawnAlerts && selection === drawnSelection) return;
      drawnRevision = positionsRevision();
      drawnAlerts = alerts;
      drawnSelection = selection;
      setSourceData(map, 'assets', assetsToGeoJson(allPositions(), activeAlertAssetIds(alerts)));
      setSourceData(map, 'selected', pointToGeoJson(selection ? getPosition(selection) : undefined));
    };

    let timer = 0;
    map.on('load', () => {
      setAssetIcons(map, themeRef.current);
      refresh();
      timer = window.setInterval(refresh, REFRESH_INTERVAL_MS);
      setReady(true);
    });
    bindPointerHandlers(map, (assetId) => onSelectRef.current(assetId), readoutRef.current);

    return () => {
      window.clearInterval(timer);
      mapRef.current = null;
      fittedRef.current = false;
      setReady(false);
      map.remove();
    };
  }, []);

  useEffect(() => {
    const map = mapRef.current;
    if (!map || !ready) return;
    applyMapTheme(map, theme);
    setAssetIcons(map, theme);
  }, [ready, theme]);

  useEffect(() => {
    const map = mapRef.current;
    if (!map || !ready) return;
    setSourceData(map, 'zones', zonesToGeoJson(zones));
    // A phone screen is too small for the default view, so it opens on all the zones; done once, so a
    // zone refresh never undoes the operator's own zoom.
    const bounds = fittedRef.current || !isNarrowScreen() ? null : zonesBounds(zones);
    if (bounds) {
      fittedRef.current = true;
      map.fitBounds(bounds, { padding: FIT_PADDING_PX, animate: false });
    }
    const markers = zones.flatMap((zone) => {
      const position = zoneLabelPosition(zone);
      if (!position) return [];
      const element = createZoneLabel(zone.name, zone.zoneClass);
      return [new Marker({ element, anchor: 'bottom' }).setLngLat(position).addTo(map)];
    });
    return () => markers.forEach((marker) => marker.remove());
  }, [ready, zones]);

  useEffect(() => {
    const map = mapRef.current;
    if (!map || !ready) return;
    setSourceData(map, 'track', trackToGeoJson(track));
  }, [ready, track]);

  useEffect(() => {
    const map = mapRef.current;
    const position = selectedAssetId ? getPosition(selectedAssetId) : undefined;
    if (!map || !ready) return;
    setSourceData(map, 'selected', pointToGeoJson(position));
    if (!position) return;
    const center: [number, number] = [displayLon(position.lon), position.lat];
    if (!map.getBounds().contains(center)) map.easeTo({ center });
  }, [ready, selectedAssetId]);

  return (
    <section className="map" aria-label="Map of assets and zones">
      <div ref={containerRef} className="map-canvas" />
      <div ref={readoutRef} className="map-readout" aria-hidden="true" />
      <ul className="map-legend" aria-label="Map legend">
        <li><span className="legend-swatch legend-restricted" />Restricted zone (solid outline)</li>
        <li><span className="legend-swatch legend-advisory" />Advisory zone (dashed outline)</li>
        <li><span className="legend-swatch legend-asset" />Asset, arrow shows heading</li>
        <li><span className="legend-swatch legend-alert" />Asset with an active alert</li>
      </ul>
    </section>
  );
}
