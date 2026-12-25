#!/usr/bin/env python3
"""Draws the Monogrid logo: docs/logo/*.svg and the app icon in res/drawable. Needs fontTools and Inter Display Bold.

The symbol is an M made of five notes, as they look on a step grid, in the colours of the app."""
import os, sys
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
FONT = sys.argv[1] if len(sys.argv) > 1 else '/usr/share/fonts/opentype/inter/InterDisplay-Bold.otf'
COLOURS = ['#8AB4F8', '#C9A0FF', '#FFD166', '#FF8FC8', '#7FD6B5']
NIGHT, INK, PAPER = '#13151C', '#13151C', '#F2F1F7'
# Column, first row and length in rows on a grid of five by four.
NOTES = [(0, 0, 4), (1, 0, 2), (2, 1, 2), (3, 0, 2), (4, 0, 4)]
CELL, GAP = 8.4, 2.2
WIDE, TALL = 5 * CELL + 4 * GAP, 4 * CELL + 3 * GAP


def note(x, y, w, h):
    r = w / 2
    return f'M{x:.2f},{y + r:.2f} a{r:.2f},{r:.2f} 0 0 1 {w:.2f},0 v{h - w:.2f} a{r:.2f},{r:.2f} 0 0 1 {-w:.2f},0 Z'


def symbol(ox, oy, k=1.0):
    s = (CELL + GAP) * k
    return [note(ox + c * s, oy + r * s, CELL * k, (n * CELL + (n - 1) * GAP) * k) for c, r, n in NOTES]


def shapes(paths, colours): return ''.join(f'<path fill="{c}" d="{p}"/>' for p, c in zip(paths, colours))


def word(text, x, base, size):
    """The name as outlines, so it looks the same without the font."""
    font = TTFont(FONT)
    glyphs, names, k = font.getGlyphSet(), font.getBestCmap(), size / font['head'].unitsPerEm
    out = []
    for ch in text:
        g = names[ord(ch)]
        pen = SVGPathPen(glyphs, lambda v: f'{v:.2f}'.rstrip('0').rstrip('.'))
        glyphs[g].draw(TransformPen(pen, (k, 0, 0, -k, x, base)))
        out.append(pen.getCommands())
        x += font['hmtx'][g][0] * k - size * 0.025
    return ' '.join(out), x


def svg(name, w, h, body):
    os.makedirs(f'{ROOT}/docs/logo', exist_ok=True)
    with open(f'{ROOT}/docs/logo/{name}.svg', 'w') as f:
        f.write(f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {w:g} {h:g}" width="{w:g}" height="{h:g}" role="img" aria-label="Monogrid"><title>Monogrid</title>{body}</svg>\n')


def vector(name, paths, colours):
    with open(f'{ROOT}/res/drawable/{name}.xml', 'w') as f:
        f.write('<?xml version="1.0" encoding="utf-8"?>\n<!-- Written by tools/logo.py -->\n<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
                '    android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n')
        for p, c in zip(paths, colours): f.write(f'    <path android:fillColor="{c}" android:pathData="{p}" />\n')
        f.write('</vector>\n')


k = 512 / 72
tile = symbol((512 - WIDE * k) / 2, (512 - TALL * k) / 2, k)
svg('icon', 512, 512, f'<rect width="512" height="512" rx="118" fill="{NIGHT}"/>' + shapes(tile, COLOURS))
k = 240 / WIDE
pad = 8
mark = symbol(pad, pad, k)
svg('symbol', 240 + 2 * pad, TALL * k + 2 * pad, shapes(mark, COLOURS))
for name, ink in (('black', '#000000'), ('white', '#FFFFFF')): svg('symbol-' + name, 240 + 2 * pad, TALL * k + 2 * pad, shapes(mark, [ink] * 5))
high = 120
k = high / TALL
text, end = word('Monogrid', pad + WIDE * k + 40, pad + high - 6, 150)
for name, ink in (('dark', PAPER), ('light', INK)):  # named after the page it stands on
    svg('logo-on-' + name, end + pad, high + 2 * pad + 32, f'<g transform="translate(0 6)">{shapes(symbol(pad, pad, k), COLOURS)}<path fill="{ink}" d="{text}"/></g>')
vector('icon', symbol((108 - WIDE) / 2, (108 - TALL) / 2), COLOURS)
vector('icon_mono', symbol((108 - WIDE) / 2, (108 - TALL) / 2), ['#FFFFFF'] * 5)
