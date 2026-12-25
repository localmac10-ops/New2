#!/usr/bin/env python3
"""Turn Natural Earth 110m admin-0 GeoJSON (public domain) into the app's map asset.

Usage: python3 tools/content/geo.py ne_110m_admin_0_countries.geojson

Output: app/src/main/assets/geo/world.json
  {"w": W, "h": H, "countries": [{"c": "IN", "p": [[x0, y0, x1, y1, ...], ...]}]}
Equirectangular, lat 84..-58 (Antarctica dropped), integer coords, Douglas-Peucker simplified.
Source: https://github.com/nvkelso/natural-earth-vector (public domain).
"""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "app/src/main/assets/geo/world.json"
SCALE = 5            # units per degree
TOP, BOTTOM = 84.0, -58.0
TOLERANCE = 0.6      # in output units
MIN_RING_POINTS = 4


def project(lon, lat):
    return round((lon + 180.0) * SCALE), round((TOP - lat) * SCALE)


def _perp(p, a, b):
    (x, y), (x1, y1), (x2, y2) = p, a, b
    dx, dy = x2 - x1, y2 - y1
    if dx == 0 and dy == 0:
        return ((x - x1) ** 2 + (y - y1) ** 2) ** 0.5
    return abs(dy * x - dx * y + x2 * y1 - y2 * x1) / (dx * dx + dy * dy) ** 0.5


def simplify(pts, tol):
    if len(pts) < 3:
        return pts
    keep = [False] * len(pts)
    keep[0] = keep[-1] = True
    stack = [(0, len(pts) - 1)]
    while stack:
        s, e = stack.pop()
        best, idx = 0.0, -1
        for i in range(s + 1, e):
            d = _perp(pts[i], pts[s], pts[e])
            if d > best:
                best, idx = d, i
        if best > tol and idx > 0:
            keep[idx] = True
            stack += [(s, idx), (idx, e)]
    return [p for p, k in zip(pts, keep) if k]


def ring(coords):
    pts = []
    for lon, lat in coords:
        p = project(lon, max(BOTTOM, min(TOP, lat)))
        if not pts or pts[-1] != p:
            pts.append(p)
    pts = simplify(pts, TOLERANCE)
    if len(pts) < MIN_RING_POINTS:
        return None
    return [v for p in pts for v in p]


def code_of(props):
    for k in ("ISO_A2_EH", "ISO_A2"):
        v = props.get(k)
        if v and v != "-99":
            return v
    return None


def main(src):
    data = json.loads(Path(src).read_text(encoding="utf-8"))
    out = []
    for f in data["features"]:
        props = f["properties"]
        code = code_of(props)
        if not code or code == "AQ":
            continue
        g = f["geometry"]
        polys = g["coordinates"] if g["type"] == "MultiPolygon" else [g["coordinates"]]
        rings = [r for poly in polys if (r := ring(poly[0]))]  # outer rings only; holes are invisible at this scale
        if rings:
            out.append({"c": code, "p": rings})
    out.sort(key=lambda x: x["c"])
    doc = {"w": round(360 * SCALE), "h": round((TOP - BOTTOM) * SCALE), "countries": out}
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(json.dumps(doc, separators=(",", ":")), encoding="utf-8")
    print(f"{len(out)} countries, {OUT.stat().st_size // 1024} KiB -> {OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    main(sys.argv[1])
