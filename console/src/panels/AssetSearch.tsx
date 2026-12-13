import { useState, type FormEvent, type KeyboardEvent } from 'react';
import { MIN_QUERY_LENGTH, findAssetIds, normaliseAssetQuery } from '../state/assetSearch';
import { allAssetIds, getPosition } from '../state/positions';

const LIST_ID = 'asset-search-list';
const NO_ACTIVE_OPTION = -1;

interface Props {
  onSelectAsset: (assetId: string) => void;
}

function optionId(index: number): string {
  return `${LIST_ID}-${index}`;
}

export function AssetSearch({ onSelectAsset }: Props) {
  const [query, setQuery] = useState('');
  const [open, setOpen] = useState(false);
  const [activeIndex, setActiveIndex] = useState(NO_ACTIVE_OPTION);
  const [notFound, setNotFound] = useState<string | null>(null);

  const wanted = normaliseAssetQuery(query);
  const searching = open && wanted.length >= MIN_QUERY_LENGTH;
  const matches = findAssetIds(searching ? allAssetIds() : [], query);
  const listed = matches.assetIds;
  const showList = searching && listed.length > 0;

  function choose(assetId: string) {
    setQuery(assetId);
    setOpen(false);
    setNotFound(null);
    onSelectAsset(assetId);
  }

  function submit(event: FormEvent) {
    event.preventDefault();
    if (!wanted) return;
    const assetId = listed[activeIndex] ?? (getPosition(wanted) ? wanted : undefined);
    const onlyMatch = matches.total === 1 ? listed[0] : undefined;
    const chosen = assetId ?? onlyMatch;
    if (chosen) choose(chosen);
    else setNotFound(wanted);
  }

  function moveActive(step: number) {
    if (listed.length === 0) return;
    setOpen(true);
    setActiveIndex((activeIndex + step + listed.length + (activeIndex < 0 && step < 0 ? 1 : 0)) % listed.length);
  }

  function handleKey(event: KeyboardEvent) {
    if (event.key === 'Escape' && open) setOpen(false);
    else if (event.key === 'ArrowDown') moveActive(1);
    else if (event.key === 'ArrowUp') moveActive(-1);
    else return;
    event.preventDefault();
  }

  function statusText(): string {
    if (notFound) return `No asset ${notFound}`;
    if (searching && matches.total === 0) return `No asset matches ${wanted}`;
    return '';
  }

  return (
    <form className="asset-search" role="search" onSubmit={submit}>
      <label htmlFor="asset-search-input">Asset</label>
      <div className="asset-search-field">
        <input
          id="asset-search-input"
          role="combobox"
          aria-expanded={showList}
          aria-controls={LIST_ID}
          aria-autocomplete="list"
          aria-activedescendant={showList && activeIndex >= 0 ? optionId(activeIndex) : undefined}
          aria-describedby="asset-search-hint"
          value={query}
          onChange={(event) => {
            setQuery(event.target.value);
            setOpen(true);
            setActiveIndex(NO_ACTIVE_OPTION);
            setNotFound(null);
          }}
          onFocus={() => setOpen(true)}
          onBlur={() => setOpen(false)}
          onKeyDown={handleKey}
          placeholder="AST-00417"
          autoComplete="off"
          spellCheck={false}
        />
        <span id="asset-search-hint" className="visually-hidden">
          Type at least {MIN_QUERY_LENGTH} characters to list matching assets.
        </span>
        <div className="asset-suggestions" hidden={!showList}>
          <ul id={LIST_ID} role="listbox" aria-label="Matching assets">
            {listed.map((assetId, index) => (
              <li
                key={assetId}
                id={optionId(index)}
                role="option"
                aria-selected={index === activeIndex}
                onMouseDown={(event) => event.preventDefault()}
                onClick={() => choose(assetId)}
              >
                {assetId}
              </li>
            ))}
          </ul>
          {matches.total > listed.length && (
            <p className="muted">
              {matches.total - listed.length} more, keep typing
            </p>
          )}
        </div>
      </div>
      <button type="submit">Find</button>
      <span className="error" role="status">
        {statusText()}
      </span>
    </form>
  );
}
