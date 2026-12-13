import { BrandLogo } from './brand';
import { useEffect, useState } from 'react';
import { MapView } from './map/MapView';
import { SignIn } from './pages/SignIn';
import { AlertBanner } from './panels/AlertBanner';
import { AlertPanel } from './panels/AlertPanel';
import { Announcer } from './panels/Announcer';
import { AssetDetail } from './panels/AssetDetail';
import { AssetSearch } from './panels/AssetSearch';
import { BottomNav, type Section } from './panels/BottomNav';
import { ConnectionBadge } from './panels/ConnectionBadge';
import { Diagnostics } from './panels/Diagnostics';
import { OpenAlertCount } from './panels/OpenAlertCount';
import { ThemeToggle } from './panels/ThemeToggle';
import { ZoneTable } from './panels/ZoneTable';
import { clearAlerts } from './state/alerts';
import { startLive, useConnection } from './state/connection';
import { clearPositions } from './state/positions';
import { signOut, useSession, type Session } from './state/session';
import { isNarrowScreen, readCollapsed, storeCollapsed } from './state/sidePanel';
import { useAssetDetail } from './state/useAssetDetail';
import { setZones } from './state/zones';

type SideView = 'alerts' | 'zones';

const HIDE_ICON = 'M9 6l6 6-6 6';
const SHOW_ICON = 'M15 6l-6 6 6 6';

function Console({ session }: { session: Session }) {
  const [selectedAssetId, setSelectedAssetId] = useState<string | null>(null);
  const [sideView, setSideView] = useState<SideView>('alerts');
  const [showDiagnostics, setShowDiagnostics] = useState(false);
  const [sideCollapsed, setSideCollapsed] = useState(readCollapsed);
  const [moreOpen, setMoreOpen] = useState(false);
  const connection = useConnection();
  const detail = useAssetDetail(selectedAssetId, connection.liveSince);

  useEffect(() => {
    const stopLive = startLive();
    return () => {
      stopLive();
      clearAlerts();
      clearPositions();
      setZones([]);
    };
  }, []);

  function toggleSide() {
    storeCollapsed(!sideCollapsed);
    setSideCollapsed(!sideCollapsed);
  }

  // On a narrow screen the open panel covers the map, so it gives way to the asset that was picked in it.
  function selectFromSide(assetId: string) {
    setSelectedAssetId(assetId);
    if (isNarrowScreen()) setSideCollapsed(true);
  }

  function toggleDiagnostics() {
    setShowDiagnostics(!showDiagnostics);
    setMoreOpen(false);
    if (isNarrowScreen()) setSideCollapsed(true);
  }

  function selectSection(section: Section) {
    setMoreOpen(section === 'more' && !moreOpen);
    if (section === 'more') return;
    setSideCollapsed(section === 'map');
    if (section !== 'map') setSideView(section);
  }

  const activeSection: Section = moreOpen ? 'more' : sideCollapsed ? 'map' : sideView;
  const toggleLabel = sideCollapsed ? 'Show side panel' : 'Hide side panel';
  const viewButton = (view: SideView, label: string) => (
    <button type="button" aria-pressed={sideView === view} onClick={() => setSideView(view)}>
      {label}
    </button>
  );

  return (
    <div className="console">
      <a className="skip-link" href="#side" onClick={() => setSideCollapsed(false)}>
        Skip to alerts
      </a>
      <header className="top-bar">
        <h1 className="brand">
          <BrandLogo />
        </h1>
        <ConnectionBadge />
        <AssetSearch onSelectAsset={setSelectedAssetId} />
        <div className={moreOpen ? 'top-actions top-actions-open' : 'top-actions'}>
          <button type="button" aria-pressed={showDiagnostics} onClick={toggleDiagnostics}>
            Diagnostics
          </button>
          <p className="who">
            Signed in as <strong>{session.user.username}</strong> ({session.user.role})
          </p>
          <ThemeToggle />
          <button type="button" onClick={signOut}>
            Sign out
          </button>
        </div>
      </header>
      <AlertBanner onShowAlerts={() => selectSection('alerts')} />
      <main className="workspace">
        <div className="map-area">
          <MapView selectedAssetId={selectedAssetId} track={detail.track} onSelect={setSelectedAssetId} />
          {selectedAssetId && <AssetDetail detail={detail} onClose={() => setSelectedAssetId(null)} />}
          {showDiagnostics && <Diagnostics />}
        </div>
        <aside
          id="side"
          className={sideCollapsed ? 'side side-collapsed' : 'side'}
          aria-label="Alerts and zones"
          tabIndex={-1}
        >
          <div className="side-bar">
            <button
              type="button"
              className="side-toggle"
              aria-expanded={!sideCollapsed}
              aria-controls="side-body"
              title={toggleLabel}
              onClick={toggleSide}
            >
              <svg viewBox="0 0 24 24" aria-hidden="true">
                <path d={sideCollapsed ? SHOW_ICON : HIDE_ICON} />
              </svg>
              <span className="visually-hidden">{toggleLabel}</span>
            </button>
            {sideCollapsed ? (
              <OpenAlertCount />
            ) : (
              <div className="side-views" role="group" aria-label="Side panel view">
                {viewButton('alerts', 'Alerts')}
                {viewButton('zones', 'Zones')}
              </div>
            )}
          </div>
          <div id="side-body" className="side-body" hidden={sideCollapsed}>
            <div hidden={sideView !== 'alerts'} className="side-content">
              <AlertPanel user={session.user} onSelectAsset={selectFromSide} />
            </div>
            {sideView === 'zones' && (
              <div className="side-content">
                <ZoneTable onSelectAsset={selectFromSide} />
              </div>
            )}
          </div>
        </aside>
      </main>
      <BottomNav active={activeSection} onSelect={selectSection} />
      <Announcer />
    </div>
  );
}

export function App() {
  const session = useSession();
  return session ? <Console session={session} /> : <SignIn />;
}
