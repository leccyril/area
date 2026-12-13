import type { SourceType } from './api/types';

const PREFIXES: ReadonlyArray<readonly [string, SourceType]> = [
  ['SAT', 'SATELLITE'],
  ['GND', 'GROUND'],
  ['MOB', 'MOBILE'],
];

const LABELS: Record<SourceType, string> = {
  SATELLITE: 'Satellite',
  GROUND: 'Ground',
  MOBILE: 'Mobile',
  UNKNOWN: 'Unknown',
};

// The stream carries positions without the source type; points appended to an open track between two
// reads of the track endpoint get it from the same prefix rule as the server.
export function sourceTypeOf(source: string | null | undefined): SourceType {
  return PREFIXES.find(([prefix]) => source?.startsWith(prefix))?.[1] ?? 'UNKNOWN';
}

export function sourceTypeLabel(sourceType: SourceType): string {
  return LABELS[sourceType];
}
