"""The twelve standing stones: writes data/landmark/stones.bin and a picture of them (python design/stones.py)."""
import math, random, struct, zlib, pathlib
from PIL import Image, ImageDraw

CALCITE, DIORITE, ANDESITE, POLISHED = 22, 80, 4, 99
# stairs: facing east, south, west, north; +4 upside down. Slabs: bottom only.
DIORITE_STAIRS, ANDESITE_STAIRS, DIORITE_SLAB = 100, 108, 116
FACE = [(1, 0), (0, 1), (-1, 0), (0, -1)]
ROOT = pathlib.Path(__file__).resolve().parents[1]


def streak(r):
    """One column's material by height: long vertical runs, mostly white, as the reference shades its faces."""
    runs, y = {}, -2
    while y < 24:
        m = r.choices([CALCITE, DIORITE, ANDESITE], [70, 22, 8])[0]
        for _ in range(r.randint(3, 8)):
            runs[y] = m
            y += 1
    return runs


def finish(voxels, tops, r):
    """Steps the tops: a stair or slab leans on every taller neighbour, so each blade ends in a slope."""
    for (x, z), h in tops.items():
        higher = [f for f, (dx, dz) in enumerate(FACE) if tops.get((x + dx, z + dz), 0) > h + 0]
        if not higher or r.random() > .8:
            continue
        f = max(higher, key=lambda f: tops[(x + FACE[f][0], z + FACE[f][1])])
        stairs = ANDESITE_STAIRS if voxels.get((x, h - 1, z)) == ANDESITE else DIORITE_STAIRS
        voxels[(x, h, z)] = stairs + f
    for (x, z), h in tops.items():
        lower = sum(tops.get((x + dx, z + dz), 0) < h - 1 for dx, dz in FACE)
        if lower >= 3 and (x, h, z) not in voxels:
            voxels[(x, h, z)] = DIORITE_SLAB


def fill(tops, r):
    voxels = {}
    for (x, z), h in tops.items():
        colour = streak(r)
        for y in range(-2, h):
            voxels[(x, y, z)] = colour[y]
    return voxels


def rubble(tops, reach, count, r):
    """Low broken pieces leaning round the foot."""
    edge = [(x + dx, z + dz) for x, z in tops for dx, dz in FACE if (x + dx, z + dz) not in tops]
    for x, z in r.sample(edge, min(count, len(edge))):
        if abs(x) <= reach and abs(z) <= reach:
            tops[(x, z)] = r.choice([1, 1, 2, 3])


def slab(height, half, thick, hole, skew=0.0, tilt=0):
    """
    A pierced slab with a clear outline: straight sides, a rounded crown sloping by skew, a round window ringed in
    dressed stone and a step at each side of the foot. A few stand tipped by tilt degrees, their foot in the ground.
    """
    r = random.Random(height * 31 + half)
    zs = range(-(thick // 2), thick - thick // 2)
    top = lambda x: int(round(height - (abs(x) / (half + .5)) ** 3 * height * .2 + min(0, x * skew)))
    colours = {x: (DIORITE if r.random() < .12 else CALCITE) for x in range(-half, half + 1)}
    stone = {(x, y, z): colours[x] for x in colours for y in range(-4, top(x)) for z in zs}
    cy = height * .62
    for (x, y, z) in list(stone):
        d = math.hypot(x, y + .5 - cy)
        if d <= hole:
            del stone[(x, y, z)]
        elif d <= hole + 1.2 and y >= 0:
            stone[(x, y, z)] = POLISHED
    for side in (-1, 1):
        for y in range(-4, max(2, height // 6)):
            for z in zs:
                stone[(side * (half + 1), y, z)] = DIORITE
    voxels = stone
    if tilt:
        # every block looks up where it was in the upright stone, so tipping leaves no gaps
        cos, sin, voxels = math.cos(math.radians(tilt)), math.sin(math.radians(tilt)), {}
        for y in range(-3, height + 6):
            for x in range(-16, 17):
                u, v = int(round(x * cos - (y + .5) * sin)), int(round(x * sin + (y + .5) * cos - .5))
                for z in zs:
                    if (u, v, z) in stone:
                        voxels[(x, y, z)] = stone[(u, v, z)]
    # a stair on each step of the crown, rising to the taller neighbour
    tops = {}
    for (x, y, z) in voxels:
        tops[(x, z)] = max(tops.get((x, z), 0), y + 1)
    for (x, z), h in tops.items():
        for f in (0, 2):
            if tops.get((x + FACE[f][0], z), 0) > h > 0:
                voxels[(x, h, z)] = DIORITE_STAIRS + f
                break
    return voxels


# height, half width, thickness, window, crown slope, tilt: two of the twelve are tipped
STONES = [slab(*a) for a in (
    (8, 3, 1, 1.2), (10, 3, 2, 1.6, .5), (11, 3, 2, 1.8, -.3), (13, 3, 2, 2.0, 0, 15),
    (13, 4, 2, 2.3), (15, 4, 2, 2.5, -.5), (16, 4, 2, 2.6, .3), (18, 4, 3, 2.9),
    (19, 5, 3, 3.1, .4), (20, 4, 2, 2.8, 0, -13), (21, 5, 3, 3.4, -.4), (23, 5, 3, 3.7))]


def write():
    out = bytearray([len(STONES)])
    for voxels in STONES:
        out += struct.pack('>H', len(voxels))
        for (x, y, z), m in sorted(voxels.items(), key=lambda v: v[0][1]):
            out += struct.pack('>bbbB', x, y, z, m)
    (ROOT / 'src/main/resources/data/landmark/stones.bin').write_bytes(zlib.compress(bytes(out), 9))


def halves(m):
    """Which of the eight half-cubes (dx, dy, dz) a material fills."""
    every = [(i, j, k) for i in range(2) for j in range(2) for k in range(2)]
    if m == DIORITE_SLAB:
        return [c for c in every if c[1] == 0]
    if 100 <= m < 116:
        dx, dz = FACE[(m - 100) % 4]
        full = 1 if (m - 100) % 8 >= 4 else 0
        return [c for c in every if c[1] == full or (dx and c[0] == (dx > 0)) or (dz and c[2] == (dz > 0))]
    return every


def colour(m):
    if m in (ANDESITE,) or 108 <= m < 116:
        return (135, 136, 137)
    if m == POLISHED:
        return (196, 197, 200)
    if m == CALCITE:
        return (226, 227, 222)
    return (188, 188, 190)


def picture(path):
    W, H, S = 440, 440, 9
    img = Image.new('RGB', (W * 4, H * 3), (94, 97, 102))
    d = ImageDraw.Draw(img)
    for n, voxels in enumerate(STONES):
        ox, oy = n % 4 * W + W // 2, n // 4 * H + H - 120
        cubes = {}
        for (x, y, z), m in voxels.items():
            if y >= 0:
                for i, j, k in halves(m):
                    cubes[(2 * x + i, 2 * y + j, 2 * z + k)] = colour(m)
        for x in range(-24, 25):
            for z in range(-20, 21):
                cubes.setdefault((x, -1, z), (106, 150, 72))
        h = S / 2
        for (x, y, z) in sorted(cubes, key=lambda c: (c[0] + c[2] + c[1], c[1])):
            c = cubes[(x, y, z)]
            px, py = ox + (x - z) * h, oy + (x + z) * h / 2 - y * h
            top = [(px, py - h), (px + h, py - h / 2), (px, py), (px - h, py - h / 2)]
            left = [(px - h, py - h / 2), (px, py), (px, py + h), (px - h, py + h / 2)]
            right = [(px, py), (px + h, py - h / 2), (px + h, py + h / 2), (px, py + h)]
            for face, shade, side in ((top, 1.0, (0, 1, 0)), (left, .78, (0, 0, 1)), (right, .6, (1, 0, 0))):
                if (x + side[0], y + side[1], z + side[2]) not in cubes:
                    d.polygon(face, fill=tuple(int(v * shade) for v in c))
        d.text((n % 4 * W + 10, n // 4 * H + 8), str(n + 1), fill='white')
    img.save(path)


write()
picture(ROOT.parents[1] / 'build/worldgen-preview/stones-12.png')
print([len(v) for v in STONES])
print("reach", max(max(abs(x), abs(z)) for v in STONES for x, y, z in v))
