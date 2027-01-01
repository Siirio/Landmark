"""Writes the approved preview, block for block, to the file the mod builds the End from.
Run: python design/end/export.py"""
import collections, io, math, os, struct, zlib

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '../../src/main/resources/data/landmark/end_arena.bin')
source = open(os.path.join(HERE, 'end_preview.py'), encoding='utf-8').read()
source = source[:source.index('def pack(k):')]
g = {'__name__': 'preview'}
exec(compile(source, 'end_preview', 'exec'), g)

HALF = 112
data = io.BytesIO()
def put(fmt, *v): data.write(struct.pack('>' + fmt, *v))

# island columns: runs of the arena scene's own voxel materials
for x in range(-HALF, HALF):
    for z in range(-HALF, HALF):
        runs = [r for r in g['G'].get((x, z), []) if r[1] > r[0]]
        put('B', len(runs))
        for y0, y1, m in runs:
            put('HHB', y0, y1, m)

# towers: the preview draws them one after another, each closed by its crystal block
PINK, DEAD, OBS, PALE = (236, 120, 222), g['DEAD'], g['OBS'], (120, 100, 165)
towers, cells = [], {}
for x, y, z, sx, h, c, f in g['boxes']['after']:
    if f != 1 and c != (236, 120, 222):
        continue
    for yy in range(y, y + h):
        if c == PINK:
            towers.append((cells, (x, yy, z)))
            cells = {}
        elif c == DEAD:
            cells[x, yy, z] = 0
        else:
            cells[x, yy, z] = round(5 * (c[0] - OBS[0]) / (PALE[0] - OBS[0]))
assert len(towers) == 10
put('B', len(towers))
for cells, (x, y, z) in towers:
    cells.pop((x, y, z), None)
    cells[x, y - 1, z] = 6  # bedrock under the crystal
    xs = [p[0] for p in cells]
    zs = [p[2] for p in cells]
    cx, cz = (min(xs) + max(xs)) // 2, (min(zs) + max(zs)) // 2
    reach = max(max(abs(p[0] - cx), abs(p[2] - cz)) for p in cells)
    assert reach <= 16, reach  # a feature may only write one chunk around its own
    put('hhhhhh', cx, cz, x, y, z, reach)
    put('I', len(cells))
    for (px, py, pz), level in sorted(cells.items()):
        put('hhhB', px, py, pz, level)

# the centre, relative to the first free block above the ground at 0,0
base, BED, BED2, PORTAL = g['base'], g['BED'], g['BED2'], g['PORTAL']
KIND = {BED: 0, BED2: 1, PORTAL: 2}
centre, egg = {}, None
for x, y, z, sx, h, c, f in g['boxes']['root']:
    for yy in range(y, y + h):
        if c == g['EGG']:
            egg = (x, yy - base, z)
        elif c in KIND:
            centre[x, yy - base, z] = KIND[c]
put('I', len(centre))
for (x, y, z), kind in sorted(centre.items()):
    put('bbbB', x, y, z, kind)
put('bbb', *egg)
open(OUT, 'wb').write(zlib.compress(data.getvalue(), 9))
print('base', base, 'egg', egg, 'centre', len(centre), 'towers', [len(t[0]) for t in towers], os.path.getsize(OUT))
