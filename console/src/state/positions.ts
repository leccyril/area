import type { AssetPosition } from '../api/types';

const positions = new Map<string, AssetPosition>();
let revision = 0;

export function applyPositions(items: AssetPosition[]) {
  for (const item of items) {
    const current = positions.get(item.assetId);
    if (current && Date.parse(item.observedAt) <= Date.parse(current.observedAt)) continue;
    positions.set(item.assetId, item);
    revision += 1;
  }
}

export function clearPositions() {
  positions.clear();
  revision += 1;
}

export function getPosition(assetId: string): AssetPosition | undefined {
  return positions.get(assetId);
}

export function allPositions(): IterableIterator<AssetPosition> {
  return positions.values();
}

export function allAssetIds(): IterableIterator<string> {
  return positions.keys();
}

export function positionCount(): number {
  return positions.size;
}

export function positionsRevision(): number {
  return revision;
}
