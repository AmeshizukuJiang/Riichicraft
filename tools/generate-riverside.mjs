// Local X increases inland. Floor Y=3, river surface Y=2. Flow runs toward +Z.
import { mkdirSync, writeFileSync } from 'node:fs';
import { encode } from './structure-nbt.mjs';

const dir = 'src/main/resources/data/riichicraft/structure/rice';
mkdirSync(dir,{recursive:true});
const size = [15,14,15];
const palette = [], cells = new Map();
function put(x,y,z,name,props={},entity) {
  const pos = [x,y,z];
  if (pos.some((v,i)=>v<0 || v>=size[i])) throw Error('Outside mill '+pos);
  const entry = {Name:name.includes(':')?name:'minecraft:'+name};
  if (Object.keys(props).length) entry.Properties = props;
  let state = palette.findIndex(p=>JSON.stringify(p)===JSON.stringify(entry));
  if (state<0) state = palette.push(entry)-1;
  const cell = {pos,state};
  if (entity) cell.nbt={id:entity};
  cells.set(pos.join(),cell);
}
function fill(x,y,z,X,Y,Z,...block) {
  for(let i=x;i<=X;i++) for(let j=y;j<=Y;j++) for(let k=z;k<=Z;k++) put(i,j,k,...block);
}

const beam='stripped_dark_oak_log', wood='spruce_planks', wall='white_terracotta';
const stone='stone_bricks', roof='deepslate_tiles', tile='deepslate_tile_slab';
const lamp='lantern', rail='spruce_fence';
const sack=(x,y,z)=>{
  put(x,y,z,'hay_block',{axis:'y'});
  put(x,y+1,z,'light_gray_carpet');
};

// Stone quay and plank apron. Cut into the bank but leave the water side open.
fill(2,3,1,14,10,13,'air');
fill(4,0,1,13,2,13,stone);
fill(4,3,1,13,3,13,wood);
for(const x of [4,7,10,13]) for(const z of [1,13]) {
  fill(x,0,z,x,3,z,'spruce_log');
  if (x===4 || x===13) put(x,4,z,lamp);
}
fill(7,0,0,9,2,0,stone);
fill(7,3,0,9,3,0,'stone_brick_stairs',{facing:'south'});
fill(7,4,0,9,7,0,'air');

// Flume. The upper source has only one open side. The lower pool drains into the river.
fill(1,0,3,3,2,10,stone);
fill(2,3,3,3,3,10,stone);
fill(2,3,8,2,3,10,'air');
fill(3,3,8,3,3,10,'air');
fill(0,3,9,2,5,10,'air');
fill(0,1,9,3,1,10,stone);
fill(0,2,9,3,2,10,'water',{level:'0'});
put(3,2,8,'water',{level:'0'});
put(3,3,6,'water',{level:'0'});
put(3,3,7,'water',{level:'1'});
put(3,2,7,'water',{level:'8'});
for(const z of [4,10]) {
  fill(1,0,z,1,4,z,'spruce_log');
  put(1,5,z,lamp);
}
put(3,4,7,'riichicraft:water_wheel',{axis:'x'},'riichicraft:rice_drive');
put(4,4,7,'riichicraft:rice_mill',{axis:'x'},'riichicraft:rice_drive');

// Timber framing, open work bay to the left and an enclosed grain store to the right.
for(const x of [5,7,10,12]) for(const z of [3,11]) fill(x,4,z,x,8,z,beam);
for(const z of [3,11]) {
  fill(5,8,z,12,8,z,beam,{axis:'x'});
  fill(11,4,z,11,7,z,wall);
  fill(6,4,z,6,7,z,wood);
  put(6,5,z,'oak_fence');
  put(6,6,z,'oak_fence');
  fill(7,7,z,10,7,z,'stripped_spruce_log',{axis:'x'});
}
for(const x of [5,12]) {
  fill(x,8,3,x,8,11,beam,{axis:'z'});
  for(const z of [5,9]) fill(x,4,z,x,7,z,beam);
}
fill(12,4,4,12,7,10,wall);
for(const z of [5,9]) fill(12,4,z,12,7,z,beam);
fill(12,5,6,12,6,8,'oak_fence');
fill(8,4,11,9,6,11,wood);
fill(8,5,11,9,6,11,'oak_fence');
for(const z of [4,10]) fill(5,4,z,5,4,z,wood);
for(const z of [3,11]) {
  for(let i=0;i<3;i++) fill(6+i,9+i,z,11-i,9+i,z,wall);
  fill(8,9,z,9,10,z,'stripped_spruce_log',{axis:'y'});
}
// Deep overhangs with raised tips, stepped tile ridges and bronze eave lights.
for(let i=0;i<5;i++) for(const x of [4+i,13-i]) {
  const y=8+i;
  fill(x,y,1,x,y,13,roof);
  fill(x,y-1,2,x,y-1,12,wood);
  for(const z of [1,13]) put(x,y+1,z,tile);
  if(i<4) fill(x,y+1,2,x,y+1,12,'deepslate_tile_stairs',{facing:x<9?'east':'west'});
}
for(const x of [8,9]) fill(x,13,1,x,13,13,'polished_deepslate_slab');
for(const z of [2,12]) {
  fill(5,7,z,12,7,z,beam,{axis:'x'});
  for(const x of [6,11]) put(x,6,z,lamp,{hanging:'true'});
  for(const x of [8,9]) put(x,6,z,'orange_wool');
}
fill(8,8,7,9,8,7,beam,{axis:'x'});
put(8,7,7,lamp,{hanging:'true'});

// Drying rack, wrapped bales, coopered bins and a cooking corner.
for (const x of [10,12]) fill(x,4,1,x,5,1,rail);
fill(10,6,1,12,6,1,'stripped_oak_log',{axis:'x'});
put(11,5,1,'hay_block',{axis:'x'});
for(const z of [4,5,6]) put(11,4,z,'barrel',{facing:'up'},'minecraft:barrel');
sack(11,5,4);
sack(10,4,4);
sack(11,4,7);
put(10,4,10,'campfire',{lit:'true',facing:'north'},'minecraft:campfire');
put(10,5,10,'riichicraft:soy_pot',{on_firepit:'true'},'riichicraft:tofu_batch');
put(11,4,10,'crafting_table');
put(6,4,10,'barrel',{facing:'up'},'minecraft:barrel');
put(6,5,10,lamp);
fill(6,4,12,10,4,12,rail);
// A projecting gable, copper ridge caps and grain-coloured lintel.
for (const z of [1,13]) {
  fill(6,8,z,11,8,z,beam,{axis:'x'});
  fill(7,9,z,10,9,z,'smooth_sandstone');
  fill(8,10,z,9,10,z,'stripped_oak_log',{axis:'x'});
  for (const x of [4,13]) {
    put(x,9,z,'polished_deepslate');
    put(x,10,z,'waxed_cut_copper_slab');
    put(x,7,z,beam);
  }
  for (const x of [8,9]) {
    put(x,13,z,'waxed_cut_copper');
    put(x,9,z,'orange_terracotta');
  }
}
for (const z of [3,7,11]) {
  put(4,7,z,'stripped_dark_oak_log',{axis:'x'});
  put(13,7,z,'stripped_dark_oak_log',{axis:'x'});
}
for(const z of [3,11]) put(4,6,z,lamp,{hanging:'true'});
fill(2,3,4,2,3,8,'stone_brick_slab',{type:'bottom'});
// Keep the wall full at the source and chute.
fill(2,3,4,2,3,7,stone);
fill(3,3,4,3,3,5,'water',{level:'0'});
put(3,3,3,stone);
writeFileSync(dir+'/riverside_mill.nbt',encode({DataVersion:4903,size,palette,blocks:[...cells.values()],entities:[]}));
