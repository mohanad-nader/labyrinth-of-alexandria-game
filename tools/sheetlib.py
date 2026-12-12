"""Shared helpers: background keying + grid slicing for generated sprite sheets."""
from collections import deque
import numpy as np
from PIL import Image

def key_background(img: Image.Image, tol: int = 30) -> Image.Image:
    """If the sheet is fully opaque, remove the flat background (colour of pixel 0,0) by flood fill from the border.
    Soft glow edges get partial alpha. Sheets that already have transparency are returned unchanged."""
    img = img.convert('RGBA'); a = np.array(img)
    if a[..., 3].min() < 250:
        return img
    src = a[..., :3].astype(int); bg = src[0, 0]; H, W, _ = src.shape
    d = np.abs(src - bg).sum(-1); low = d <= tol
    out = np.zeros((H, W), bool); q = deque()
    for x in range(W):
        for y in (0, H - 1):
            if low[y, x] and not out[y, x]: out[y, x] = True; q.append((y, x))
    for y in range(H):
        for x in (0, W - 1):
            if low[y, x] and not out[y, x]: out[y, x] = True; q.append((y, x))
    while q:
        y, x = q.popleft()
        for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            ny, nx = y + dy, x + dx
            if 0 <= ny < H and 0 <= nx < W and low[ny, nx] and not out[ny, nx]:
                out[ny, nx] = True; q.append((ny, nx))
    alpha = np.ones((H, W)); alpha[out] = np.clip((d[out] - 6) / (tol - 6), 0, 1)
    rgb = src.astype(float); m = out & (alpha > 0) & (alpha < 1)
    for c in range(3):
        rgb[..., c][m] = np.clip((src[..., c][m] - bg[c] * (1 - alpha[m])) / alpha[m], 0, 255)
    return Image.fromarray(np.dstack([rgb, alpha * 255]).astype(np.uint8), 'RGBA')

def cells(img: Image.Image, cols: int, rows: int):
    """Yield (row, col, cell_image) for an evenly divided grid."""
    cw, ch = img.width / cols, img.height / rows
    for r in range(rows):
        for c in range(cols):
            yield r, c, img.crop((round(c * cw), round(r * ch), round((c + 1) * cw), round((r + 1) * ch)))

def fit(cell: Image.Image, size, nearest=False) -> Image.Image:
    if cell.size == tuple(size): return cell
    return cell.resize(tuple(size), Image.NEAREST if nearest else Image.LANCZOS)
