import type { Alert, AlertAction, Problem } from './types';

function explainInvalidState(action: AlertAction, alert: Alert | undefined): string {
  if (alert?.status === 'RESOLVED') {
    return `${alert.resolvedBy ?? 'Another operator'} already resolved this alert.`;
  }
  if (alert?.status === 'OPEN' && action === 'resolve') {
    return 'This alert is not claimed any more. Claim it before resolving it.';
  }
  if (alert?.status === 'OPEN' && action === 'release') {
    return 'This alert was already released. It is open again.';
  }
  return `The alert changed before your action arrived${alert ? `; it is now ${alert.status}` : ''}.`;
}

export function explainProblem(problem: Problem, action: AlertAction, alert: Alert | undefined): string {
  switch (problem.code) {
    case 'ALERT_ALREADY_CLAIMED':
      return `${alert?.claimedBy ?? 'Another operator'} claimed this alert a moment ago.`;
    case 'NOT_ALERT_OWNER':
      return `This alert belongs to ${alert?.claimedBy ?? 'another operator'}. Only the owner or a supervisor can ${action} it.`;
    case 'INVALID_STATE':
      return explainInvalidState(action, alert);
    case 'VALIDATION_FAILED':
      return 'The note must contain 1 to 500 characters.';
    case 'NOT_FOUND':
      return 'This alert no longer exists on the server.';
    case 'FORBIDDEN':
      return 'Your role does not allow this action.';
    case 'UNAUTHENTICATED':
      return 'Your session has ended. Sign in again.';
    default:
      return `The server could not ${action} the alert (${problem.title}). Try again.`;
  }
}

export const NETWORK_ERROR_MESSAGE =
  'The server could not be reached, so the action was not confirmed. The row shows the last known state.';
