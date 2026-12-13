import type { Map as MapLibreMap } from 'maplibre-gl';

const SIZE = 32;
const PIXEL_RATIO = 2;
const NORMAL_FILL = '#9fd0ff';
const ALERT_FILL = '#ff9a3d';
const OUTLINE = '#05080c';
const ALERT_OUTLINE = '#ffffff';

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

export function addAssetIcons(map: MapLibreMap) {
  const options = { pixelRatio: PIXEL_RATIO };
  map.addImage('arrow', draw(arrow, NORMAL_FILL, OUTLINE), options);
  map.addImage('arrow-alert', draw(arrow, ALERT_FILL, ALERT_OUTLINE), options);
  map.addImage('dot', draw(dot, NORMAL_FILL, OUTLINE), options);
  map.addImage('dot-alert', draw(dot, ALERT_FILL, ALERT_OUTLINE), options);
}
