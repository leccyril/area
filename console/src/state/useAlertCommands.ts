import { useState } from 'react';
import { ApiError, fetchAlert, sendAlertCommand } from '../api/client';
import { explainProblem, NETWORK_ERROR_MESSAGE } from '../api/messages';
import type { Alert, AlertAction } from '../api/types';
import { applyAlerts, getAlerts } from './alerts';

async function reloadAlert(alertId: string): Promise<Alert | undefined> {
  try {
    const fresh = await fetchAlert(alertId);
    applyAlerts([fresh]);
    return fresh;
  } catch {
    return getAlerts().find((alert) => alert.alertId === alertId);
  }
}

interface CommandMessage {
  text: string;
  alertState: string;
}

function stateOf(alert: Alert | undefined): string {
  return `${alert?.status}:${alert?.claimedBy}`;
}

export function useAlertCommands(onSettled: (alertId: string) => void) {
  const [pending, setPending] = useState<ReadonlySet<string>>(new Set());
  const [messages, setMessages] = useState<ReadonlyMap<string, CommandMessage>>(new Map());

  function setMessage(alertId: string, message: CommandMessage | null) {
    setMessages((previous) => {
      const next = new Map(previous);
      if (message) next.set(alertId, message);
      else next.delete(alertId);
      return next;
    });
  }

  function setBusy(alertId: string, busy: boolean) {
    setPending((previous) => {
      const next = new Set(previous);
      if (busy) next.add(alertId);
      else next.delete(alertId);
      return next;
    });
  }

  async function run(alertId: string, action: AlertAction, note?: string) {
    if (pending.has(alertId)) return;
    setBusy(alertId, true);
    setMessage(alertId, null);
    try {
      applyAlerts([await sendAlertCommand(alertId, action, note)]);
    } catch (error) {
      const fresh = await reloadAlert(alertId);
      const isProblem = error instanceof ApiError;
      const text = isProblem ? explainProblem(error.problem, action, fresh) : NETWORK_ERROR_MESSAGE;
      setMessage(alertId, { text, alertState: stateOf(fresh) });
    } finally {
      setBusy(alertId, false);
      onSettled(alertId);
    }
  }

  function messageFor(alert: Alert): string | undefined {
    const message = messages.get(alert.alertId);
    // An explanation is only true for the state it was written about.
    return message && message.alertState === stateOf(alert) ? message.text : undefined;
  }

  return { pending, messageFor, run, dismiss: (alertId: string) => setMessage(alertId, null) };
}
