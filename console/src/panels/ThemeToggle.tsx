import { otherTheme, toggleTheme, useTheme, type Theme } from '../state/theme';

const LABELS: Record<Theme, string> = { dark: 'Dark', light: 'Light' };

const SUN = 'M12 7a5 5 0 1 0 0 10 5 5 0 0 0 0-10Z M12 1v3 M12 20v3 M1 12h3 M20 12h3 M4.2 4.2l2.1 2.1 M17.7 17.7l2.1 2.1 M4.2 19.8l2.1-2.1 M17.7 6.3l2.1-2.1';
const MOON = 'M20 14.5A8.5 8.5 0 0 1 9.5 4a8.5 8.5 0 1 0 10.5 10.5Z';
const ICONS: Record<Theme, string> = { dark: MOON, light: SUN };

export function ThemeToggle() {
  const theme = useTheme();
  const next = otherTheme(theme);
  return (
    <button type="button" className="theme-toggle" onClick={toggleTheme} title={`Use the ${next} theme`}>
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d={ICONS[next]} />
      </svg>
      <span className="visually-hidden">Use the </span>
      {LABELS[next]}
      <span className="visually-hidden"> theme</span>
    </button>
  );
}
