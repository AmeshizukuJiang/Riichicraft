// Run with node tools/generate-workshop.mjs at the repository root. No npm dependencies.
import { mkdirSync, writeFileSync } from 'node:fs';
import { gzipSync } from 'node:zlib';

// Java edition NBT subset for structure templates (ints, strings, lists and compounds).
function encode(root) {
  const chunks = [];
  function number(value, length) {
    const bytes = Buffer.alloc(length);
    bytes.writeUIntBE(value, 0, length);
    chunks.push(bytes);
  }
  function string(value) {
    const bytes = Buffer.from(value, 'ascii');
    number(bytes.length, 2);
    chunks.push(bytes);
  }
  const tag = v => typeof v === 'number' ? 3 : typeof v === 'string' ? 8 : Array.isArray(v) ? 9 : 10;
  function payload(value) {
    switch (tag(value)) {
      case 3: return number(value, 4);
      case 8: return string(value);
      case 9:
        number(value.length ? tag(value[0]) : 0, 1);
        number(value.length, 4);
        return value.forEach(payload);
      default:
        for (const [key, child] of Object.entries(value)) {
          number(tag(child), 1);
          string(key);
          payload(child);
        }
        number(0, 1);
    }
  }
  number(10, 1);
  string('');
  payload(root);
  return gzipSync(Buffer.concat(chunks));
}

const dir = 'src/main/resources/data/riichicraft/structure/white_hills';
mkdirSync(dir, {recursive:true});
const brick = 'riichicraft:tofu_bricks', trim = 'riichicraft:cut_tofu_bricks';
const beam = 'dark_oak_log', boards = 'spruce_planks';
function workshop(name, width, depth, garden, mirror) {
  // Local +Z runs from the open storefront to the kitchen garden.
  const size = [width, 13, depth + garden + 1], mid = width >> 1;
  const palette = [], indices = new Map(), cells = new Map();
  function put(x, y, z, block, props = {}, entity) {
    if (mirror) {
      x = width - 1 - x;
      if ('west' in props) props = {...props, west:props.east, east:props.west};
      if (props.facing === 'east' || props.facing === 'west')
        props = {...props, facing:props.facing === 'east' ? 'west' : 'east'};
    }
    const pos = [x,y,z];
    if (pos.some((n,i)=>n<0 || n>=size[i])) throw Error(String(pos));
    const entry = {Name:block.includes(':') ? block : 'minecraft:' + block};
    if (Object.keys(props).length) entry.Properties = props;
    const key = JSON.stringify(entry);
    if (!indices.has(key)) indices.set(key, palette.push(entry)-1);
    const cell = {pos, state:indices.get(key)};
    if (entity) cell.nbt = {id:entity};
    cells.set(pos.join(), cell);
  }
  function fill(x1,y1,z1,x2,y2,z2,...state) {
    for (let x=x1;x<=x2;x++) for (let y=y1;y<=y2;y++)
      for (let z=z1;z<=z2;z++) put(x,y,z,...state);
  }
  const right = width-2, end = size[2]-1;
  fill(1,0,0,right,0,end,'cobbled_deepslate');
  fill(1,1,1,right,1,end,trim);
  fill(1,2,1,right,5,end,'air');
  fill(2,1,3,right-1,1,depth-1,boards);
  fill(2,1,4,4,1,depth-1,trim);
  fill(1,2,0,right,4,0,'air');
  for (let x=1;x<=right;x++) put(x,1,0,'stone_brick_stairs',{facing:'south'});
  for (const x of [1,right]) {
    fill(x,2,2,x,5,depth,brick);
    for (const z of [2,5,depth]) fill(x,2,z,x,6,z,beam);
    for (const z of [3,4,depth-2,depth-1]) fill(x,3,z,x,4,z,'glass');
    fill(x,6,0,x,6,depth+1,beam,{axis:'z'});
  }
  for (const z of [2,depth]) {
    fill(2,2,z,right-1,5,z,brick);
    fill(1,6,z,right,6,z,beam,{axis:'x'});
    for (const x of [mid-2,mid+2]) fill(x,2,z,x,5,z,beam);
    fill(mid-1,2,z,mid+1,4,z,'air');
    fill(mid-1,5,z,mid+1,5,z,beam,{axis:'x'});
    for (const x of [2,right-1]) fill(x,3,z,x,4,z,'glass');
  }
  // Sales counter, split indigo curtain and lanterns.
  fill(mid+3,3,2,right-1,4,2,'air');
  fill(mid+3,2,2,right-1,2,2,'dark_oak_planks');
  for (const x of [mid-2,mid+2]) put(x,5,1,'lantern',{hanging:'true'});
  for (const x of [mid-1,mid+1]) put(x,5,1,'riichicraft:indigo_curtain',{facing:'north'});
  put(mid,5,1,'riichicraft:soy_emblem',{facing:'north'});
  put(2,2,1,'riichicraft:woven_basket',{facing:'north'});
  put(right-1,2,1,'riichicraft:tofu_rack',{facing:'north'});
  fill(mid-2,6,1,mid+2,6,1,'dark_oak_planks');
  for (const z of [4,depth-1]) {
    fill(2,5,z,right-1,5,z,beam,{axis:'x'});
    put(mid,4,z,'lantern',{hanging:'true'});
  }
  // Two pitches of blue-grey tiles, continuous ridge, capped gables.
  const ridge = Math.floor((depth+1)/2);
  for (let z=0;z<=depth+1;z++) {
    const y = 6+Math.min(z,depth+1-z);
    for (const x of [1,right]) fill(x,7,z,x,y-1,z,brick);
    fill(0,y,z,width-1,y,z,z===ridge ? 'deepslate_tiles' : 'deepslate_tile_stairs',
      z===ridge ? {} : {facing:z<ridge?'south':'north'});
    if (z===ridge) for (const x of [0,width-1]) put(x,y+1,z,'deepslate_tile_slab');
  }
  // Lighter gable edges and a raised ridge line.
  fill(1,12,ridge,right,12,ridge,'polished_deepslate_slab');
  for (const x of [0,width-1]) for (let z=0;z<=depth+1;z++) {
    if (z!==ridge) put(x,6+Math.min(z,depth+1-z),z,'polished_deepslate_stairs',
      {facing:z<ridge?'south':'north'});
  }
  const soy = 'riichicraft:soy_batch', tofu = 'riichicraft:tofu_batch';
  put(2,2,3,'riichicraft:soaking_tub',{},soy);
  put(2,2,4,'riichicraft:stone_mill',{},soy);
  put(2,2,6,'campfire',{lit:'true'},'minecraft:campfire');
  put(2,3,6,'riichicraft:soy_pot',{on_firepit:'true'},tofu);
  put(3,2,depth-1,'riichicraft:tofu_press',{},tofu);
  put(right-1,2,3,'barrel',{facing:'west'},'minecraft:barrel');
  put(right-1,2,4,'crafting_table');
  put(right-2,2,depth-2,'spruce_slab',{type:'top'});
  for (const z of [depth-3,depth-1])
    put(right-2,2,z,'spruce_stairs',{facing:z===depth-3?'north':'south'});
  if (width>13) fill(right-3,2,3,right-2,2,3,'bookshelf');
  // A contained source irrigates each bed. Leave a clear two-way aisle.
  for (const x of [1,right]) fill(x,2,depth+1,x,2,end,'spruce_fence');
  for (const [lo,hi] of [[2,mid-1],[mid+1,right-1]]) {
    fill(lo,2,end,hi,2,end,'spruce_fence');
    for (let x=lo;x<=hi;x++) for (let z=depth+1;z<end;z++) {
      put(x,1,z,'farmland',{moisture:'7'});
      put(x,2,z,'riichicraft:soybean_crop',{age:String(3+(x+z)%5)});
    }
    put(lo,1,depth+Math.floor(garden/2),'stone_brick_slab',{waterlogged:'true'});
    put(lo,2,depth+Math.floor(garden/2),'air');
  }
  for (const cell of cells.values()) {
    if (palette[cell.state].Name !== 'minecraft:spruce_fence') continue;
    const [x,y,z] = cell.pos;
    const link = (a,b) => String(palette[cells.get([a,y,b].join())?.state]?.Name === 'minecraft:spruce_fence');
    put(mirror ? width-1-x : x,y,z,'spruce_fence',{
      west:link(mirror?x+1:x-1,z),east:link(mirror?x-1:x+1,z),north:String(z===depth+1 || link(x,z-1)==='true'),south:link(x,z+1)
    });
  }
  writeFileSync(dir+'/'+name+'.nbt',encode({DataVersion:4903,size,palette,blocks:[...cells.values()],entities:[]}));
}
workshop('courtyard',13,9,5,false);
workshop('wide_shop',15,9,4,true);
workshop('garden',13,9,7,true);
