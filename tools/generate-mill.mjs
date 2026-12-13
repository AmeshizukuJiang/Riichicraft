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
const tub='soaking_tub',mill='stone_mill',milk='raw_soy_milk_bucket',soaked='soaked_soybeans',okara='okara';
const texts={
 'block.riichicraft.soaking_tub':['浸泡桶','Soaking Tub'],
 'block.riichicraft.stone_mill':['手摇石磨','Hand Mill'],
 'item.riichicraft.soaked_soybeans':['泡发大豆（一份）','Soaked Soybeans'],
 'item.riichicraft.raw_soy_milk_bucket':['生豆浆桶','Raw Soy Milk Bucket'],
 'item.riichicraft.okara':['豆渣','Okara']
};
for(const [key,pair] of Object.entries({
 beans:['干大豆 %s/4 · 放入干大豆和一桶水','Dry soybeans %s/4 · Add beans and a bucket of water'],
 water:['还需一桶水','Add a bucket of water'],
 soak:['浸泡中 · 还需 %s 秒','Soaking · %s s remaining'],
 soaked:['泡发完成 · 空手右键取出','Ready · Use an empty hand to collect'],
 load:['放入一份泡发大豆','Add a batch of soaked soybeans'],
 turn:['空手按住右键转动磨盘','Hold use with an empty hand to grind'],
 busy:['已有其他人在推动石磨','Someone else is grinding'],
 grind:['研磨中 %s%%','Grinding %s%%'],
 done:['研磨完成 · 空桶取浆，空手取豆渣','Done · Bucket for milk, empty hand for okara'],
 bucket:['用空桶取生豆浆','Collect raw soy milk with a bucket'],
 okara:['空手取出豆渣','Collect okara with an empty hand']
})) texts['message.riichicraft.soy.'+key]=pair;
for(const [i,code] of ['zh_cn','en_us'].entries()){
 const path=assets+'lang/'+code+'.json',dict=read(path);
 for(const [key,pair] of Object.entries(texts))dict[key]=pair[i];
 save(path,dict);
}
const textures={wood:'spruce_planks',oak:'stripped_oak_log',rim:'polished_deepslate',pin:'copper_block',
 rock:'andesite',stone:'polished_andesite',water:'light_blue_concrete',bean:'yellow_terracotta',
 pulp:'sandstone_top',milk:'white_concrete'};
for(const k in textures)textures[k]='minecraft:block/'+textures[k];
textures.particle=textures.rock;
function box(t,x,y,z,X,Y,Z) {
 const faces={};
 for(const f of ['up','down','east','west','north','south'])faces[f]={texture:'#'+t};
 return {from:[x,y,z],to:[X,Y,Z],faces};
}
function disk(t,y,Y,r) {
 const a=8-r,b=8+r;
 return [box(t,a+2,y,a,b-2,Y,b),box(t,a,y,a+2,a+2,Y,b-2),box(t,b-2,y,a+2,b,Y,b-2)];
}
function ring(t,y,Y,r,w) {
 const a=8-r,b=8+r;
 return [box(t,a,y,a,b,Y,a+w),box(t,a,y,b-w,b,Y,b),box(t,a,y,a+w,a+w,Y,b-w),box(t,b-w,y,a+w,b,Y,b-w)];
}
const barrel=[box('wood',1,0,1,15,2,15),...ring('oak',2,14,7,1.5),
 ...ring('rim',2,3,7.3,0.4),...ring('rim',11,12,7.3,0.4),
 ...ring('wood',13,14.25,7.25,1.75),box('pin',7,10.5,0.5,9,12.5,0.7)];
const base=[box('wood',1,0,1,15,3,15),box('rim',2,3,2,14,4,14),
 ...disk('stone',4,7,7),...disk('rim',7,7.5,6),
 box('stone',6,4,15,10,5,16),box('wood',5,1,15,11,2,16)];
const runner=[...disk('rock',7.5,11,6),...disk('stone',11,11.5,5.5),
 ...ring('rim',11.5,12.5,2,0.6),box('wood',6.6,11.5,6.6,9.4,11.6,9.4),
 box('pin',11,11.5,7,13,12.5,9),box('oak',11.25,12.5,7.25,12.75,16,8.75)];
function model(id,elements) {
 save(assets+'models/block/'+id+'.json',{parent:'minecraft:block/block',textures,elements});
}
function item(id,path) {
 save(assets+'items/'+id+'.json',{model:{type:'minecraft:model',model:ns(path)}});
}
model(tub,barrel);
model(mill,base);
model('stone_mill_full',[...base,box('milk',6.5,5,15,9.5,5.2,16),box('milk',7.5,2,15.1,8.5,5,15.3)]);
model('stone_mill_inventory',[...base,...runner]);
item(tub,'block/'+tub);
item(mill,'block/stone_mill_inventory');
const beans=[box('bean',4,11.6,4,6,12.1,6),box('bean',9,11.6,6,11,12.1,8),box('bean',6,11.6,9,8,12.1,11)];
const water=[box('water',2.5,10,2.5,13.5,11.8,13.5)];
for(const [name,elements] of Object.entries({
 dry:[box('bean',2.5,2,2.5,13.5,5,13.5)],water,soaking:[...water,...beans],
 ready:[...water,box('pulp',3,11.8,3,13,12.1,13),...beans.map(b=>({...b,to:[b.to[0],12.6,b.to[2]]}))],
 runner,loaded:[...runner,box('bean',6.6,11.6,6.6,9.4,12.3,9.4)],
 residue:[...runner,box('pulp',6.6,11.6,6.6,9.4,12.3,9.4)]
})) {
 model('mill/'+name,elements);
 item('mill/'+name,'block/mill/'+name);
}
const ref=id=>({model:ns('block/'+id)});
save(assets+'blockstates/'+mill+'.json',{variants:{'milk=false':ref(mill),'milk=true':ref('stone_mill_full')}});
save(assets+'blockstates/'+tub+'.json',{variants:{'':ref(tub)}});
for(const id of [milk,soaked,okara]){
 item(id,'item/'+id);
 save(assets+'models/item/'+id+'.json',{parent:'minecraft:item/generated',textures:{layer0:ns('item/'+id)}});
}
sprite('item/'+milk,s=>s(1,2,'...kkkkkkkk','..klfffffflk','.klwwwwwwwwlk','klwwwwwwwwwwlk',
 'kllwwwwwwwwllk','kffllllllllffk','.klfffllffflk','.klllfwwflllk','.klllfwwflllk','..kllfwwfllk','..kllffffllk','..kllllllllk','...kkkkkkkk'));
sprite('item/'+soaked,s=>{
 for(const [x,y] of [[6,2],[2,6],[9,7],[5,10]])s(x,y,'.nnn','npqqp','npnom','.oom');
});
sprite('item/'+okara,s=>s(1,4,'......oo','....opqqpp','...opqwwqpo','..opwwqqwqpo',
 '.nppqqwpqqppo','nopqqppqqppoon','mnoppqpoopponm','.mnnooooonnnm','..mmmmmmmmmm'));
for(const [id,tool,pattern,key,material] of [
 [tub,'axe',['P P','I I','PPP'],{P:'#minecraft:planks',I:'minecraft:iron_ingot'},'#minecraft:planks'],
 [mill,'pickaxe',['  S','AAA','PCP'],{S:'minecraft:stick',A:'minecraft:andesite',P:'#minecraft:planks',C:'minecraft:copper_ingot'},'minecraft:andesite']
]){
 const path=root+'data/minecraft/tags/block/mineable/'+tool+'.json',tag=read(path);
 if(!tag.values.includes(ns(id)))tag.values.push(ns(id));
 save(path,tag);
 save(data+'recipe/'+id+'.json',{type:'minecraft:crafting_shaped',pattern,key,result:{id:ns(id),count:1}});
 save(data+'advancement/recipes/misc/'+id+'.json',{parent:'minecraft:recipes/root',criteria:{
    has_input:{trigger:'minecraft:inventory_changed',conditions:{items:[{items:material}]}},
    known:{trigger:'minecraft:recipe_unlocked',conditions:{recipe:ns(id)}}},
    requirements:[['has_input','known']],rewards:{recipes:[ns(id)]}});
 const entry={type:'minecraft:item',name:ns(id)};
 if(id===mill)entry.functions=[{function:'minecraft:copy_state',block:ns(id),properties:['milk'],
    conditions:[{condition:'minecraft:block_state_property',block:ns(id),properties:{milk:'true'}}]}];
 save(data+'loot_table/blocks/'+id+'.json',{type:'minecraft:block',pools:[{rolls:1,entries:[entry]}]});
}
