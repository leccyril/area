export type Role = 'INGEST' | 'OPERATOR' | 'SUPERVISOR';

export interface User {
  username: string;
  role: Role;
}

export interface LoginResponse {
  accessToken: string;
  tokenType: string;
  expiresInSec: number;
  user: User;
}

export interface AssetPosition {
  assetId: string;
  kind?: string | null;
  reportId: string;
  observedAt: string;
  lat: number;
  lon: number;
  speedKn?: number | null;
  headingDeg?: number | null;
  source?: string | null;
}

export interface TrackPoint {
  reportId: string;
  observedAt: string;
  lat: number;
  lon: number;
  source?: string | null;
  sourceType: SourceType;
}

export type SourceType = 'SATELLITE' | 'GROUND' | 'MOBILE' | 'UNKNOWN';

export type AlertStatus = 'OPEN' | 'CLAIMED' | 'RESOLVED';

export interface Alert {
  alertId: string;
  assetId: string;
  zoneId: string;
  status: AlertStatus;
  openedAt: string;
  triggerReportId: string;
  triggerObservedAt?: string;
  claimedBy?: string | null;
  claimedAt?: string | null;
  resolvedBy?: string | null;
  resolvedAt?: string | null;
  resolutionNote?: string | null;
}

export interface AuditEntry {
  at: string;
  actor: string;
  action: 'OPENED' | 'CLAIMED' | 'RELEASED' | 'RESOLVED';
  fromStatus?: string | null;
  toStatus: AlertStatus;
}

export interface Problem {
  type: string;
  title: string;
  status: number;
  code: string;
  detail?: string;
  instance?: string;
}

export interface AssetList {
  items: AssetPosition[];
  truncated: boolean;
}

export interface TrackList {
  items: TrackPoint[];
  truncated: boolean;
}

export interface AlertPage {
  items: Alert[];
  nextCursor: string | null;
}

export interface AuditList {
  items: AuditEntry[];
}

export type ZoneClass = 'RESTRICTED' | 'ADVISORY';

export type Ring = [number, number][];

export interface Zone {
  zoneId: string;
  name: string;
  zoneClass: ZoneClass;
  polygons: Ring[][];
}

export interface ZoneList {
  items: Zone[];
}

export type AlertAction = 'claim' | 'release' | 'resolve';
