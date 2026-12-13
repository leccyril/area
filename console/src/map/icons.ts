import type { Map as MapLibreMap } from 'maplibre-gl';
import type { Theme } from '../state/theme';

const SIZE = 32;
const PIXEL_RATIO = 2;

interface IconColours {
  fill: string;
  outline: string;
  alertFill: string;
  alertOutline: string;
}

const COLOURS: Record<Theme, IconColours> = {
  dark: { fill: '#9fd0ff', outline: '#05080c', alertFill: '#ff9a3d', alertOutline: '#ffffff' },
  light: { fill: '#1d5fa8', outline: '#ffffff', alertFill: '#c2410c', alertOutline: '#16202b' },
};

function draw(shape: (context: CanvasRenderingContext2D) => void, fill: string, outline: string): ImageData {
  const canvas = document.createElement('canvas');
  canvas.width = SIZE;
  canvas.height = SIZE;
  const context = canvas.getContext('2d');
  if (!context) throw new Error('2D canvas is not available');
  context.beginPath();
  shape(context);
  context.closePath();
  context.fillStyle = fill;
  context.strokeStyle = outline;
  context.lineWidth = 3;
  context.lineJoin = 'round';
  context.stroke();
  context.fill();
  return context.getImageData(0, 0, SIZE, SIZE);
}

function arrow(context: CanvasRenderingContext2D) {
  context.moveTo(16, 3);
  context.lineTo(26, 28);
  context.lineTo(16, 22);
  context.lineTo(6, 28);
}

function dot(context: CanvasRenderingContext2D) {
  context.arc(16, 16, 8, 0, 2 * Math.PI);
}

function setImage(map: MapLibreMap, id: string, image: ImageData) {
  if (map.hasImage(id)) map.updateImage(id, image);
  else map.addImage(id, image, { pixelRatio: PIXEL_RATIO });
}

export function setAssetIcons(map: MapLibreMap, theme: Theme) {
  const colours = COLOURS[theme];
  setImage(map, 'arrow', draw(arrow, colours.fill, colours.outline));
  setImage(map, 'arrow-alert', draw(arrow, colours.alertFill, colours.alertOutline));
  setImage(map, 'dot', draw(dot, colours.fill, colours.outline));
  setImage(map, 'dot-alert', draw(dot, colours.alertFill, colours.alertOutline));
}
