import { expireSession, getToken } from '../state/session';
import type {
  Alert,
  AlertAction,
  AlertPage,
  AssetList,
  AssetPosition,
  LoginResponse,
  Problem,
  TrackList,
  ZoneList,
} from './types';

export class ApiError extends Error {
  readonly status: number;
  readonly problem: Problem;

  constructor(problem: Problem) {
    super(problem.detail ?? problem.title);
    this.status = problem.status;
    this.problem = problem;
  }
}

export async function toApiError(response: Response): Promise<ApiError> {
  try {
    return new ApiError((await response.json()) as Problem);
  } catch {
    return new ApiError({
      type: 'about:blank',
      title: response.statusText || 'Request failed',
      status: response.status,
      code: 'UNKNOWN',
    });
  }
}

export function authHeaders(): Record<string, string> {
  const token = getToken();
  return token ? { Authorization: `Bearer ${token}` } : {};
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const response = await fetch(`/api/v1${path}`, {
    ...init,
    headers: { ...authHeaders(), ...init.headers },
  });
  if (response.ok) return (await response.json()) as T;
  const error = await toApiError(response);
  if (response.status === 401 && path !== '/auth/login') expireSession();
  throw error;
}

function post<T>(path: string, body?: unknown): Promise<T> {
  return request<T>(path, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
}

export function login(username: string, password: string): Promise<LoginResponse> {
  return post<LoginResponse>('/auth/login', { username, password });
}

export function fetchAllAssets(signal?: AbortSignal): Promise<AssetList> {
  return request<AssetList>('/assets?bbox=-180,-90,180,90&limit=5000', { signal });
}

export function fetchAsset(assetId: string, signal?: AbortSignal): Promise<AssetPosition> {
  return request<AssetPosition>(`/assets/${encodeURIComponent(assetId)}`, { signal });
}

export function fetchTrack(assetId: string, from: string, signal?: AbortSignal): Promise<TrackList> {
  const query = new URLSearchParams({ from, limit: '5000' });
  return request<TrackList>(`/assets/${encodeURIComponent(assetId)}/track?${query}`, { signal });
}

export async function fetchAllAlerts(signal?: AbortSignal): Promise<Alert[]> {
  const alerts: Alert[] = [];
  let cursor: string | null = null;
  do {
    const query = new URLSearchParams({ limit: '500' });
    if (cursor) query.set('cursor', cursor);
    const page: AlertPage = await request<AlertPage>(`/alerts?${query}`, { signal });
    alerts.push(...page.items);
    cursor = page.nextCursor;
  } while (cursor);
  return alerts;
}

export function fetchAlert(alertId: string): Promise<Alert> {
  return request<Alert>(`/alerts/${encodeURIComponent(alertId)}`);
}

export function sendAlertCommand(alertId: string, action: AlertAction, note?: string): Promise<Alert> {
  const body = action === 'resolve' ? { note } : undefined;
  return post<Alert>(`/alerts/${encodeURIComponent(alertId)}/${action}`, body);
}

export function fetchZones(signal?: AbortSignal): Promise<ZoneList> {
  return request<ZoneList>('/zones', { signal });
}

export function fetchZoneAssets(zoneId: string, signal?: AbortSignal): Promise<AssetList> {
  return request<AssetList>(`/zones/${encodeURIComponent(zoneId)}/assets?limit=5000`, { signal });
}
