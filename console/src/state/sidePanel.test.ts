import { describe, expect, it } from 'vitest';
import { resolveCollapsed } from './sidePanel';

describe('side panel state', () => {
  it('should_use_stored_state_when_operator_already_chose_on_a_wide_screen', () => {
    expect(resolveCollapsed('collapsed', false)).toBe(true);
    expect(resolveCollapsed('open', false)).toBe(false);
  });

  it('should_start_open_on_a_wide_screen_when_nothing_is_stored', () => {
    const collapsed = resolveCollapsed(null, false);

    expect(collapsed).toBe(false);
  });

  it('should_start_collapsed_on_a_narrow_screen_when_the_stored_state_is_open', () => {
    const collapsed = resolveCollapsed('open', true);

    expect(collapsed).toBe(true);
  });

  it('should_ignore_stored_value_when_it_is_not_a_panel_state', () => {
    const collapsed = resolveCollapsed('half', false);

    expect(collapsed).toBe(false);
  });
});
