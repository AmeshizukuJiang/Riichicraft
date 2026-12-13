// Run from the repository root with Node 22+. Original rice-country artwork.
import {mkdirSync,readFileSync,writeFileSync} from 'node:fs';
import {sprite} from './pixel-sprite.mjs';
const root='src/main/resources/',a=root+'assets/riichicraft/',d=root+'data/riichicraft/';
const ns=x=>'riichicraft:'+x;
const read=file=>JSON.parse(readFileSync(file+'.json','utf8'));
function save(file,value){
    mkdirSync(file.slice(0,file.lastIndexOf('/')),{recursive:true});
    writeFileSync(file+'.json',JSON.stringify(value,null,2)+'\n');
}
const bank='golden_bank',silt='paddy_silt',wild='wild_rice',sedge='river_sedge',iris='water_iris';
const nursery='rice_nursery',crop='rice_crop',grain='rice_grain',seed='rice_seedling';
const names={golden_bank:'金穗田埂土',paddy_silt:'水田淤泥',wild_rice:'野生稻',river_sedge:'河岸薹草',
    water_iris:'水鸢尾',rice_nursery:'育秧苗床',rice_crop:'水稻',rice_grain:'稻谷',rice_seedling:'水稻秧苗'};
for(const code of ['en_us','zh_cn']){
    const file=a+'lang/'+code,dict=read(file);
    for(const id of Object.keys(names))for(const kind of ['item','block']){
        if(kind==='item'?[wild,nursery,crop].includes(id):[grain,seed].includes(id))continue;
        dict[kind+'.riichicraft.'+id]=code==='zh_cn'?names[id]:id.replaceAll('_',' ').replace(/\b\w/g,c=>c.toUpperCase());
    }
    save(file,dict);
}
for(const id of ['golden_fields','canal_paddies']){
    const file=d+'worldgen/biome/regions/rice/'+id,biome=read(file);
    biome.effects.water_color=id==='golden_fields'?'#559b98':'#438f94';
    biome.features=Array.from({length:9},()=>[]);
    biome.features[8]=[ns('rice_channels')];
    save(file,biome);
}
save(d+'worldgen/configured_feature/rice_channels',{type:ns('rice_channels'),config:{}});
save(d+'worldgen/placed_feature/rice_channels',{feature:ns('rice_channels'),placement:[]});
for(const [tag,ids] of [['mineable/shovel',[bank,silt]],['crops',[nursery,crop]]]){
    const file=root+'data/minecraft/tags/block/'+tag;
    const values=tag==='crops'?read(file).values:[];
    save(file,{values:[...new Set([...values,...ids.map(ns)])]});
}
function tile(id,colors){
    sprite('block/'+id,s=>{
        for(let y=0;y<16;y++)for(let x=0;x<16;x++){
            const n=((x*313+y*233+x*y*29)^((y+11)*107))%100;
            s(x,y,colors[n<6?0:n<29?1:n<82?2:3]);
        }
    });
}
for(const id of [bank,silt]){
    const grass=id===bank;
    tile(id+'_top',grass?'sutg':'FBHM');
    tile(id+'_bottom',grass?'FMMB':'FBHH');
    sprite('block/'+id+'_side',s=>{
        for(let x=0;x<16;x++)for(let y=0;y<16;y++){
            const n=(x*91+y*17+x*y*5)%13;
            const top=y<2+(x*5%4);
            s(x,y,(top?(grass?'stgt':'BHMM'):(grass?'BMMF':'FHBB'))[n%4]);
        }
    });
    save(a+'models/block/'+id,{parent:'minecraft:block/cube_bottom_top',textures:{
        top:ns('block/'+id+'_top'),bottom:ns('block/'+id+'_bottom'),side:ns('block/'+id+'_side')}});
}
function rice(s,age,young=false){
    const height=young?3+age:5+Math.floor(age*1.45);
    for(const [x,bend] of [[3,-1],[7,1],[11,-1],[13,1]]){
        const h=height-(x===7?0:x%3);
        for(let i=0;i<h;i++){
            const dx=i>h-4?bend:0;
            s(x+dx,15-i,age>=6&&!young?(i%2?'t':'u'):(i%3?'b':'c'));
            if(i%4===1 && i+2<h){
                const dir=i%8===1?1:-1;
                s(x+dir,14-i,age>=6&&!young?'u':'d');
                s(x+dir*2,13-i,age>=6&&!young?'v':'c');
            }
        }
        if(young && age===7) s(x+bend-1,16-h,'de','ec');
        if(!young&&age>=5){
            const y=16-h;
            const head=age===7?['po','op','no','p.']:age===6?['uv','tu','u.']:['cd','dc'];
            s(x+bend-1,y,...head);
        }
    }
}
sprite('block/'+wild,s=>rice(s,7));
sprite('block/'+sedge,s=>s(1,4,'......d','..c...c....d','..b...c..dc','d..c..b..b..c','.c.b..b.cb.c','..cac.b.b.b.c','..babcb.bbc..d','...babcabb..c','cc..baabbb.c.','..c.baaabbc..','...cbaaaaab..','....baaaaa...'));
sprite('block/'+iris,s=>s(1,1,'......x','...P.xwP..x','...VPwPxPPV','....VPqPV','..c...b....d','..bc..b..cc','...b..b..b..c','d..bc.b.cb.c','.c..b.b.bbc','..babcb.bb..d','...babcabb.c','...cbaabbbc','....baaaab','....baaaa','.....aaa'));
sprite('item/'+grain,s=>s(2,2,'........po','...qp..pon','..pon..on','..on..nm..qp','.nm..qp..pon','....pon..on','qp..on..nm','pon.nm..qp','on.....pon','m..qp..on','..pon.nm','..on','.nm'));
sprite('item/'+seed,s=>s(1,1,'......e','...d..d....e','...c..c..ed','d..bc.b..c','cd..c.b.cb..d','.bc.b.b.b..c','..b.bcb.bcb','...c.bcbab','...bbaabb','....ouuo','....nmmn','....bbb','...uvuvt','..uv.t.v','..t..u'));
for(const id of [bank,silt,wild,sedge,iris]){
    save(a+'blockstates/'+id,{variants:{'':{model:ns('block/'+id)}}});
    if(![bank,silt].includes(id))save(a+'models/block/'+id,{parent:'minecraft:block/cross',textures:{cross:ns('block/'+id)}});
}
for(const id of [nursery,crop]){
    const variants={};
    for(let age=0;age<=7;age++){
        const name='block/'+id+'_'+age;
        sprite(name,s=>rice(s,age,id===nursery));
        save(a+'models/'+name,{parent:'minecraft:block/crop',textures:{crop:ns(name)}});
        variants['age='+age]={model:ns(name)};
    }
    save(a+'blockstates/'+id,{variants});
}
for(const id of [bank,silt,sedge,iris,grain,seed]){
    const solid=[bank,silt].includes(id);
    save(a+'items/'+id,{model:{type:'minecraft:model',model:ns((solid?'block/':'item/')+id)}});
    if(!solid)save(a+'models/item/'+id,{parent:'minecraft:item/generated',textures:{layer0:ns(([iris,sedge].includes(id)?'block/':'item/')+id)}});
}
const entry=(id,count)=>({type:'minecraft:item',name:ns(id),...count&&{functions:[{function:'minecraft:set_count',count}]}});
for(const id of [bank,silt,wild,sedge,iris,nursery,crop]){
    const mature={condition:'minecraft:block_state_property',block:ns(id),properties:{age:'7'}};
    const drop=id===nursery||id===crop?{type:'minecraft:alternatives',children:[
        {...(id===nursery?entry(seed,2):entry(grain,{type:'minecraft:uniform',min:2,max:4})),conditions:[mature]},
        entry(id===nursery?grain:seed)]}:entry(id===wild?grain:id);
    save(d+'loot_table/blocks/'+id,{type:'minecraft:block',pools:[{rolls:1,entries:[drop]}],functions:[{function:'minecraft:explosion_decay'}]});
}
