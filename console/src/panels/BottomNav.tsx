import { OpenAlertCount } from './OpenAlertCount';

export type Section = 'map' | 'alerts' | 'zones' | 'more';

interface Props {
  active: Section;
  onSelect: (section: Section) => void;
}

const SECTIONS: { section: Section; label: string; icon: string }[] = [
  { section: 'map', label: 'Map', icon: 'M9 4 3 6v14l6-2 6 2 6-2V4l-6 2-6-2Z M9 4v14 M15 6v14' },
  { section: 'alerts', label: 'Alerts', icon: 'M6 16v-5a6 6 0 0 1 12 0v5l2 2H4l2-2Z M10 21h4' },
  { section: 'zones', label: 'Zones', icon: 'M12 3 3 8l9 5 9-5-9-5Z M3 13l9 5 9-5' },
  { section: 'more', label: 'More', icon: 'M5 12h.01 M12 12h.01 M19 12h.01' },
];

export function BottomNav({ active, onSelect }: Props) {
  return (
    <nav className="bottom-nav" aria-label="Sections">
      {SECTIONS.map(({ section, label, icon }) => (
        <button
          key={section}
          type="button"
          className={`bottom-nav-${section}`}
          aria-pressed={active === section}
          onClick={() => onSelect(section)}
        >
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <path d={icon} />
          </svg>
          {label}
          {section === 'alerts' && <OpenAlertCount />}
        </button>
      ))}
    </nav>
  );
}
