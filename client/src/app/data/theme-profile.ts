import { Theme } from '../models/enums';

/** Area identity as data (Part 17.4): one renderer, four ThemeProfiles. */
export interface ThemeProfile {
  id: Theme;
  tiles: string;                     // folder under assets/tiles_hd/
  tint: string;                      // ambient light colour for the lighting layer
  accent: string;                    // UI / title accent
  particles: { kind: 'drip' | 'sand' | 'motes' | 'pages'; rate: number };
  debris: { small: string; medium: string; large: string };   // cave-in chunks (library = books and pages)
  audio: { bed: string; theme: string };
  lore: string;                      // second line of the area title card
}

export const TILES_ROOT = 'assets/tiles_hd';

export const DEBRIS = (folder: string) => ({
  small: `${TILES_ROOT}/${folder}/debris_s.png`,
  medium: `${TILES_ROOT}/${folder}/debris_m.png`,
  large: `${TILES_ROOT}/${folder}/debris_l.png`
});

export const THEMES: Record<Theme, ThemeProfile> = {
  CATACOMB:  { id: 'CATACOMB',  tiles: 'catacomb',  tint: 'rgba(255,150,60,.20)',  accent: '#60A0C8', particles: { kind: 'drip',  rate: 0.6 }, debris: DEBRIS('catacomb'),  audio: { bed: 'cave_drip',   theme: 'catacomb' },  lore: 'What the city forgot.' },
  PHARAONIC: { id: 'PHARAONIC', tiles: 'pharaonic', tint: 'rgba(255,200,90,.22)',  accent: '#D4AF37', particles: { kind: 'sand',  rate: 1.2 }, debris: DEBRIS('pharaonic'), audio: { bed: 'desert_wind', theme: 'pharaonic' }, lore: 'Where the dead kept their gods.' },
  GREEK:     { id: 'GREEK',     tiles: 'greek',     tint: 'rgba(150,200,255,.18)', accent: '#2E82BE', particles: { kind: 'motes', rate: 0.8 }, debris: DEBRIS('greek'),     audio: { bed: 'hall_echo',   theme: 'greek' },     lore: 'Marble remembers.' },
  LIBRARY:   { id: 'LIBRARY',   tiles: 'library',   tint: 'rgba(255,170,70,.24)',  accent: '#D9383A', particles: { kind: 'pages', rate: 0.7 }, debris: DEBRIS('library'),   audio: { bed: 'hush_paper',  theme: 'library' },   lore: 'Where knowledge fell.' }
};

export const THEME_LABELS: Record<Theme, { name: string; icon: string }> = {
  CATACOMB: { name: 'Catacomb', icon: '🕯️' },
  PHARAONIC: { name: 'Pharaonic', icon: '𓂀' },
  GREEK: { name: 'Greek', icon: '🏛️' },
  LIBRARY: { name: 'Library', icon: '📜' }
};

/** Unknown or missing theme from the server falls back to the default catacomb look. */
export function profileOf(theme: Theme | string | undefined | null): ThemeProfile {
  const key = (theme ?? 'CATACOMB').toString().toUpperCase() as Theme;
  return THEMES[key] ?? THEMES.CATACOMB;
}
