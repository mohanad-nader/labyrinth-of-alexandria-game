/**
 * Named cutscene layers (Part 17.2). Each layer is a small pure function that draws onto the panel canvas.
 * intro.json refers to them by name; a Karma spec fails if a panel names a layer that is not in LAYERS.
 */
export interface LayerCtx {
  ctx: CanvasRenderingContext2D;
  w: number;
  h: number;
  t: number;                           // 0..1 progress through the panel
  time: number;                        // ms since the panel started
  img: Record<string, HTMLImageElement | undefined>;
  reduced: boolean;
}
export type LayerFn = (c: LayerCtx) => void;

const rnd = (seed: number) => { const x = Math.sin(seed * 127.1) * 43758.5453; return x - Math.floor(x); };

function skylinePath(c: LayerCtx, base: number, scale: number): void {
  const { ctx, w } = c;
  ctx.beginPath();
  ctx.moveTo(0, c.h);
  ctx.lineTo(0, base);
  for (let x = 0; x <= w; x += 24) {
    const b = 20 + rnd(x) * 60 * scale;
    ctx.lineTo(x, base - b);
    ctx.lineTo(x + 24, base - b);
  }
  ctx.lineTo(w, c.h);
  ctx.closePath();
}

export const LAYERS: Record<string, LayerFn> = {
  sky_night: ({ ctx, w, h, time }) => {
    const g = ctx.createLinearGradient(0, 0, 0, h);
    g.addColorStop(0, '#05060f'); g.addColorStop(0.6, '#141a35'); g.addColorStop(1, '#2a2040');
    ctx.fillStyle = g; ctx.fillRect(0, 0, w, h);
    for (let i = 0; i < 90; i++) {
      const tw = 0.5 + 0.5 * Math.sin(time / 500 + i);
      ctx.fillStyle = `rgba(255,248,220,${0.25 + 0.5 * tw * rnd(i + 3)})`;
      ctx.fillRect(rnd(i) * w, rnd(i + 90) * h * 0.65, 1.6, 1.6);
    }
  },
  skyline_silhouette: (c) => {
    const { ctx, w, h } = c;
    ctx.fillStyle = '#0a0812';
    skylinePath(c, h * 0.82, 1.4);
    ctx.fill();
    // the Pharos: a tall tiered tower
    const px = w * 0.78;
    ctx.fillRect(px - 16, h * 0.28, 32, h * 0.6);
    ctx.fillRect(px - 24, h * 0.5, 48, h * 0.4);
    ctx.fillRect(px - 10, h * 0.2, 20, h * 0.1);
    // the Library: a columned hall
    const lx = w * 0.22;
    ctx.fillRect(lx - 90, h * 0.62, 180, h * 0.3);
    for (let i = 0; i < 7; i++) ctx.fillRect(lx - 84 + i * 28, h * 0.54, 10, h * 0.1);
    ctx.beginPath(); ctx.moveTo(lx - 100, h * 0.55); ctx.lineTo(lx, h * 0.45); ctx.lineTo(lx + 100, h * 0.55); ctx.closePath(); ctx.fill();
  },
  pharos_beam: ({ ctx, w, h, time, reduced }) => {
    const px = w * 0.78, py = h * 0.22;
    const a = reduced ? -0.3 : Math.sin(time / 1800) * 0.9 - 0.2;
    ctx.save();
    ctx.translate(px, py);
    ctx.rotate(a);
    const g = ctx.createLinearGradient(0, 0, -w * 0.9, 0);
    g.addColorStop(0, 'rgba(255,240,170,0.55)'); g.addColorStop(1, 'rgba(255,240,170,0)');
    ctx.fillStyle = g;
    ctx.beginPath(); ctx.moveTo(0, -4); ctx.lineTo(-w * 0.9, -90); ctx.lineTo(-w * 0.9, 90); ctx.lineTo(0, 4); ctx.closePath(); ctx.fill();
    ctx.restore();
    ctx.fillStyle = '#fff3b0'; ctx.beginPath(); ctx.arc(px, py, 7, 0, Math.PI * 2); ctx.fill();
  },
  library_glow: ({ ctx, w, h, time }) => {
    const lx = w * 0.22, ly = h * 0.7;
    const g = ctx.createRadialGradient(lx, ly, 10, lx, ly, 260);
    g.addColorStop(0, `rgba(255,190,90,${0.45 + 0.06 * Math.sin(time / 300)})`); g.addColorStop(1, 'rgba(255,190,90,0)');
    ctx.globalCompositeOperation = 'lighter'; ctx.fillStyle = g; ctx.fillRect(0, 0, w, h); ctx.globalCompositeOperation = 'source-over';
    ctx.fillStyle = 'rgba(255,214,120,0.9)';
    for (let i = 0; i < 12; i++) ctx.fillRect(lx - 80 + (i % 6) * 28 + 6, h * 0.66 + Math.floor(i / 6) * 22, 6, 10);   // a thousand lamps (a dozen are enough)
  },
  cracks: ({ ctx, w, h, t }) => {
    ctx.strokeStyle = 'rgba(0,0,0,0.9)'; ctx.lineWidth = 3;
    for (let k = 0; k < 7; k++) {
      let x = w * (0.1 + 0.8 * rnd(k + 5)), y = h * 0.85;
      ctx.beginPath(); ctx.moveTo(x, y);
      const steps = Math.floor(14 * Math.min(1, t * 1.6));
      for (let s = 0; s < steps; s++) { x += (rnd(k * 31 + s) - 0.5) * 60; y -= 18 + rnd(k + s) * 22; ctx.lineTo(x, y); }
      ctx.stroke();
    }
  },
  strata_pharaonic: (c) => strata(c, 0, '#8a6a3c', 'tile_pharaonic'),
  strata_greek:     (c) => strata(c, 1, '#c9ccd6', 'tile_greek'),
  strata_library:   (c) => strata(c, 2, '#5b3a22', 'tile_library'),
  portal_swirl: ({ ctx, w, h, time, reduced }) => {
    ctx.fillStyle = '#0d0714'; ctx.fillRect(0, 0, w, h);
    for (const [px, py, r] of [[w * 0.3, h * 0.5, 120], [w * 0.7, h * 0.46, 90]] as [number, number, number][]) {
      for (let arm = 0; arm < 3; arm++) {
        ctx.strokeStyle = arm % 2 ? '#d59bf6' : '#8e44ad'; ctx.lineWidth = 6; ctx.beginPath();
        for (let k = 0; k < 70; k++) {
          const a = (reduced ? 0 : time / 700) + arm * 2.094 + k * 0.12, rr = 4 + k * (r / 70);
          const x = px + Math.cos(a) * rr, y = py + Math.sin(a) * rr;
          k ? ctx.lineTo(x, y) : ctx.moveTo(x, y);
        }
        ctx.stroke();
      }
      ctx.fillStyle = '#fff'; ctx.beginPath(); ctx.arc(px, py, 6, 0, Math.PI * 2); ctx.fill();
    }
  },
  sentinel_eyes: ({ ctx, w, h, time }) => {
    for (let i = 0; i < 6; i++) {
      const blink = Math.sin(time / 600 + i * 2) > -0.85 ? 1 : 0.1;
      const x = w * (0.08 + 0.84 * rnd(i + 11)), y = h * (0.15 + 0.7 * rnd(i + 23));
      ctx.fillStyle = `rgba(255,60,60,${0.9 * blink})`;
      ctx.beginPath(); ctx.ellipse(x - 9, y, 5, 2.4, 0.2, 0, Math.PI * 2); ctx.ellipse(x + 9, y, 5, 2.4, -0.2, 0, Math.PI * 2); ctx.fill();
    }
  },
  rope_descent: ({ ctx, w, h, t }) => {
    ctx.fillStyle = '#0a0812'; ctx.fillRect(0, 0, w, h);
    ctx.fillStyle = '#1a1424'; ctx.fillRect(w * 0.4, 0, w * 0.2, h);
    ctx.strokeStyle = '#b79c6a'; ctx.lineWidth = 4;
    ctx.beginPath(); ctx.moveTo(w / 2, 0); ctx.lineTo(w / 2, h * (0.2 + 0.5 * t)); ctx.stroke();
  },
  hero_lantern: ({ ctx, w, h, t, img, time }) => {
    const y = h * (0.2 + 0.5 * t) + 6, x = w / 2;
    const g = ctx.createRadialGradient(x + 12, y + 70, 4, x + 12, y + 70, 190);
    g.addColorStop(0, 'rgba(255,190,100,0.55)'); g.addColorStop(1, 'rgba(255,190,100,0)');
    ctx.globalCompositeOperation = 'lighter'; ctx.fillStyle = g; ctx.fillRect(0, 0, w, h); ctx.globalCompositeOperation = 'source-over';
    const hero = img['hero'];
    if (hero?.complete && hero.naturalWidth) {
      const hh = 150, ww = hh * (hero.naturalWidth / hero.naturalHeight);
      ctx.drawImage(hero, x - ww / 2, y, ww, hh);
    } else {
      ctx.fillStyle = '#2E82BE'; ctx.fillRect(x - 12, y + 30, 24, 50);
    }
    void time;
  },
  compass_needle: ({ ctx, w, h, time }) => {
    ctx.fillStyle = '#0a0812'; ctx.fillRect(0, 0, w, h);
    const cx = w / 2, cy = h * 0.55;
    ctx.strokeStyle = '#d4af37'; ctx.lineWidth = 5; ctx.beginPath(); ctx.arc(cx, cy, 90, 0, Math.PI * 2); ctx.stroke();
    ctx.save(); ctx.translate(cx, cy); ctx.rotate(-0.8 + Math.sin(time / 90) * 0.04);     // the needle trembles toward the exit
    ctx.fillStyle = '#f3cf6a'; ctx.beginPath(); ctx.moveTo(0, -78); ctx.lineTo(10, 0); ctx.lineTo(-10, 0); ctx.closePath(); ctx.fill();
    ctx.restore();
    ctx.fillStyle = '#d4af37'; ctx.beginPath(); ctx.arc(cx, cy, 7, 0, Math.PI * 2); ctx.fill();
  },
  exit_light: ({ ctx, w, h, t }) => {
    const g = ctx.createRadialGradient(w * 0.82, h * 0.2, 4, w * 0.82, h * 0.2, 80 + 380 * t);
    g.addColorStop(0, 'rgba(255,250,220,0.95)'); g.addColorStop(1, 'rgba(255,250,220,0)');
    ctx.globalCompositeOperation = 'lighter'; ctx.fillStyle = g; ctx.fillRect(0, 0, w, h); ctx.globalCompositeOperation = 'source-over';
  }
};

/** Layered earth bands: Pharaonic, Greek and Library layers stacked like pages. */
function strata(c: LayerCtx, band: number, color: string, imgKey: string): void {
  const { ctx, w, h } = c;
  const bh = h / 3;
  const y = band * bh;
  ctx.fillStyle = color; ctx.fillRect(0, y, w, bh);
  const tile = c.img[imgKey];
  if (tile?.complete && tile.naturalWidth) {
    for (let x = 0; x < w; x += 64) for (let ty = y; ty < y + bh; ty += 64) ctx.drawImage(tile, x, ty, 64, 64);
  }
  const g = ctx.createLinearGradient(0, y, 0, y + bh);
  g.addColorStop(0, 'rgba(0,0,0,0.35)'); g.addColorStop(0.15, 'rgba(0,0,0,0)'); g.addColorStop(1, 'rgba(0,0,0,0.5)');
  ctx.fillStyle = g; ctx.fillRect(0, y, w, bh);
}

export const LAYER_NAMES: readonly string[] = Object.keys(LAYERS);
