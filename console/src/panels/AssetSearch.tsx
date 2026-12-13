import { useState, type FormEvent } from 'react';
import { getPosition } from '../state/positions';

interface Props {
  onSelectAsset: (assetId: string) => void;
}

export function AssetSearch({ onSelectAsset }: Props) {
  const [query, setQuery] = useState('');
  const [notFound, setNotFound] = useState<string | null>(null);

  function submit(event: FormEvent) {
    event.preventDefault();
    const assetId = query.trim().toUpperCase();
    if (!assetId) return;
    const known = getPosition(assetId) !== undefined;
    setNotFound(known ? null : assetId);
    if (known) onSelectAsset(assetId);
  }

  return (
    <form className="asset-search" role="search" onSubmit={submit}>
      <label htmlFor="asset-search-input">Asset</label>
      <input
        id="asset-search-input"
        value={query}
        onChange={(event) => setQuery(event.target.value)}
        placeholder="AST-00417"
        autoComplete="off"
        spellCheck={false}
      />
      <button type="submit">Find</button>
      <span className="error" role="status">
        {notFound ? `No asset ${notFound}` : ''}
      </span>
    </form>
  );
}
