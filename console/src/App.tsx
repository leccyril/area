import { BrandMark, PRODUCT_NAME } from './brand';
import { useEffect, useState } from 'react';
import { MapView } from './map/MapView';
import { SignIn } from './pages/SignIn';
import { AlertPanel } from './panels/AlertPanel';
import { Announcer } from './panels/Announcer';
import { AssetDetail } from './panels/AssetDetail';
import { AssetSearch } from './panels/AssetSearch';
import { ConnectionBadge } from './panels/ConnectionBadge';
import { Diagnostics } from './panels/Diagnostics';
import { ThemeToggle } from './panels/ThemeToggle';
import { ZoneTable } from './panels/ZoneTable';
import { clearAlerts } from './state/alerts';
import { startLive, useConnection } from './state/connection';
import { clearPositions } from './state/positions';
import { signOut, useSession, type Session } from './state/session';
import { useAssetDetail } from './state/useAssetDetail';
import { setZones } from './state/zones';

type SideView = 'alerts' | 'zones';

function Console({ session }: { session: Session }) {
  const [selectedAssetId, setSelectedAssetId] = useState<string | null>(null);
  const [sideView, setSideView] = useState<SideView>('alerts');
  const [showDiagnostics, setShowDiagnostics] = useState(false);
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

  const viewButton = (view: SideView, label: string) => (
    <button type="button" aria-pressed={sideView === view} onClick={() => setSideView(view)}>
      {label}
    </button>
  );

  return (
    <div className="console">
      <a className="skip-link" href="#side">
        Skip to alerts
      </a>
      <header className="top-bar">
        <h1 className="brand">
          <BrandMark />
          {PRODUCT_NAME}
        </h1>
        <ConnectionBadge />
        <AssetSearch onSelectAsset={setSelectedAssetId} />
        <button
          type="button"
          aria-pressed={showDiagnostics}
          onClick={() => setShowDiagnostics(!showDiagnostics)}
        >
          Diagnostics
        </button>
        <p className="who">
          Signed in as <strong>{session.user.username}</strong> ({session.user.role})
        </p>
        <ThemeToggle />
        <button type="button" onClick={signOut}>
          Sign out
        </button>
      </header>
      <main className="workspace">
        <div className="map-area">
          <MapView selectedAssetId={selectedAssetId} track={detail.track} onSelect={setSelectedAssetId} />
          {selectedAssetId && <AssetDetail detail={detail} onClose={() => setSelectedAssetId(null)} />}
          {showDiagnostics && <Diagnostics />}
        </div>
        <aside id="side" className="side" tabIndex={-1}>
          <div className="side-views" role="group" aria-label="Side panel view">
            {viewButton('alerts', 'Alerts')}
            {viewButton('zones', 'Zones')}
          </div>
          <div hidden={sideView !== 'alerts'} className="side-content">
            <AlertPanel user={session.user} onSelectAsset={setSelectedAssetId} />
          </div>
          {sideView === 'zones' && (
            <div className="side-content">
              <ZoneTable onSelectAsset={setSelectedAssetId} />
            </div>
          )}
        </aside>
      </main>
      <Announcer />
    </div>
  );
}

export function App() {
  const session = useSession();
  return session ? <Console session={session} /> : <SignIn />;
}
