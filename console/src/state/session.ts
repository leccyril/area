import { useSyncExternalStore } from 'react';
import type { LoginResponse, User } from '../api/types';

export interface Session {
  token: string;
  user: User;
  expiresAt: number;
}

const STORAGE_KEY = 'perimeter.session';
const listeners = new Set<() => void>();

let session: Session | null = restore();
let notice: string | null = null;

function restore(): Session | null {
  try {
    const raw = sessionStorage.getItem(STORAGE_KEY);
    if (!raw) return null;
    const stored = JSON.parse(raw) as Session;
    return stored.expiresAt > Date.now() ? stored : null;
  } catch {
    return null;
  }
}

function set(next: Session | null, nextNotice: string | null) {
  session = next;
  notice = nextNotice;
  try {
    if (next) sessionStorage.setItem(STORAGE_KEY, JSON.stringify(next));
    else sessionStorage.removeItem(STORAGE_KEY);
  } catch {
    // storage may be disabled; the session then lives in memory only
  }
  listeners.forEach((listener) => listener());
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

export function getToken(): string | null {
  return session?.token ?? null;
}

export function signIn(login: LoginResponse) {
  set(
    { token: login.accessToken, user: login.user, expiresAt: Date.now() + login.expiresInSec * 1000 },
    null,
  );
}

export function signOut() {
  set(null, null);
}

export function expireSession() {
  if (session) set(null, 'Your session has ended. Sign in again.');
}

export function useSession(): Session | null {
  return useSyncExternalStore(subscribe, () => session);
}

export function useSessionNotice(): string | null {
  return useSyncExternalStore(subscribe, () => notice);
}
