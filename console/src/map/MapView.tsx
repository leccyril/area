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
import type { TrackPoint, Zone } from '../api/types';
import { displayLon, formatCoordinate } from '../format';
import { getAlerts } from '../state/alerts';
import { allPositions, getPosition, positionsRevision } from '../state/positions';
import { useTheme } from '../state/theme';
import { useZones } from '../state/zones';
import { activeAlertLines } from './assetTooltip';
import {
  activeAlertAssetIds,
  assetsToGeoJson,
  pointToGeoJson,
  positionsBounds,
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
const REFIT_MAX_ZOOM = 8;
const TOOLTIP_OFFSET_PX = 14;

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

function hasVisibleAsset(map: MapLibreMap): boolean {
  const view = map.getBounds();
  for (const position of allPositions()) {
    if (view.contains([displayLon(position.lon), position.lat])) return true;
  }
  return false;
}

// An operator left on an empty part of the map would miss every movement, so the view returns to the assets.
function refitWhenNoAssetVisible(map: MapLibreMap) {
  if (map.isMoving() || hasVisibleAsset(map)) return;
  const bounds = positionsBounds(allPositions());
  if (bounds) map.fitBounds(bounds, { padding: FIT_PADDING_PX, maxZoom: REFIT_MAX_ZOOM });
}

function tooltipLine(text: string, className: string): HTMLElement {
  const line = document.createElement('span');
  line.className = className;
  line.textContent = text;
  return line;
}

function bindAssetTooltip(map: MapLibreMap, tooltip: HTMLElement, alertLines: (assetId: string) => string[]) {
  map.on('mousemove', 'assets', (event) => {
    const assetId: unknown = event.features?.[0]?.properties.id;
    if (typeof assetId !== 'string') return;
    const alerting = event.features?.[0]?.properties.alert === true;
    const lines = alertLines(assetId).map((line) => tooltipLine(line, alerting ? 'map-tooltip-alert' : ''));
    tooltip.replaceChildren(tooltipLine(assetId, 'map-tooltip-name'), ...lines);
    tooltip.style.transform =
      `translate(${event.point.x + TOOLTIP_OFFSET_PX}px, ${event.point.y + TOOLTIP_OFFSET_PX}px)`;
    tooltip.hidden = false;
  });
  map.on('mouseleave', 'assets', () => {
    tooltip.hidden = true;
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
  const tooltipRef = useRef<HTMLDivElement>(null);
  const mapRef = useRef<MapLibreMap | null>(null);
  const selectedRef = useRef(selectedAssetId);
  const onSelectRef = useRef(onSelect);
  const [ready, setReady] = useState(false);
  const zones = useZones();
  const theme = useTheme();
  const themeRef = useRef(theme);
  const zonesRef = useRef<Zone[]>(zones);
  const fittedRef = useRef(false);

  useEffect(() => {
    selectedRef.current = selectedAssetId;
    themeRef.current = theme;
    zonesRef.current = zones;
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
      refitWhenNoAssetVisible(map);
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
    if (tooltipRef.current) {
      bindAssetTooltip(map, tooltipRef.current, (assetId) => activeAlertLines(assetId, getAlerts(), zonesRef.current));
    }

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
    // The map opens on all the zones, whatever the size of the screen; done once, so a zone refresh never
    // undoes the operator's own zoom.
    const bounds = fittedRef.current ? null : zonesBounds(zones);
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
      <div ref={tooltipRef} className="map-tooltip" aria-hidden="true" hidden />
      <ul className="map-legend" aria-label="Map legend">
        <li><span className="legend-swatch legend-restricted" />Restricted zone (solid outline)</li>
        <li><span className="legend-swatch legend-advisory" />Advisory zone (dashed outline)</li>
        <li><span className="legend-swatch legend-asset" />Asset, arrow shows heading</li>
        <li><span className="legend-swatch legend-alert" />Asset with an active alert</li>
      </ul>
    </section>
  );
}
