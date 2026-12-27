// Runs the three approved ice track previews (design/ice/*.html) and writes each track's blocks as columns,
// so the game builds them block for block. Usage: node bake/ice.mjs (bake.mjs also runs it).
import { readFileSync, writeFileSync, mkdirSync } from 'node:fs';
import { deflateSync } from 'node:zlib';

const W = 384, D = 900, H = 320;
const out = new URL('../src/main/resources/data/landmark/ice/', import.meta.url);
mkdirSync(out, { recursive: true });
const PACKED = 21, BLUE = 117, ICE = 118, STONE = 3, SNOW = 6, WATER = 8;
// preview colour name -> material id (Materials.java)
const MATERIAL = { snow: SNOW, powder: SNOW, drift: SNOW, ice: ICE, packed: PACKED, blue: BLUE, stone: STONE, dark: 4,
  water: WATER, wood: 122, leaf: 123, black: 119, white: 120, red: 96, green: 121, plank: 17, lamp: 40 };

function run(file) {
  const html = readFileSync(new URL('../design/ice/' + file, import.meta.url), 'utf8').replace(/\r\n/g, '\n');
  let code = html.slice(html.indexOf('<script>') + 8, html.lastIndexOf('</script>'));
  const end = code.includes('const world=upload();') ? code.indexOf('const world=upload();') : code.indexOf('// ---------- upload ----------');
  if (end < 0) throw new Error('no end marker in ' + file);
  // snow drifts share their colour with white concrete in the preview
  code = code.slice(0, end).replace('drift:0xffffff', 'drift:0xfffffe');
  const hook = (from, extra) => { if (code.includes(from)) { code = code.replace(from, from + extra); return true; } return false; };
  if (!hook('function box(x,y,z,c,w=1,h=1,d=1){', '__box(x,y,z,c,w,h,d);')
      && !hook('x=Math.round(x);y=Math.round(y);z=Math.round(z);\n', '__box(x,y,z,c,w,h,d);')) throw new Error('no box in ' + file);
  if (!hook('function quad(a,b,c,d,color,l){', '__quad(a,b,color);')) throw new Error('no quad in ' + file);
  code += '\n;return {H, C};';

  const stub = new Proxy(function () {}, { get: (t, k) => k === Symbol.toPrimitive ? () => 1 : stub, apply: () => stub, construct: () => stub, set: () => true });
  const top = new Array(W * D), boxes = [];
  const __box = (x, y, z, c, w, h, d) => boxes.push([Math.round(x), Math.round(y), Math.round(z), c, Math.max(1, Math.round(w)), Math.max(1, Math.round(h)), Math.max(1, Math.round(d))]);
  // the first flat one-block face of a column, wound like a top face, is the ground's own top
  const __quad = (a, b, color) => {
    if (a[1] !== b[1] || b[0] !== a[0] || b[2] !== a[2] + 1) return;
    const x = a[0], z = a[2];
    if (x < 0 || z < 0 || x >= W || z >= D || !Number.isInteger(x) || !Number.isInteger(z)) return;
    (top[z * W + x] ||= []).push([a[1], color]);
  };
  const { H: ground, C } = new Function('__box', '__quad', 'document', 'window', 'devicePixelRatio', 'innerWidth', 'innerHeight',
    'addEventListener', 'performance', 'requestAnimationFrame', code)(__box, __quad, stub, stub, 1, 100, 100, () => {}, stub, () => {});

  const byColour = new Map();
  for (const [name, colour] of Object.entries(C)) if (name in MATERIAL && !byColour.has(colour)) byColour.set(colour, MATERIAL[name]);
  const unknown = new Set();
  const material = colour => byColour.get(colour) ?? (unknown.add(colour.toString(16)), PACKED);

  const grid = new Uint8Array(W * D * H);
  const surface = new Uint16Array(W * D);
  for (let z = 0; z < D; z++) for (let x = 0; x < W; x++) {
    const k = z * W + x, h = ground[k];
    const face = (top[k] || []).find(t => Math.abs(t[0] - h) < 1);
    if (!face) throw new Error(`no top at ${x},${z} in ${file}`);
    const m = material(face[1]), road = m === PACKED || m === BLUE || m === ICE || m === 119 || m === 120 || m === 96;
    const steep = [[1, 0], [-1, 0], [0, 1], [0, -1]].some(([dx, dz]) => {
      const X = x + dx, Z = z + dz;
      return X >= 0 && Z >= 0 && X < W && Z < D && h - ground[Z * W + X] >= 4;
    });
    for (let y = 0; y < h; y++) {
      let under = y >= h - 3 && !steep ? (road ? PACKED : SNOW) : STONE;
      if (y === h - 1) under = m;
      grid[k * H + y] = under;
    }
    surface[k] = h;
  }
  for (const [bx, by, bz, c, w, h, d] of boxes) {
    const m = material(c);
    for (let x = bx; x < bx + w; x++) for (let z = bz; z < bz + d; z++) for (let y = by; y < by + h; y++) {
      if (x >= 0 && z >= 0 && x < W && z < D && y >= 0 && y < H) grid[(z * W + x) * H + y] = m;
    }
  }

  const bytes = [];
  for (let k = 0; k < W * D; k++) {
    let high = H - 1;
    while (high >= 0 && !grid[k * H + high]) high--;
    const runs = [];
    for (let y = 0; y <= high;) {
      const m = grid[k * H + y];
      let n = 1;
      while (y + n <= high && n < 255 && grid[k * H + y + n] === m) n++;
      runs.push(m, n);
      y += n;
    }
    bytes.push(surface[k] & 255, surface[k] >> 8, runs.length / 2);
    for (const v of runs) bytes.push(v);
  }
  return { packed: deflateSync(Uint8Array.from(bytes), { level: 9 }), unknown };
}

for (const [id, file] of [['ice_roads', 'ice-roads.html'], ['spike_run', 'ice-roads-spikes.html'], ['big_drops', 'ice-roads-drops.html']]) {
  const { packed, unknown } = run(file);
  writeFileSync(new URL(id + '.bin', out), packed);
  console.log(id, (packed.length / 1024 | 0) + ' KiB', unknown.size ? 'unknown colours ' + [...unknown] : '');
}

writeFileSync(new URL('../src/main/resources/data/landmark/worldgen/biome/ice_roads.json', import.meta.url), JSON.stringify({
  // no precipitation: snow layers would settle on the blue ice of the road
  has_precipitation: false, temperature: -0.5, downfall: 0.4,
  effects: { sky_color: 8364543, fog_color: 12638463, water_color: 4020182, water_fog_color: 329011,
    grass_color: 8434839, foliage_color: 6332795 },
  spawners: {}, spawn_costs: {}, carvers: {}, features: [] }, null, 1));
