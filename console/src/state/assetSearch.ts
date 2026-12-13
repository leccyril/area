export const MIN_QUERY_LENGTH = 3;
export const MAX_SUGGESTIONS = 8;

export interface AssetMatches {
  assetIds: string[];
  total: number;
}

const NO_MATCH: AssetMatches = { assetIds: [], total: 0 };
const collator = new Intl.Collator('en', { numeric: true });

export function normaliseAssetQuery(query: string): string {
  return query.trim().toUpperCase();
}

// Identifiers that start with the query come first; the ones that only contain it follow.
export function findAssetIds(assetIds: Iterable<string>, query: string): AssetMatches {
  const wanted = normaliseAssetQuery(query);
  if (wanted.length < MIN_QUERY_LENGTH) return NO_MATCH;
  const starting: string[] = [];
  const containing: string[] = [];
  for (const assetId of assetIds) {
    const position = assetId.toUpperCase().indexOf(wanted);
    if (position === 0) starting.push(assetId);
    else if (position > 0) containing.push(assetId);
  }
  const ordered = [...starting.sort(collator.compare), ...containing.sort(collator.compare)];
  return { assetIds: ordered.slice(0, MAX_SUGGESTIONS), total: ordered.length };
}
