// Node 24, run at project root. All sprites are original pixel drawings.
import {mkdirSync,readFileSync,writeFileSync} from 'node:fs';
import {crc32,deflateSync} from 'node:zlib';
const root='src/main/resources/',data=root+'data/riichicraft/',assets=root+'assets/riichicraft/';
const ns=id=>'riichicraft:'+id;
const read=p=>JSON.parse(readFileSync(p,'utf8'));
function save(path,value) {
    mkdirSync(path.slice(0,path.lastIndexOf('/')),{recursive:true});
    writeFileSync(path,Buffer.isBuffer(value)?value:JSON.stringify(value,null,2)+'\n');
}
const wild='wild_soybean',flower='silk_blossom',grass='ivory_grass',crop='soybean_crop';
const seed='dry_soybean',green='green_soybean',pod='soybean_pod';
const herbs=[wild,flower,grass];
const names={
    wild_soybean:'野生大豆',silk_blossom:'绢白花',ivory_grass:'浅穗草',soybean_crop:'大豆植株',
    dry_soybean:'干大豆',green_soybean:'青豆',soybean_pod:'大豆荚'
};
for(const code of ['zh_cn','en_us']){
    const path=assets+'lang/'+code+'.json',dict=read(path);
    for(const kind of ['item','block']) for(const id of kind==='item'?[seed,pod,green,flower,grass]:[...herbs,crop])
        dict[kind+'.riichicraft.'+id]=code==='zh_cn'?names[id]:
            id.replaceAll('_',' ').replace(/\b[a-z]/g,c=>c.toUpperCase());
    save(path,dict);
}

// Keep attempts inside the current chunk and check the actual supporting block at fuzzy biome edges.
for(const id of herbs)save(data+'worldgen/configured_feature/'+id+'.json',{
    type:'minecraft:simple_block',config:{to_place:{type:'minecraft:simple_state_provider',state:{Name:ns(id)}}}});
function place(id,count,suffix='') {
    const key=id+suffix;
    save(data+'worldgen/placed_feature/'+key+'.json',{feature:ns(id),placement:[
        {type:'minecraft:count',count},{type:'minecraft:in_square'},
        {type:'minecraft:heightmap',heightmap:'WORLD_SURFACE_WG'},
        {type:'minecraft:biome'},
        {type:'minecraft:block_predicate_filter',predicate:{type:'minecraft:matching_blocks',
            offset:[0,-1,0],blocks:[ns('silken_tofustone'),ns('golden_tofustone')]}}
    ]});
    return ns(key);
}
const flowers=place(flower,5),grasses=place(grass,19);
for(const [biome,count] of [['silken_hills',3],['pod_meadow',12]]) {
    const path=data+'worldgen/biome/regions/tofu/'+biome+'.json',definition=read(path);
    while(definition.features.length<10)definition.features.push([]);
    const feature=place(wild,count,'_'+biome),stage=definition.features[9];
    definition.features[9]=[...new Set([...stage,feature,flowers,grasses])];
    save(path,definition);
}

function pool(id,count=1,conditions=[]) {
    return {rolls:1,conditions,entries:[{type:'minecraft:item',name:ns(id),
        functions:count===1?[]:[{function:'minecraft:set_count',count}]}]};
}
const mature={condition:'minecraft:block_state_property',block:ns(crop),properties:{age:'7'}};
for(const [id,pools] of [[flower,[pool(flower)]],[grass,[pool(grass)]],[wild,[pool(seed),pool(pod)]],
        [crop,[pool(seed),pool(pod,{type:'minecraft:uniform',min:2,max:4},[mature])]]])
    save(data+'loot_table/blocks/'+id+'.json',{type:'minecraft:block',pools,functions:[{function:'minecraft:explosion_decay'}]});
save(root+'data/minecraft/tags/block/crops.json',{values:[ns(crop)]});
for(const [id,input,out,recipe] of [
    ['green_soybeans_from_pod',pod,green,{type:'minecraft:crafting_shapeless',ingredients:[ns(pod)],result:{count:2}}],
    ['dry_soybean_from_smelting',green,seed,{type:'minecraft:smelting',ingredient:ns(green),experience:0.1,
        cookingtime:100,category:'food',result:{count:1}}]
]){
    recipe.result.id=ns(out);
    save(data+'recipe/'+id+'.json',recipe);
    save(data+'advancement/recipes/misc/'+id+'.json',{parent:'minecraft:recipes/root',criteria:{
        has_input:{trigger:'minecraft:inventory_changed',conditions:{items:[{items:ns(input)}]}},
        known:{trigger:'minecraft:recipe_unlocked',conditions:{recipe:ns(id)}}},
        requirements:[['has_input','known']],rewards:{recipes:[ns(id)]}});
}

const model=id=>({model:ns('block/'+id)});
for(const id of herbs) {
    save(assets+'blockstates/'+id+'.json',{variants:{'':model(id)}});
    save(assets+'models/block/'+id+'.json',{parent:'minecraft:block/cross',textures:{cross:ns('block/'+id)}});
}
const variants={};
for(let age=0;age<8;age++) {
    const id=crop+'_'+age;
    variants['age='+age]=model(id);
    save(assets+'models/block/'+id+'.json',{parent:'minecraft:block/crop',textures:{crop:ns('block/'+id)}});
}
save(assets+'blockstates/'+crop+'.json',{variants});
for(const id of [flower,grass,seed,pod,green]) {
    save(assets+'items/'+id+'.json',{model:{type:'minecraft:model',model:ns('item/'+id)}});
    save(assets+'models/item/'+id+'.json',{parent:'minecraft:item/generated',
        textures:{layer0:ns(([flower,grass].includes(id)?'block/':'item/')+id)}});
}

function word(n){const b=Buffer.alloc(4);b.writeUInt32BE(n);return b;}
function chunk(tag,data){
    const bytes=Buffer.concat([Buffer.from(tag),data]);
    return Buffer.concat([word(data.length),bytes,word(crc32(bytes))]);
}
const palette={a:'365631',b:'588139',c:'89ac49',d:'bada71',e:'e5ef96',
    m:'7f582d',n:'b68441',o:'dfae54',p:'ffdb7c',q:'fff4b9',
    s:'817d49',t:'aaa85e',u:'d1cd83',v:'f6ecab',w:'fffdf1',x:'d2c3d8'};
function sprite(path,draw){
    const raw=Buffer.alloc(16*65);
    function stamp(x,y,...rows) {
        rows.forEach((row,j)=>[...row].forEach((c,i)=>{
            if(c==='.'||x+i<0||x+i>=16||y+j<0||y+j>=16)return;
            raw.writeUInt32BE(parseInt(palette[c]+'ff',16),(y+j)*65+1+4*(x+i));
        }));
    }
    draw(stamp);
    save(assets+'textures/'+path+'.png',Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),
        chunk('IHDR',Buffer.concat([word(16),word(16),Buffer.from([8,6,0,0,0])])),
        chunk('IDAT',deflateSync(raw)),chunk('IEND',Buffer.alloc(0))]));
}
sprite('block/'+grass,s=>s(0,3,'..........v','.....u...vu','....uv....t..u','.....t..u.t.u','..u...t.t.t.t.v',
    '...u..t.t.t.tu','u..t..t.t.t.t..u','.t..t.stt.ttt.u','..tu.tstt.st.t','...tt.stststts','....tstsstsst','.....sstssst','......sssss'));
sprite('block/'+flower,s=>s(1,1,'........ww','.......wwww','......wwpqww','.......woxw','..ww....xb','wwwww....b..d',
    '.wpwx...bc.dc','.xox..d.b.cb','...b..cbba','....b..ba..dc','dc...b.ba.dca','.cbb..babba','...bbaaa','.....baa','......aa'));
function soybean(s,age){
    const y=[13,11,9,7,6,4,3,2][age], ripe=age===7;
    const ink=str=>ripe?str.replace(/[abcde]/g,c=>'mnopq'['abcde'.indexOf(c)]):str;
    const leaf=(x,h,...rows)=>s(x,h,...rows.map(ink));
    for(let j=y;j<16;j++)leaf(7,j,'ab');
    if(age>=2)leaf(2,y+4,'ddc.....cdd','ccbba.abbcc','.bbaababba');
    if(age>=4)leaf(3,y+7,'ccb....dcc','.bbba.bba','...aaaa');
    leaf(3,y,'dc.....cd','ccb...bcc','.bba.abb','...bab');
    if(age>0)leaf(6,y-1,'.dd','ccb','ba');
    if(age>=5) s(3,y+2,'wx.......w','.x......x');
    if(age>=6){
        s(4,y+5,'.a....a','cd...dc','bc...cb','ab...ba','.a...a');
        if(ripe)s(8,5,'...m','..po','..on','.po','.om','nm');
    }
}
for(let i=0;i<8;i++)sprite('block/'+crop+'_'+i,s=>soybean(s,i));
sprite('block/'+wild,s=>{soybean(s,6);s(3,6,'..m','.pm','.on','po','nm');});
sprite('item/'+pod,s=>s(1,1,'...........aa','..........ab','........abda','.......aceda','......abcda','.....acdcba','....abedba','...abcdbba','..acdcbaa','.abedbaa','acdcbaa','bcbaa','aaa'));
for(const [id,colours] of [[seed,'mnopq'],[green,'abcde']])sprite('item/'+id,s=>{
    const rows=['....aaaa','..aabbcba','.abdeeedba','abdeeddccba','acddddcccba','acddcbaacba','abccbaaccba','.abbabccba','..abbbbba','...aaaaa'];
    s(2,3,...rows.map(r=>r.replace(/[abcde]/g,c=>colours['abcde'.indexOf(c)])));
});
