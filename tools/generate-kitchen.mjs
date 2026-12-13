// Node 24. Station geometry and recipes. The moving parts use the same 16-unit origin as the base.
import {mkdirSync,readFileSync,writeFileSync} from 'node:fs';
import {sprite} from './pixel-sprite.mjs';
const root='src/main/resources/',data=root+'data/riichicraft/',assets=root+'assets/riichicraft/';
const ns=id=>'riichicraft:'+id;
const read=p=>JSON.parse(readFileSync(p,'utf8'));
function save(path,value) {
    mkdirSync(path.slice(0,path.lastIndexOf('/')),{recursive:true});
    writeFileSync(path,JSON.stringify(value,null,2)+'\n');
}
const pot='soy_pot',press='tofu_press',milk='soy_milk_bucket',starter='sour_starter',soft='soft_tofu',firm='firm_tofu';
const texts={
 'block.riichicraft.soy_pot':['煮浆锅','Soy Milk Pot'],
 'block.riichicraft.tofu_press':['豆腐压制架','Tofu Press'],
 'item.riichicraft.soy_milk_bucket':['熟豆浆桶','Cooked Soy Milk Bucket'],
 'item.riichicraft.sour_starter':['酸浆','Berry Coagulant'],
 'item.riichicraft.soft_tofu':['嫩豆腐','Soft Tofu'],
 'item.riichicraft.firm_tofu':['硬豆腐','Firm Tofu']
};
for(const [key,pair] of Object.entries({
 pour:['倒入一桶生豆浆或熟豆浆','Pour in a bucket of raw or cooked soy milk'],
 heat:['煮浆中 · 还需 %s 秒','Cooking · %s s remaining'],
 cold:['请点燃锅下的营火 · 还需 %s 秒','Light the campfire below · %s s remaining'],
 cooked:['豆浆已煮熟 · 空桶取浆或加入酸浆','Ready · Use a bucket or add berry coagulant'],
 set:['凝固中 · 还需 %s 秒','Setting · %s s remaining'],
 collect:['空手右键取出豆腐','Collect tofu with an empty hand'],
 load:['放入一份嫩豆腐','Insert soft tofu'],
 push:['空手按住右键压制','Hold use with an empty hand to press'],
 busy:['已有其他人在压制','Someone else is pressing'],
 press:['压制中 %s%%','Pressing %s%%'],
 done:['压制完成 · 松开后空手右键取出','Ready · Release and use again to collect']
})) texts['message.riichicraft.kitchen.'+key]=pair;
for(const [i,code] of ['zh_cn','en_us'].entries()){
 const path=assets+'lang/'+code+'.json',dict=read(path);
 for(const [key,pair] of Object.entries(texts))dict[key]=pair[i];
 save(path,dict);
}
const textures={wood:'spruce_planks',oak:'stripped_oak_log',rim:'polished_deepslate',pin:'copper_block',
 coal:'blackstone',white:'white_concrete',milk:'sandstone_top',cloth:'white_wool',gold:'gold_block'};
for(const k in textures)textures[k]='minecraft:block/'+textures[k];
textures.particle=textures.wood;
function box(t,x,y,z,X,Y,Z) {
 const faces={};
 for(const f of ['up','down','east','west','north','south'])faces[f]={texture:'#'+t};
 return {from:[x,y,z],to:[X,Y,Z],faces};
}
function ring(t,y,Y,r,w) {
 const a=8-r,b=8+r;
 return [box(t,a,y,a,b,Y,a+w),box(t,a,y,b-w,b,Y,b),box(t,a,y,a+w,a+w,Y,b-w),box(t,b-w,y,a+w,b,Y,b-w)];
}
function model(id,elements) {
 save(assets+'models/block/'+id+'.json',{parent:'minecraft:block/block',textures,elements});
}
function item(id,path) {
 save(assets+'items/'+id+'.json',{model:{type:'minecraft:model',model:ns(path)}});
}
const bowl=[box('coal',2,0,2,14,2,14),...ring('rim',2,5,6,1),...ring('pin',5,9,6.5,1.5),
 ...ring('rim',9,10,7,1.5),box('coal',0,7,6,1.5,9,10),box('coal',14.5,7,6,16,9,10),
 box('pin',0,8,6,1,9.5,10),box('pin',15,8,6,16,9.5,10)];
const frame=[box('wood',1,0,1,15,2,15),...ring('oak',2,4,5,1),
 box('wood',1,2,6,3,14,10),box('wood',13,2,6,15,14,10),
 box('oak',0,12,5.5,16,14,10.5),box('pin',6,11.5,6,10,14.5,10),box('rim',7,10.5,7,9,11.5,9),
 box('rim',7,14.5,7,9,15.5,9),box('wood',3,15,7.4,13,16,8.6)];
const plate=[box('wood',3,8,3,13,9.5,13),box('oak',4,9.5,4,12,10,12),
 box('rim',7.25,10,7.25,8.75,15,8.75)];
const ref=id=>({model:ns('block/'+id)});
// The campfire surface is nine pixels below the block boundary.
const feet=[];
for(const x of [2,12])for(const z of [2,12])feet.push(box('rim',x,-9,z,x+2,0,z+2));
model('soy_pot_supported',[...bowl,...feet]);
for(const [id,parts] of [[pot,bowl],[press,frame]]){
 model(id,parts);
 save(assets+'blockstates/'+id+'.json',{variants:id===pot?{'on_firepit=false':ref(pot),'on_firepit=true':ref('soy_pot_supported')}:{'':ref(id)}});
}
model('press_inventory',[...frame,...plate]);
item(press,'block/press_inventory');
item(pot,'block/'+pot);
const liquid=[box('milk',3,6,3,13,8.5,13)];
for(const [key,parts] of Object.entries({
 heating:liquid,
 cooked:[...liquid,box('white',3,8.5,3,13,8.7,13)],
 setting:[...liquid,box('white',3,8.5,3,8,9,9),box('white',9,8.5,8,13,9,12)],
 curds:[box('cloth',3,7,3,13,8,13),box('white',3.2,8,3.2,7.8,10,12.8),box('white',8.2,8,3.2,12.8,10,12.8)],
 plate,soft:[box('white',4,2,4,12,6,12)],firm:[box('milk',4,2,4,12,4.2,12)]
})){
 model('kitchen/'+key,parts);
 item('kitchen/'+key,'block/kitchen/'+key);
}
for(const id of [milk,starter,soft,firm]){
 item(id,'item/'+id);
 save(assets+'models/item/'+id+'.json',{parent:'minecraft:item/generated',textures:{layer0:ns('item/'+id)}});
}
sprite('item/'+milk,s=>s(1,1,'.....x..x','....x..x','...kkkkkkkk','..klfffffflk','.klwqqqqqqwlk','klwqqwwwwqqwlk',
 'kllwwwwwwwwllk','kffllllllllffk','.klffppppfflk','.kllfpwwpfllk','.kllfpwwpfllk','..kllfppfllk','..kllffffllk','..kllllllllk','...kkkkkkkk'));
sprite('item/'+starter,s=>s(3,1,'...mmmm','...oppo','..lxxxxl','...lwwl','..lw..xl','.lwx..xlx','lwwrrrrrrl',
 'lxrrrrhhrl','lxrrhhhrhl','lxrhhrhhhl','lxhhhhhhrl','.lhhhhhrl','..llllll'));
for(const id of [soft,firm])sprite('item/'+id,s=>{
 const rows=['.....llll','...llwwwwll','.llwwwwwwwwll','lwwwwwwwwwwwwl','lxxwwwwwwwwxfl','lwxxwwwwwxxffl',
 'lwwwxxxxxfxffl','lwwwwwxlfffffl','lwwwwwxlfffffl','lxxwwwxlfffxll','..lxxxflffll','....lllfll','......ll'];
 s(1,2,...rows.map(r=>id===soft?r:r.replaceAll('w','q').replaceAll('x','p').replaceAll('f','o').replaceAll('l','m')));
});
function recipe(id,body,material){
 save(data+'recipe/'+id+'.json',{...body,result:{id:ns(id),count:1}});
 save(data+'advancement/recipes/misc/'+id+'.json',{parent:'minecraft:recipes/root',criteria:{
    has_input:{trigger:'minecraft:inventory_changed',conditions:{items:[{items:material}]}},
    known:{trigger:'minecraft:recipe_unlocked',conditions:{recipe:ns(id)}}},
    requirements:[['has_input','known']],rewards:{recipes:[ns(id)]}});
}
recipe(starter,{type:'minecraft:crafting_shapeless',ingredients:['minecraft:sweet_berries']},'minecraft:sweet_berries');
for(const [id,tool,pattern,key,material] of [
 [press,'axe',['PIP','S S','PPP'],{P:'#minecraft:planks',I:'minecraft:iron_ingot',S:'minecraft:stick'},'#minecraft:planks'],
 [pot,'pickaxe',['I I','C C','III'],{I:'minecraft:iron_ingot',C:'minecraft:copper_ingot'},'minecraft:copper_ingot']
]){
 const path=root+'data/minecraft/tags/block/mineable/'+tool+'.json',tag=read(path);
 if(!tag.values.includes(ns(id)))tag.values.push(ns(id));
 save(path,tag);
 recipe(id,{type:'minecraft:crafting_shaped',pattern,key},material);
 const entry={type:'minecraft:item',name:ns(id)};
 if(id===pot)entry.functions=[{function:'minecraft:copy_components',source:'block_entity',include:['minecraft:custom_data']}];
 save(data+'loot_table/blocks/'+id+'.json',{type:'minecraft:block',pools:[{rolls:1,entries:[entry]}]});
}
