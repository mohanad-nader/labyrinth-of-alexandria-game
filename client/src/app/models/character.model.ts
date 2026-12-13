export interface CharacterAnimation {
  frames: string[];          // paths relative to the character folder, e.g. "frames/walk_down_0.png"
  fps: number;
  loop: boolean;
}

/** One folder + one manifest = one playable character (Part 17.3). Cosmetic only: never sent to the server. */
export interface CharacterManifest {
  id: string;
  name: string;
  author: string;
  /** short role label shown beside the hero name on the hero-select screen */
  role?: string;
  /** short lore blurb shown on the hero-select screen */
  description?: string;
  /** special ability description shown on the hero-select screen */
  ability?: string;
  /** optional CSS filter (e.g. hue-rotate) so several heroes can share one sprite set */
  tint?: string;
  /** optional animation name whose frame 0 is used for the hero-select portrait (defaults to 'idle_down') */
  portrait?: string;
  frameSize: [number, number];
  anchor: 'bottom-center';
  displayHeightTiles: number;
  animations: Record<string, CharacterAnimation>;
  fallbacks: Record<string, string>;
  /** optional [fx, fy] fractions of the frame where the animated lantern_flame sprite is drawn */
  lantern?: [number, number];
  /** optional idle fidget configuration */
  idle?: {
    main: string;
    fidgets: string[];
    mainLoopsBeforeFidget: [number, number];
    directional: Record<string, string>;
  };
  /** optional hit frame indices per animation */
  hitFrames?: Record<string, number>;
  /** optional tail-loop frame range per animation */
  loopTail?: Record<string, [number, number]>;
  /** optional special ability animation sequence */
  special?: {
    name: string;
    unlockAfterTurns?: number;
    sequence: string[];
    effectFrames?: Record<string, [string, number]>;
  };
  /** optional passive metadata */
  passive?: {
    name: string;
    trigger: string;
    effect: string;
    fx?: string;
  };
  /** optional prop animations (obstacles, ka decoys, teleport/insight FX) */
  props?: {
    frameSize: [number, number];
    anchor: 'bottom-center';
    animations: Record<string, CharacterAnimation>;
  };
}

export interface ResolvedAnimation {
  frames: string[];          // absolute asset URLs
  fps: number;
  loop: boolean;
  mirror: boolean;           // draw flipped horizontally (left <-> right reuse)
  resolvedName: string;      // which animation actually supplied the frames
}
