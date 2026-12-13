# Perimeter operator console

React 19 + TypeScript (strict) + Vite, MapLibre GL for the map. No UI kit, no state library, no CSS framework.

## Run

```
npm ci
npm run dev        # http://localhost:5173, /api is proxied to http://localhost:8080
npm test           # vitest unit tests
npm run build      # tsc --noEmit, then vite build into dist/
docker build --platform linux/amd64 -t perimeter-console:dev .
```

The image serves `dist/` with `nginx.conf` (strict CSP). The console talks to `/api` on its own origin only.

## Air-gapped operation

The browser requests nothing from another host. The map style is an inline object with GeoJSON sources only:
no basemap, no tiles, no glyphs, no sprite. Asset icons are drawn on a canvas at start-up (`src/map/icons.ts`),
zone names are HTML markers, fonts are system fonts, and the MapLibre worker is a file of the bundle.

## State design

| State | Where it lives | Why |
| --- | --- | --- |
| Positions (3,000 assets, about 1,500 updates/s) | Plain mutable `Map` in `state/positions.ts`, outside React | A React render per update would block the main thread. The map reads the `Map` on a 500 ms timer and calls `setData` once, only if something changed. |
| Alerts | `state/alerts.ts`, read with `useSyncExternalStore` | Low rate, and the panel must re-render on every change. |
| Zones, connection status | Small stores of the same kind | Shared by the map, the panels and the header. |
| Session (token, user, expiry) | Memory and `sessionStorage` | A reload keeps the session and closing the tab ends it. Trade-off: script running in the page could read the token; the CSP (`default-src 'self'`, no inline script) is the mitigation. The token is never put in a URL. |
| Selection, filters, dialog, command errors | React component state | Local to one view and not worth sharing. |
| Selected asset track | `state/useAssetDetail.ts` | Loaded through REST for the last 15 minutes of the asset's own time, then extended from the position store once per second. |

Rules that keep the picture correct:

- Order of work: open the stream, then load the snapshot through REST, applying stream events meanwhile.
- Positions: the report with the newest `observedAt` wins, whatever the arrival order (stream or snapshot).
- Alerts carry no version. An alert that changed (stream or command) while a snapshot was loading keeps that
  state; all other alerts are replaced by the snapshot, and alerts missing from it are dropped.
- 25 s without any byte on the stream (heartbeats included) aborts the connection. Reconnection uses a backoff
  of 1 s to 10 s with jitter and retries at once on the browser `online` event. Every reconnection and every
  `resync` event reloads the snapshot. A 401 anywhere returns to the sign-in page.
- After a failed command the console reloads that alert, so the row shows the server state next to the explanation.

Known limit: a snapshot does not remove an asset that the server no longer has; positions are only ever added or replaced.
