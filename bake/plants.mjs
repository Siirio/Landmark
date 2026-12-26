// No preview vegetation goes into a scene: no leaf block, no baked tree. Where the preview drew a tree or a
// bush, an anchor {x, ground voxel y, z, kind, size, leaf} is recorded instead, and the mod grows a whole
// tree there on the final ground (Plants.java). No anchor, no leaf.

// Appended to the preview code, so it runs in its scope and can reassign its plant functions.
const OVERRIDES = `
let PLANTS=[];
const FOLIAGE=new Set([M.leaf,M.leaf2,M.cherry,M.maple,M.maple2,M.gold,M.gold2]);
const soil=v=>v&&v!==M.water&&v!==M.wood&&v!==M.trunk&&v!==M.cactus&&!FOLIAGE.has(v);
function anchor(x,y,z,kind,size,leaf){
  x=Math.round(x);z=Math.round(z);
  if(x<2||z<2||x>N-3||z>N-3)return;
  let g=Math.min(H-2,Math.round(y)+4);while(g>0&&!soil(get(x,g,z)))g--;
  if(g>0)PLANTS.push([x,g,z,kind,Math.round(size),leaf]);
}
// preview pines become conifers; its stemless leaf lumps become bushes, the larger ones small trees
tree=(x,y,z,size,pine)=>anchor(x,y,z,pine?'pine':size>=4?'oak':'bush',size,pine?'spruce':'oak');
goldTree=(x,y,z,s)=>anchor(x,y-1,z,'oak',s,'gold');
oldTree=(x,y,z,s)=>anchor(x,y,z,s>=16?'great':'old',s,'oak');
gpad=()=>{};tufts=()=>{};
Object.assign(PLANT,{
  jungle:(x,y,z,r)=>anchor(x,y,z,'oak',r<.82?4:8,'jungle'),
  cherry:(x,y,z,r)=>anchor(x,y,z,'oak',4+(r*3|0),'cherry'),
  maple:(x,y,z,r)=>anchor(x,y,z,'oak',4+(r*3|0),'autumn'),
  snowpine:(x,y,z,r)=>anchor(x,y,z,'snowpine',3+(r*4|0),'spruce'),
  acacia:(x,y,z,r)=>{if(r<=.22)anchor(x,y,z,'oak',5+(r*12|0),'acacia')},
  swamp:(x,y,z,r)=>anchor(x,y,z,'oak',4+(r*4|0),'oak'),
});
// the hall's trees are grown whole by the mod; its knoll and wooden roots stay
const hall=LANDMARKS['Tree hall'].make;
LANDMARKS['Tree hall'].make=P=>{
  const keep=gnarl;gnarl=()=>{};hall(P);gnarl=keep;
  const C=N/2,top=(x,z,y)=>{while(y>0&&!soil(get(x,y,z)))y--;return y};
  const great=top(C+44,C-36,SEA+50),crawl=top(C+18,C-12,SEA+30);
  PLANTS.push([C+44,great,C-36,'hall',SEA+78-great,'oak'],[C+18,crawl,C-12,'crawler',SEA+42-crawl,'oak']);
};
const SPACE={bush:4,pine:6,snowpine:6,oak:6,old:8,great:14};
// strips every preview leaf and returns the anchors that still have ground under them and room around them
function harvest(){
  for(let i=0;i<grid.length;i++)if(FOLIAGE.has(grid[i]))grid[i]=0;
  const kept=[],rank=p=>SPACE[p[3]]??99;
  for(const p of PLANTS.sort((a,b)=>rank(b)-rank(a))){
    const[x,y,z,kind]=p,whole=!(kind in SPACE);
    if(!whole&&(!soil(get(x,y,z))||get(x,y+1,z)))continue;
    if(!whole&&kept.some(q=>Math.hypot(q[0]-x,q[2]-z)<Math.max(SPACE[kind],q[3] in SPACE?SPACE[q[3]]:10)&&Math.abs(q[1]-y)<8))continue;
    kept.push(p);
  }
  PLANTS=[];
  return kept;
}
`;

export function plants(code) {
  const swap = (from, to) => {
    if (!code.includes(from)) throw new Error('plants: the preview no longer has ' + from);
    code = code.replace(from, to);
  };
  // moss-and-leaf blobs standing in for shrubs
  swap('const blobLeaf=', 'const blobLeaf=(x,y,z)=>anchor(x,y-1,z,\'bush\',3,\'oak\');const blobLeafPreview=');
  // the golden sentinel's own tree: one anchor on the giant's head in place of limbs and pads
  swap('let knots=0;const limb=(p,r0,r1)=>gnarl(', 'anchor(tx,ty,tz,\'sentinel\',40,\'gold\');let knots=0;const limb=(p,r0,r1)=>0&&gnarl(');
  return code + OVERRIDES;
}
