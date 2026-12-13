// Run from the repository root with Node 22+. Original 16px mineral and masonry tiles.
import {mkdirSync,writeFileSync,readFileSync} from 'node:fs';
import {crc32,deflateSync} from 'node:zlib';
const root='src/main/resources/', assets=root+'assets/riichicraft/', data=root+'data/riichicraft/';
const ids=['silken_tofustone','golden_tofustone','layered_tofustone','dense_tofustone',
    'tofu_bricks','cut_tofu_bricks','tofu_brick_slab','tofu_brick_stairs'];
const names=['白绢豆凝岩','金荚豆凝岩','层状豆凝岩','致密豆凝岩','豆腐砖','切制豆腐砖','豆腐砖台阶','豆腐砖楼梯'];
const ns=name=>'riichicraft:'+name;
const model=name=>({model:ns('block/'+name)});
function save(path,value) {
    mkdirSync(path.slice(0,path.lastIndexOf('/')),{recursive:true});
    writeFileSync(path,Buffer.isBuffer(value)?value:JSON.stringify(value,null,2)+'\n');
}
function word(n) {const b=Buffer.alloc(4); b.writeUInt32BE(n); return b;}
function chunk(tag,data) {
    const bytes=Buffer.concat([Buffer.from(tag),data]);
    return Buffer.concat([word(data.length),bytes,word(crc32(bytes))]);
}
function texture(name,base,tone) {
    const pixels=[];
    let seed=1437;
    for(let y=0;y<16;y++) {
        pixels.push(0);
        for(let x=0;x<16;x++) {
            seed=(Math.imul(seed,1664525)+1013904223)>>>0;
            const v=tone(x,y,seed>>>24);
            pixels.push(...base.map(c=>Math.max(0,Math.min(255,c+v))));
        }
    }
    save(assets+'textures/block/'+name+'.png',Buffer.concat([
        Buffer.from('89504e470d0a1a0a','hex'),
        chunk('IHDR',Buffer.concat([word(16),word(16),Buffer.from([8,2,0,0,0])])),
        chunk('IDAT',deflateSync(Buffer.from(pixels))),chunk('IEND',Buffer.alloc(0))]));
}
const [silk,gold,layer,dense,brick,cut,slab,stairs]=ids;
const grain=n=>n%9-4;
texture(silk,[242,237,219],(x,y,n)=>grain(n)+(n<13?-10:0));
texture(gold,[231,207,143],(x,y,n)=>grain(n)+(n<25?-17:n>215?9:0));
texture(layer,[222,204,174],(x,y,n)=>grain(n)+[7,4,1,-6,-24,11,8,7,5,0,-4,-5,-18,-11,3,7][(y+(x>5&&x<12?1:0))%16]);
texture(dense,[181,159,136],(x,y,n)=>grain(n)*2+(n<18?-14:0));
for(const [id,size] of [[brick,4],[cut,8]]) texture(id,[235,221,190],(x,y,n)=>{
    const u=(x+(size===4&&y%8>=4?4:0))%8,v=y%size;
    return grain(n)+(u===7||v===size-1?-51:u===0||v===0?15:u===6||v===size-2?-12:0);
});

const stairVariants={};
for(const [i,facing] of ['east','south','west','north'].entries())
for(const half of ['bottom','top'])
for(const shape of ['straight','inner_left','inner_right','outer_left','outer_right']) {
    const x=half==='top'?180:0;
    const y=(360+i*90+(shape==='straight'?0:(x?90:0)-(shape.endsWith('left')?90:0)))%360;
    const suffix=shape==='straight'?'':'_'+shape.split('_')[0];
    stairVariants['facing='+facing+',half='+half+',shape='+shape]={
        ...model(stairs+suffix),...x&&{x},...y&&{y},...(x||y)&&{uvlock:true}};
}
for(const id of ids) {
    const variants=id===stairs?stairVariants:id===slab?{
        'type=bottom':model(slab),'type=top':model(slab+'_top'),'type=double':model(brick)
    }:{'':model(id)};
    save(assets+'blockstates/'+id+'.json',{variants});
    save(assets+'items/'+id+'.json',{model:{type:'minecraft:model',...model(id)}});
    const functions=[];
    if(id===slab) functions.push({function:'minecraft:set_count',count:2,conditions:[
        {condition:'minecraft:block_state_property',block:ns(id),properties:{type:'double'}}]});
    functions.push({function:'minecraft:explosion_decay'});
    save(data+'loot_table/blocks/'+id+'.json',{type:'minecraft:block',pools:[
        {rolls:1,entries:[{type:'minecraft:item',name:ns(id),functions}]}]});
    if(id!==stairs&&id!==slab) save(assets+'models/block/'+id+'.json',
        {parent:'minecraft:block/cube_all',textures:{all:ns('block/'+id)}});
}
const tile=ns('block/'+brick);
for(const [id,parent] of [[slab,'slab'],[slab+'_top','slab_top'],[stairs,'stairs'],
    [stairs+'_inner','inner_stairs'],[stairs+'_outer','outer_stairs']])
    save(assets+'models/block/'+id+'.json',{parent:'minecraft:block/'+parent,textures:{top:tile,side:tile,bottom:tile}});
for(const lang of ['en_us','zh_cn']) {
    const path=assets+'lang/'+lang+'.json', dict=JSON.parse(readFileSync(path,'utf8'));
    ids.forEach((id,i)=>dict['block.riichicraft.'+id]=lang==='zh_cn'?names[i]:
        id.replaceAll('_',' ').replace(/\b[a-z]/g,c=>c.toUpperCase()));
    dict['tag.item.riichicraft.tofustones']=lang==='zh_cn'?'豆凝岩类':'Tofustones';
    save(path,dict);
}
const tagPath=root+'data/minecraft/tags/block/mineable/pickaxe.json';
const tag=JSON.parse(readFileSync(tagPath,'utf8'));
tag.values=[...new Set([...tag.values,...ids.map(ns)])];
save(tagPath,tag);
save(data+'tags/item/tofustones.json',{values:ids.slice(0,4).map(ns)});
function recipe(input,output,count,pattern) {
    const name=output+(pattern?'':'_from_stonecutting');
    const result={id:ns(output),count};
    save(data+'recipe/'+name+'.json',pattern?
        {type:'minecraft:crafting_shaped',category:'building',pattern,key:{'#':input},result}:
        {type:'minecraft:stonecutting',ingredient:input,result});
    save(data+'advancement/recipes/building_blocks/'+name+'.json',{
        parent:'minecraft:recipes/root',criteria:{
            material:{trigger:'minecraft:inventory_changed',conditions:{items:[{items:input}]}},
            known:{trigger:'minecraft:recipe_unlocked',conditions:{recipe:ns(name)}}},
        requirements:[['material','known']],rewards:{recipes:[ns(name)]}});
}
const rocks='#'+ns('tofustones');
recipe(rocks,brick,4,['##','##']);
recipe(ns(brick),cut,4,['##','##']);
recipe(ns(brick),slab,6,['###']);
recipe(ns(brick),stairs,4,['#  ','## ','###']);
recipe(rocks,brick,1);
for (const id of [cut,slab,stairs]) recipe(ns(brick),id,id===slab?2:1);
