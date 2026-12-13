// Run node tools/generate-silkbirch.mjs. All artwork is drawn here; models use vanilla parents.
import {readFileSync,writeFileSync,mkdirSync} from 'node:fs';
import {sprite} from './pixel-sprite.mjs';
const root='src/main/resources/',a=root+'assets/riichicraft/',d=root+'data/riichicraft/';
const ns=x=>'riichicraft:'+x, wood=x=>'silkbirch_'+x, tex=x=>ns('block/'+x);
function save(file,obj) {
    mkdirSync(file.slice(0,file.lastIndexOf('/')),{recursive:true});
    writeFileSync(file+'.json',JSON.stringify(obj,null,2)+'\n');
}
const labels={log:'原木',wood:'木',stripped_log:'去皮原木',stripped_wood:'去皮木',planks:'木板',
    stairs:'木楼梯',slab:'木台阶',fence:'木栅栏',fence_gate:'木栅栏门',door:'木门',trapdoor:'木活板门',
    pressure_plate:'木压力板',button:'木按钮',sapling:'树苗',leaves:'树叶',shelf:'木置物架',sign:'木告示牌',
    hanging_sign:'木悬挂式告示牌',wall_sign:'木墙上的告示牌',wall_hanging_sign:'木墙上的悬挂式告示牌'};
const details={indigo_curtain:'靛蓝暖帘',soy_emblem:'豆纹招牌',woven_basket:'竹编筐',tofu_rack:'豆腐晾架'};
const ids=[...Object.keys(labels).map(wood),...Object.keys(details)];
const dirs=['north','east','south','west'];
const ref=(id,y=0,x=0,lock=false)=>({model:tex(id),...y&&{y},...x&&{x},...lock&&{uvlock:true}});
const states=(id,variants)=>save(a+'blockstates/'+id,{variants});
const model=(id,parent,textures)=>save(a+'models/block/'+id,{parent:'minecraft:block/'+parent,textures});
for(const lang of ['zh_cn','en_us']){
    const file=a+'lang/'+lang,dict=JSON.parse(readFileSync(file+'.json'));
    for(const id of ids){
        const suffix=id.slice(10),label=labels[suffix];
        const zh=details[id]??(label.startsWith('去皮')?'去皮绢桦'+label.slice(2):'绢桦'+label);
        dict['block.riichicraft.'+id]=lang==='zh_cn'?zh:id.replace('silkbirch_stripped','stripped_silkbirch').replaceAll('_',' ').replace(/\b\w/g,c=>c.toUpperCase());
    }
    dict['tag.item.riichicraft.silkbirch_logs']=lang==='zh_cn'?'绢桦原木类':'Silkbirch Logs';
    save(file,dict);
}
function tile(name,fn){
    sprite('block/'+name,stamp=>{
        for(let y=0;y<16;y++)for(let x=0;x<16;x++){
            const n=((x*997+y*773+x*y*37)^((y+13)*231))%97;
            stamp(x,y,fn(x,y,n));
        }
    });
}
const plank=(x,y,n)=> y%4===3?'u':(x+4*Math.floor(y/4))%16===0?'t':n<15?'q':y%4===0?'w':'v';
const frame=(x,y,n)=>x===0||x===15||y===0||y===15?'m':x%5===0||y%5===0?'o':plank(x,y,n);
for(const k of ['planks','shelf','sign','hanging_sign'])tile(wood(k),plank);
tile(wood('log'),(x,y,n)=>n<5?'t':(x*3+Math.floor(y/6))%7===0?'u':n<38?'v':'w');
tile(wood('stripped_log'),(x,y,n)=>x%6===0?'u':n<12?'q':'v');
for(const k of ['log','stripped_log'])tile(wood(k+'_top'),(x,y,n)=>{
    const r=Math.max(Math.abs(x-7.5),Math.abs(y-7.5));
    return r>6?'w':r%3<1?'u':n<18?'q':'v';
});
tile(wood('leaves'),(x,y,n)=>n<12?'.':n<28?'b':n<63?'c':n<89?'d':'e');
tile(wood('trapdoor'),(x,y,n)=>x%5 && y%5?'.':frame(x,y,n));
tile(wood('door_top'),(x,y,n)=>x>1&&x<14&&y>1&&y<14&&x%5&&y%5?'.':frame(x,y,n));
tile(wood('door_bottom'),frame);
sprite('block/'+wood('sapling'),s=>s(2,1,'.....dd.....','....deec....','..ddcddd.cc.','.ceeddccdec.','.bcddbccdc..','..bcbbubc...','......u..dd.','..cdd.u.ced.','..bdccvccb..','....bcu.....','......u.....','.....uv.....','.....uv.....','....uvvu....','...uu..uu...'));
const pl=tex(wood('planks')), boards={bottom:pl,side:pl,top:pl};
for(const k of ['log','stripped_log','wood','stripped_wood']){
    const id=wood(k),side=tex(wood(k.replace('wood','log')));
    const textures={side,end:k.endsWith('wood')?side:side+'_top'};
    model(id,'cube_column',textures);
    model(id+'_horizontal','cube_column_horizontal',textures);
    states(id,{'axis=y':ref(id),'axis=x':ref(id+'_horizontal',90,90),'axis=z':ref(id+'_horizontal',0,90)});
}
for(const k of ['leaves','planks','sapling']){
    const id=wood(k);
    model(id,k==='sapling'?'cross':'cube_all',{[k==='sapling'?'cross':'all']:tex(id)});
    states(id,{'':ref(id)});
}
model(wood('slab'),'slab',boards);
model(wood('slab_top'),'slab_top',boards);
states(wood('slab'),{'type=bottom':ref(wood('slab')),'type=top':ref(wood('slab_top')),'type=double':ref(wood('planks'))});
for(const suffix of ['','_inner','_outer'])model(wood('stairs'+suffix),suffix?suffix.slice(1)+'_stairs':'stairs',boards);
save(a+'blockstates/'+wood('stairs'),JSON.parse(readFileSync(a+'blockstates/tofu_brick_stairs.json','utf8').replaceAll('tofu_brick_stairs',wood('stairs'))));
for(const k of ['pressure_plate','pressure_plate_down','button','button_pressed','button_inventory','fence_inventory','fence_side','fence_post'])
    model(wood(k),k==='pressure_plate'?'pressure_plate_up':k,{texture:pl});
states(wood('pressure_plate'),{'powered=false':ref(wood('pressure_plate')),'powered=true':ref(wood('pressure_plate_down'))});
const fence=[{apply:ref(wood('fence_post'))}],gate={},trap={},door={},button={},shelf=[],wall={},wallH={};
for(const [i,f] of dirs.entries()){
    const y=i*90;
    fence.push({when:{[f]:'true'},apply:ref(wood('fence_side'),y,0,true)});
    wall['facing='+f]=ref(wood('wall_sign'),(y+180)%360);
    wallH['facing='+f]=ref(wood('wall_hanging_sign'),(y+180)%360);
    for(const open of [false,true]){
        for(const inWall of [false,true]){
            const k='fence_gate'+(inWall?'_wall':'')+(open?'_open':'');
            if(!i)model(wood(k),'template_'+k,{texture:pl});
            gate['facing='+f+',in_wall='+inWall+',open='+open]=ref(wood(k),(y+180)%360,0,true);
        }
        for(const half of ['top','bottom']){
            const k=open?'open':half;
            if(!i)model(wood('trapdoor_'+k),'template_orientable_trapdoor_'+k,{texture:tex(wood('trapdoor'))});
            trap['facing='+f+',half='+half+',open='+open]=ref(wood('trapdoor_'+k),(y+(open&&half==='top'?180:0))%360,open&&half==='top'?180:0);
            for(const hinge of ['left','right']){
                const key='door_'+half+'_'+hinge+(open?'_open':'');
                if(!i)model(wood(key),key,{bottom:tex(wood('door_bottom')),top:tex(wood('door_top'))});
                door['facing='+f+',half='+(half==='top'?'upper':'lower')+',hinge='+hinge+',open='+open]=ref(wood(key),(y+270+(open?(hinge==='left'?90:-90):0))%360);
            }
        }
        for(const face of ['wall','floor','ceiling'])
            button['face='+face+',facing='+f+',powered='+open]=ref(wood(open?'button_pressed':'button'),(y+(face==='ceiling'?180:0))%360,{wall:90,floor:0,ceiling:180}[face],face==='wall');
    }
    for(const type of ['body','left','right','center','unconnected','unpowered','inventory']){
        const id=wood('shelf'+(type==='body'?'':'_'+type));
        if(!i)model(id,'template_shelf_'+type,{all:tex(wood('shelf')),particle:tex(wood('stripped_log'))});
        if(type==='inventory')continue;
        const when={facing:f};
        if(type!=='body')when.powered=String(type!=='unpowered');
        if(!['body','unpowered'].includes(type))when.side_chain=type;
        shelf.push({when,apply:ref(id,y)});
    }
}
for(const [k,v] of Object.entries({door,button,fence_gate:gate,trapdoor:trap,wall_sign:wall,wall_hanging_sign:wallH}))states(wood(k),v);
for(const [k,multipart] of Object.entries({shelf,fence}))save(a+'blockstates/'+wood(k),{multipart});
for(const kind of ['sign','hanging_sign']){
    const variants={},textures={all:tex(wood(kind)),particle:pl};
    model(wood('wall_'+kind),'template_wall_'+kind,textures);
    for(const attached of kind==='sign'?[false]:[false,true])for(let r=0;r<16;r++){
        const k=kind+(attached?'_attached':'')+'_rot_'+r%4;
        if(r<4)model(wood(k),'template_'+(attached?'attached_':'')+kind+'_rot_'+r%4,textures);
        variants[(kind==='sign'?'':'attached='+attached+',')+'rotation='+r]=ref(wood(k),Math.floor(r/4)*90);
    }
    states(wood(kind),variants);
}

tile('indigo_curtain',(x,y,n)=>y===1||y===14?'v':x%5===0?'i':n<40?'j':'z');
tile('soy_emblem',(x,y,n)=>x===0||x===15||y===0||y===15?'m':
    (y===3||y===8||y===13)&&x>2&&x<13||y===5&&x>3&&x<12||y>=5&&y<=8&&(x===4||x===11)
    ||(y===10||y===11)&&(x===5||x===10)?'w':'h');
tile('woven_basket',(x,y,n)=>y%5===0?'m':(x+(y%2)*2)%4===0?'n':n<52?'o':'p');
tile('tofu_rack',plank);
const shapes={
    indigo_curtain:[[0,14,7,16,16,9,'woven_basket'],[0,2,7,7,14,8],[8,1,7,16,14,8]],
    soy_emblem:[[0,0,7,16,16,9]],
    woven_basket:[[1,0,1,15,2,15],[1,2,1,3,10,15],[13,2,1,15,10,15],[3,2,1,13,10,3],[3,2,13,13,10,15]],
    tofu_rack:[[0,8,0,16,10,16,'woven_basket']]
};
for(const x of [1,10])for(const z of [1,10]){
    shapes.tofu_rack.push([x,10,z,x+5,13,z+5,'silken_tofustone']);
    shapes.tofu_rack.push([x+1,0,z+1,x+3,8,z+3]);
}
for(const [id,boxes] of Object.entries(shapes)){
    const textures={particle:tex(id)};
    const elements=boxes.map(([x,y,z,X,Y,Z,t=id])=>{
        textures[t]=tex(t);
        const faces={};
        for(const side of [...dirs,'up','down'])faces[side]={texture:'#'+t,uv:[0,0,16,16]};
        return {from:[x,y,z],to:[X,Y,Z],faces};
    });
    save(a+'models/block/'+id,{parent:'minecraft:block/block',textures,elements});
    states(id,Object.fromEntries(dirs.map((f,i)=>['facing='+f,ref(id,i*90)])));
}
const logs=['log','wood','stripped_log','stripped_wood'];
for(const type of ['item','block']){
    const tags={logs_that_burn:logs,planks:['planks'],saplings:['sapling'],leaves:['leaves'],fence_gates:['fence_gate']};
    for(const k of ['button','pressure_plate','stairs','slab','door','trapdoor','fence','shelf'])
        tags['wooden_'+(k==='shelf'?'shelves':k+'s')]=[k];
    if(type==='block')Object.assign(tags,{standing_signs:['sign'],wall_signs:['wall_sign'],ceiling_hanging_signs:['hanging_sign'],wall_hanging_signs:['wall_hanging_sign']});
    else Object.assign(tags,{signs:['sign'],hanging_signs:['hanging_sign']});
    for(const [key,list] of Object.entries(tags))save(root+'data/minecraft/tags/'+type+'/'+key,{values:list.map(x=>ns(wood(x)))});
}
const axe=root+'data/minecraft/tags/block/mineable/axe',existing=JSON.parse(readFileSync(axe+'.json'));
existing.values=[...new Set([...existing.values,...Object.keys(details).map(ns)])];
save(axe,existing);
function recipe(out,pattern,key,count=1){
    const id=ns(out),result={id,count};
    const obj=pattern?{type:'minecraft:crafting_shaped',key,pattern,result}:{type:'minecraft:crafting_shapeless',ingredients:[key],result};
    save(d+'recipe/'+out,obj);
    const material=pattern?Object.values(key)[0]:key;
    save(d+'advancement/recipes/building_blocks/'+out,{parent:'minecraft:recipes/root',criteria:{
        input:{trigger:'minecraft:inventory_changed',conditions:{items:[{items:material}]}}
    },rewards:{recipes:[id]}});
}
const W=ns(wood('planks')),S='minecraft:stick',L=ns(wood('stripped_log'));
save(d+'tags/item/silkbirch_logs',{values:logs.map(k=>ns(wood(k)))});
recipe(wood('planks'),null,'#riichicraft:silkbirch_logs',4);
recipe(wood('button'),null,W);
for(const prefix of ['','stripped_'])recipe(wood(prefix+'wood'),['WW','WW'],{W:ns(wood(prefix+'log'))},3);
for(const [k,p,c] of [['stairs',['W  ','WW ','WWW'],4],['slab',['WWW'],6],['door',['WW','WW','WW'],3],['trapdoor',['WWW','WWW'],2],['pressure_plate',['WW'],1]])
    recipe(wood(k),p,{W},c);
recipe(wood('fence'),['WSW','WSW'],{W,S},3);
recipe(wood('fence_gate'),['SWS','SWS'],{W,S});
recipe(wood('sign'),['WWW','WWW',' S '],{W,S},3);
recipe(wood('hanging_sign'),['C C','LLL','LLL'],{L,C:'minecraft:iron_chain'},6);
recipe(wood('shelf'),['LLL','   ','LLL'],{L},6);
recipe('indigo_curtain',['SSS','BBB'],{S,B:'minecraft:blue_wool'},3);
recipe('woven_basket',['B B','BBB'],{B:'minecraft:bamboo'});
recipe('soy_emblem',[' D ','WWW'],{D:ns('dry_soybean'),W});
recipe('tofu_rack',['TT','WW','SS'],{T:ns('firm_tofu'),W,S});
for(const id of ids){
    const k=id.slice(10);
    const entry={type:'minecraft:item',name:ns(id.replace('wall_',''))};
    if(k==='door')entry.conditions=[{condition:'minecraft:block_state_property',block:ns(id),properties:{half:'lower'}}];
    if(k==='slab')entry.functions=[{function:'minecraft:set_count',count:2,conditions:[{condition:'minecraft:block_state_property',block:ns(id),properties:{type:'double'}}]}];
    let drop=entry;
    if(k==='leaves'){
        entry.conditions=[{condition:'minecraft:any_of',terms:[{condition:'minecraft:match_tool',predicate:{items:'minecraft:shears'}},
            {condition:'minecraft:match_tool',predicate:{predicates:{'minecraft:enchantments':[{enchantments:'minecraft:silk_touch',levels:{min:1}}]}}}]}];
        drop={type:'minecraft:alternatives',children:[entry,{type:'minecraft:item',name:ns(wood('sapling')),conditions:[{condition:'minecraft:random_chance',chance:0.08}]}]};
    }
    save(d+'loot_table/blocks/'+id,{type:'minecraft:block',pools:[{rolls:1,conditions:[{condition:'minecraft:survives_explosion'}],entries:[drop]}]});
    if(k.startsWith('wall_'))continue;
    let item=tex(id+(['shelf','fence','button'].includes(k)?'_inventory':k==='trapdoor'?'_bottom':''));
    if(['sapling','door','sign','hanging_sign'].includes(k)){
        const layer0=tex(k==='door'?id+'_bottom':id);
        save(a+'models/item/'+id,{parent:'minecraft:item/generated',textures:{layer0}});
        item=ns('item/'+id);
    }
    save(a+'items/'+id,{model:{type:'minecraft:model',model:item}});
}
