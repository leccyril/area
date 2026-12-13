import { describe, expect, it } from 'vitest';
import { explainProblem } from './messages';
import type { Alert, Problem } from './types';

function problem(status: number, code: string): Problem {
  return { type: 'about:blank', title: 'Some title', status, code };
}

function alert(patch: Partial<Alert>): Alert {
  return {
    alertId: '1',
    assetId: 'AST-1',
    zoneId: 'Z-01',
    status: 'OPEN',
    openedAt: '2026-12-13T06:00:00.000Z',
    triggerReportId: 'r1',
    ...patch,
  };
}

describe('explainProblem', () => {
  it('should_name_the_winner_when_claim_race_is_lost', () => {
    const message = explainProblem(
      problem(409, 'ALERT_ALREADY_CLAIMED'),
      'claim',
      alert({ status: 'CLAIMED', claimedBy: 'op07' }),
    );

    expect(message).toBe('op07 claimed this alert a moment ago.');
  });

  it('should_not_invent_a_name_when_winner_is_unknown', () => {
    const message = explainProblem(problem(409, 'ALERT_ALREADY_CLAIMED'), 'claim', undefined);

    expect(message).toBe('Another operator claimed this alert a moment ago.');
  });

  it('should_name_the_owner_when_caller_is_not_the_owner', () => {
    const message = explainProblem(
      problem(403, 'NOT_ALERT_OWNER'),
      'release',
      alert({ status: 'CLAIMED', claimedBy: 'op03' }),
    );

    expect(message).toBe('This alert belongs to op03. Only the owner or a supervisor can release it.');
  });

  it('should_say_who_resolved_when_state_is_invalid_because_alert_is_resolved', () => {
    const message = explainProblem(
      problem(409, 'INVALID_STATE'),
      'claim',
      alert({ status: 'RESOLVED', resolvedBy: 'sup01' }),
    );

    expect(message).toBe('sup01 already resolved this alert.');
  });

  it('should_ask_to_claim_first_when_resolving_an_open_alert', () => {
    const message = explainProblem(problem(409, 'INVALID_STATE'), 'resolve', alert({ status: 'OPEN' }));

    expect(message).toBe('This alert is not claimed any more. Claim it before resolving it.');
  });

  it('should_fall_back_to_server_title_when_code_is_unknown', () => {
    const message = explainProblem(problem(500, 'INTERNAL_ERROR'), 'claim', undefined);

    expect(message).toBe('The server could not claim the alert (Some title). Try again.');
  });
});
