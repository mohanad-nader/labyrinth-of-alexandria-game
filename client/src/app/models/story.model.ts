export interface StoryCamera {
  from: [number, number, number];   // [panX, panY, zoom]
  to: [number, number, number];
}

export interface StoryPanel {
  id: string;
  ms: number;
  text: string[];
  layers: string[];
  camera?: StoryCamera;
  fx?: string[];                    // "shake:6", "rocks"
  sfx?: string;
  end?: boolean;
}

export interface StoryScript {
  id: string;
  version: number;
  panels: StoryPanel[];
  epilogue_after_first_win?: { text: string[] };
}
