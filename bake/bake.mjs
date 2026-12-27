// Runs the approved preview generator (design/index.html) and writes each accepted scene as
// run-length columns. The mod only reads these files, so the world looks like the preview.
// Usage: node bake/bake.mjs   (from Mods/Landmark)
import { readFileSync, writeFileSync, mkdirSync, rmSync } from 'node:fs';
import { deflateSync } from 'node:zlib';
import { plants } from './plants.mjs';

const html = readFileSync(new URL('../design/index.html', import.meta.url), 'utf8').replace(/\r\n/g, '\n');
const start = html.indexOf('<script type="module">') + '<script type="module">'.length;
let code = html.slice(start, html.indexOf('const cv=document.createElement'));
// Plants are placed by the mod itself, so the preview's baked trees and chorus are switched off.
code = code.replace('const chorusOn=(n,from)=>{', 'const chorusOn=()=>{};const chorusOnPreview=(n,from)=>{');

const out = new URL('../src/main/resources/data/landmark/scenes/', import.meta.url);
rmSync(out, { recursive: true, force: true });
mkdirSync(out, { recursive: true });

const biomeOut = new URL('../src/main/resources/data/landmark/worldgen/biome/', import.meta.url);
rmSync(biomeOut, { recursive: true, force: true });
mkdirSync(biomeOut, { recursive: true });

code = plants(code);

const run = new Function('writeFileSync', 'deflateSync', 'out', 'biomeOut', 'readFileDesign', code + `
const P0={h:1,t:1,a:1,w:1},index={overworld:[],cave:[],nether:[],end:[],biomes:{}};
let P=P0,total=0;const anchors={};
// settings the user chose in the preview for single landforms: seeds, height, ruggedness, amount, thickness
const CHOSEN={'Oasis desert':{seeds:[10],P:{h:.4,t:2,a:.6,w:1.2}}};
// A look that changes the rock changes it as one family in beds; colour-by-colour stand-ins mixed unrelated blocks.
// Other looks keep the preview's own rock.
const FAMILY={Badlands:strataR,Desert:strataS},STONE=new Set([3,4,5,9,10,11,12,13,14,22,23,28,29,30,31,32,68,80,90]);
const rgb=c=>[c>>16&255,c>>8&255,c&255];
const mob=(type,weight,minCount,maxCount)=>({type:'minecraft:'+type,weight,minCount,maxCount});
// Landforms that keep the preview's colours but are a different kind of place: climate, weather and mobs.
const HOSTILE=[mob('spider',100,4,4),mob('zombie',95,4,4),mob('skeleton',100,4,4),mob('creeper',100,4,4),mob('enderman',10,1,4),mob('witch',5,1,1)];
const without=(...types)=>HOSTILE.filter(m=>!types.includes(m.type.slice(10)));
const THEMES={
  red_canyon:{rain:false,temperature:2,creature:[],monster:HOSTILE,
    places:['103_amphitheatre_of_spires','106_flatiron_blades','108_ring_mountains','109_branching_canyons','capstone_desert','deep_meanders']},
  sand_desert:{rain:false,temperature:2,creature:[mob('rabbit',4,2,3)],monster:[...without('zombie'),mob('husk',80,4,4),mob('zombie',19,4,4)],
    places:['oasis_desert','126_striped_fins','whale_bone_coast']},
  volcanic:{rain:false,temperature:1.5,creature:[],monster:HOSTILE,places:['basalt_staircase']},
  mineral_terraces:{rain:true,temperature:.8,foliage:0xD9A83A,creature:[mob('rabbit',4,2,3),mob('sheep',2,2,4),mob('donkey',1,1,2)],monster:HOSTILE,places:['terrace_pools']},
  // its golden trees are vanilla oak leaves, coloured by the biome
  golden_grove:{rain:true,temperature:.8,foliage:0xD9A83A,creature:[mob('sheep',12,4,4),mob('cow',8,4,4)],monster:HOSTILE,places:['broken_crown','golden_sentinel']},
};
const themeOf=id=>Object.keys(THEMES).find(k=>THEMES[k].places.includes(id.replace(/_\\d+$/,'')));
const biomes=new Set();
// A biome per landmark, so that maps name the place; the theme still decides its climate, mobs and colours.
function addBiome(name,theme,landmark){
  const slug=landmark.replace(/_\\d+$/,'').replace(/^(\\d+_|saved_)/,'');
  if(biomes.has(slug))return slug;biomes.add(slug);
  // preview colours are what is seen; the game multiplies grey textures, so the tints are lifted
  const lift=(c,k)=>{const[r,g,b]=rgb(c),f=v=>Math.min(255,v*k|0);return f(r)<<16|f(g)<<8|f(b)};
  const sky=SKY.map(v=>v*255|0),skyInt=sky[0]<<16|sky[1]<<8|sky[2];
  const t=THEMES[theme]||{rain:name!=='Desert'&&name!=='Badlands',temperature:name==='Desert'||name==='Badlands'?2:.8,
    creature:[mob('sheep',12,4,4),mob('pig',10,4,4),mob('chicken',10,4,4),mob('cow',8,4,4)],monster:HOSTILE};
  writeFileSync(new URL(slug+'.json',biomeOut),JSON.stringify({
    has_precipitation:t.rain,temperature:t.temperature,downfall:.4,
    effects:{sky_color:skyInt,fog_color:lift(skyInt,1.2),water_color:lift(COL[8],1.15),water_fog_color:COL[8],
      grass_color:lift(COL[1],1.35),foliage_color:t.foliage??lift(COL[19],1.35)},
    spawners:{creature:t.creature,monster:t.monster,ambient:[mob('bat',10,8,8)]},
    spawn_costs:{},carvers:{},features:[[],[],[],[],[],[],[],[],[],['landmark:forest']]},null,1));
  return slug;
}
// The preview mixes rock noisily, which reads as block litter in game: a block with few of its own kind around
// takes the commonest rock of its neighbourhood. Layers one block thick keep nine of their own and survive.
const ROCKY=new Uint8Array(128);
for(const i of [3,4,5,6,7,9,10,11,12,13,14,15,20,21,22,23,24,25,26,27,28,29,30,31,32,45,46,47,48,49,50,55,56,63,64,65,66,67,68,69,90])ROCKY[i]=1;
// Soil only shows where it is covered: dirt bare on a cliff face takes the rock under it in its own column.
function bareSoil(){
  const open=i=>!grid[i]||grid[i]===M.water;
  for(let z=1;z<N-1;z++)for(let x=1;x<N-1;x++){let under=0;
    for(let y=0;y<H;y++){const i=idx(x,y,z),m=grid[i];
      if(STONE.has(m))under=m;
      else if(m===M.dirt&&under&&(open(idx(x+1,y,z))||open(idx(x-1,y,z))||open(idx(x,y,z+1))||open(idx(x,y,z-1))))grid[i]=under}}
}
const near=[],count=new Int32Array(128);
for(let x=-1;x<=1;x++)for(let y=-1;y<=1;y++)for(let z=-1;z<=1;z++)near.push(idx(x,y,z)-idx(0,0,0));
function despeckle(){
  for(let pass=0;pass<2;pass++){
    const from=grid.slice();
    for(let x=1;x<N-1;x++)for(let y=1;y<H-1;y++)for(let z=1;z<N-1;z++){
      const i=idx(x,y,z),m=from[i];
      if(!ROCKY[m])continue;
      let own=0;for(const d of near)if(from[i+d]===m)own++;
      if(own>=9)continue;
      count.fill(0);let best=m,most=own;
      for(const d of near){const n=from[i+d];if(ROCKY[n]&&++count[n]>most){most=count[n];best=n}}
      grid[i]=best;
    }
  }
}
// Landforms whose one-block teeth and pins are generator noise. A voxel there is rock when most of its 27
// neighbours are: terraces and overhangs stay, so never list scenes built of walls one or two blocks thick.
const SMOOTH=new Set(['deep_meanders','103_amphitheatre_of_spires','106_flatiron_blades','109_branching_canyons',
  '113_horn_peak','alpine_valley','granite_spires','basalt_staircase','window_mountain','128_great_massif',
  '127_shattered_coast','stone_pillars']);
const FIXED=new Uint8Array(128); // water and plants keep their place
for(const i of [8,16,17,18,19,33,34,35,36,37,38,39,40,42,43,44,77,78,82])FIXED[i]=1;
function majority(){
  const from=grid.slice(),solid=new Uint8Array(grid.length);
  for(let i=0;i<from.length;i++)if(from[i]&&!FIXED[from[i]])solid[i]=1;
  for(let x=1;x<N-1;x++)for(let y=1;y<H-1;y++)for(let z=1;z<N-1;z++){
    const i=idx(x,y,z);
    if(FIXED[from[i]])continue;
    let n=0;for(const d of near)n+=solid[i+d];
    if(n<14){grid[i]=0;continue}
    if(solid[i])continue;
    // a filled voxel takes the commonest rock around it, so strata stay level
    count.fill(0);let best=0,most=0;
    for(const d of near){const m=from[i+d];if(solid[i+d]&&++count[m]>most){most=count[m];best=m}}
    grid[i]=best;
  }
}
function save(name,group,sceneSeed,make,features=[],look='Original'){
  seed=sceneSeed;rnd=mulberry(seed);grid.fill(0);biome=look;palette();make(P);
  if(!group||group==='overworld'){
    for(const f of features)FEATURES[f](hmap(),P);
    paintBiome();
    const family=FAMILY[look];
    if(family)for(let z=0;z<N;z++)for(let x=0;x<N;x++)for(let y=0;y<H;y++){const i=idx(x,y,z);if(STONE.has(grid[i]))grid[i]=family(x,y,z)}
  }
  // the preview's shades of water are all water; its spray and scale figures are not blocks
  for(let i=0;i<grid.length;i++){const m=grid[i];if(m>=M.foam&&m<=M.aqua)grid[i]=M.water;else if(m===M.spray||m===M.figure)grid[i]=0}
  bareSoil();
  despeckle();
  if(group==='overworld'&&SMOOTH.has(name.toLowerCase().replace(/[^a-z0-9]+/g,'_').replace(/^_|_$/g,'')))majority();
  const grown=harvest();
  const bytes=[];
  for(let z=0;z<N;z++)for(let x=0;x<N;x++){
    let top=H-1;while(top>=0&&!grid[idx(x,top,z)])top--;
    const runs=[];
    for(let y=0;y<=top;){const m=grid[idx(x,y,z)];let n=1;while(y+n<=top&&n<255&&grid[idx(x,y+n,z)]===m)n++;runs.push(m,n);y+=n}
    bytes.push(runs.length/2&255,runs.length/2>>8);for(const b of runs)bytes.push(b);
  }
  const packed=deflateSync(Uint8Array.from(bytes),{level:9});
  const id=name.toLowerCase().replace(/[^a-z0-9]+/g,'_').replace(/^_|_$/g,'')+'_'+sceneSeed;
  writeFileSync(new URL(id+'.bin',out),packed);total+=packed.length;
  if(group)index[group].push(id);
  if(group==='overworld')anchors[id]=grown;
  if(group==='overworld')index.biomes[id]=addBiome(look,look==='Original'?themeOf(id):undefined,id);
  console.log(id,(packed.length/1024|0)+' KiB',(bytes.length/1024|0)+' KiB raw');
  return id;
}
const overworld={...SCENES,...Object.fromEntries(Object.entries(CATS).map(([n,c])=>[c.shown,c])),...MORE,...LANDMARKS,...TERRAIN};
// Landmarks the user removed from the game; their generators stay for the preview and the saved combinations.
const DROPPED=new Set(['104 Hollow mountain','112 Impact crater','121 Sugarloaf domes','122 Shiprock walls','123 Cirque basins','Stone fleet','Swirled rainbow range',
  'Basalt organ walls','Chorus jungle','Dead leviathan','Needle forest','Shattered ring','Spiral shell isle','Gully badlands',
  // glaciers are built along the rivers by Land
  'Crevasse glacier',
  // a biome now, grown by Stones
  'Standing stones']);
for(const[n,s]of Object.entries(overworld)){
  if(DROPPED.has(n)||n==='Stepped sea')continue;
  const chosen=CHOSEN[n];P=chosen?chosen.P:P0;
  for(const v of chosen?chosen.seeds:[7,391])save(n,'overworld',v,s.make);
}
// The stepped sea is the approved bowl of the draft (design/stepped_sea.vox, 224x224 columns already in the scene
// format), so none of the rock cleaning below the generators touches it.
writeFileSync(new URL('stepped_sea_5.bin',out),readFileDesign('stepped_sea.vox'));
index.overworld.push('stepped_sea_5');
anchors['stepped_sea_5']=JSON.parse(readFileDesign('stepped_sea.plants.json').toString());
index.biomes['stepped_sea_5']=addBiome('Original',undefined,'stepped_sea_5');
P=P0;
for(const line of readFileSaved()){
  const parts=line.split(' + '),s=Number(parts.pop().replace('seed ','')),base=parts.shift(),look=parts.shift();
  const sc=CATS[base]||overworld[base];if(!sc)throw new Error('unknown saved scene '+base);
  save('saved '+base,'overworld',s,sc.make,parts,look);
}
for(const[n,s]of Object.entries(CAVES))for(const v of[7,391])save(n,'cave',v,s.make);
for(const[n,s]of Object.entries(NETHER))if(!DROPPED.has(n))for(const v of[7,391])save(n,'nether',v,s.make);
for(const[n,s]of Object.entries(END))if(n!=='Main island: sunken arena'&&!DROPPED.has(n))for(const v of[7,391])save(n,'end',v,s.make);
// The arena keeps the crater and the leaning rim spikes. Obsidian pillars, strands, crystals and the
// exit fountain are built in game so the dragon fight owns them.
index.arena=save('arena',null,7,P=>{mainIsland(P,74,90);
  for(let a=-72;a<=72;a++)for(let b=-72;b<=72;b++){const d=Math.hypot(a,b)+(noise(a/9,b/9)-.5)*8;if(d>66)continue;const depth=Math.ceil(ss(66,22,d)*30/6)*6;
    const top=floorAt(C+a,C+b,120);for(let y=top;y>top-depth;y--)put(C+a,y,C+b,0)}
  around(5,40,(x,z,a)=>finger([[x,floorAt(x|0,z|0,120),z],[x+Math.cos(a)*7,floorAt(x|0,z|0,120)+22,z+Math.sin(a)*7]],4,1,endR))});
// landmarks carry no little spruces: they are scenery, not trees anyone can fell
for(const k in anchors)anchors[k]=anchors[k].filter(a=>a[3]!=='pine'&&a[3]!=='snowpine');
writeFileSync(new URL('plants.json',out),JSON.stringify(anchors));
writeFileSync(new URL('index.json',out),JSON.stringify(index,null,1));
console.log('total '+(total/1048576).toFixed(1)+' MiB');
`.replace('readFileSaved()', JSON.stringify(readFileSync(new URL('../design/saved-combos.txt', import.meta.url), 'utf8').split(/\r?\n/).filter(Boolean))));
run(writeFileSync, deflateSync, out, biomeOut, name => readFileSync(new URL('../design/' + name, import.meta.url)));

// climate biomes, after the rmSync above so both kinds of biome end up in the same folder
await import('./biomes.mjs');
await import('./ice.mjs');
