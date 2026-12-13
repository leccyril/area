import { describe, expect, it } from 'vitest';
import { otherTheme, resolveTheme } from './theme';

describe('theme choice', () => {
  it('should_use_stored_theme_when_operator_already_chose', () => {
    const theme = resolveTheme('light', false);

    expect(theme).toBe('light');
  });

  it('should_follow_system_preference_when_nothing_is_stored', () => {
    expect(resolveTheme(null, true)).toBe('light');
    expect(resolveTheme(null, false)).toBe('dark');
  });

  it('should_ignore_stored_value_when_it_is_not_a_theme', () => {
    const theme = resolveTheme('sepia', false);

    expect(theme).toBe('dark');
  });

  it('should_switch_to_the_other_theme_when_toggled', () => {
    expect(otherTheme('dark')).toBe('light');
    expect(otherTheme('light')).toBe('dark');
  });
});
