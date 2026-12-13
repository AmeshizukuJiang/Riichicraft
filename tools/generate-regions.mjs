// Run from the project root with node tools/generate-regions.mjs.
// Each row gives one theme, its map colour and the two local biome variants.
import {existsSync, readFileSync, writeFileSync, mkdirSync} from 'node:fs';
const themes = [
 ['salt','盐白滩涂','light_gray','cdd1cc','mirror_lake','镜面盐湖','silver_shoals','银白沙洲'],
 ['harbour','雾海渔湾','blue','315891','mist_bay','晨雾海湾','black_reef','黑礁海岸'],
 ['rice','稻浪水乡','yellow','eac34d','golden_fields','金穗平原','canal_paddies','千渠水田'],
 ['lotus','莲浮菱荡','pink','ed9ab6','lotus_lake','千莲浅湖','reed_marsh','青芦荡'],
 ['tofu','豆腐白丘','white','faf4dd','silken_hills','白绢丘陵','pod_meadow','金荚原野'],
 ['porcelain','青瓷窑谷','cyan','48b5bd','clay_valley','瓷土河谷','glaze_bluffs','青釉断崖'],
 ['dye','染霞花原','magenta','cb54a6','indigo_fields','靛蓝花海','madder_slopes','茜红坡地'],
 ['amber','蜜糖琥珀林','orange','e78029','honey_grove','蜜源花林','sugar_hills','糖晶丘陵'],
 ['fungus','菌伞湿林','purple','914fc4','parasol_woods','巨伞森林','spore_hollow','幽光菌谷'],
 ['lacquer','漆木幽森','black','253238','lacquer_woods','漆树林','resin_valley','树脂谷'],
 ['maple','枫栗秋山','red','bb3935','maple_hills','绯枫山林','chestnut_hills','栗实丘陵'],
 ['tea','茶雾竹岭','green','387347','bamboo_sea','幽篁竹海','cloud_tea_slopes','云间茶坡'],
 ['copper','赤铜矿岭','brown','8d5537','copper_peak','赤铜山','basalt_ravine','玄岩矿谷'],
 ['wind','风鸣高原','lime','93bd48','wind_meadow','风剪草甸','sky_pasture','云上牧场'],
 ['snow','雪见温泉乡','light_blue','9cdcf4','snow_cedars','雪松山林','spring_basin','温泉盆地'],
 ['star','星落晶原','gray','66677d','star_dust_plain','星尘原野','moon_crystals','月白晶林']
];
const root='src/main/resources/', data=root+'data/riichicraft/', world=data+'worldgen/';
function read(path) { return JSON.parse(readFileSync(path,'utf8')); }
function save(path,value) {
    mkdirSync(path.slice(0,path.lastIndexOf('/')),{recursive:true});
    writeFileSync(path, JSON.stringify(value,null,2)+'\n');
}
// Surface rules are generated independently of climate placement.
function riceStrata() {
    const block=Name=>({type:'minecraft:block',result_state:{Name}});
    const when=(if_true,then_run)=>({type:'minecraft:condition',if_true,then_run});
    const depth=offset=>({type:'minecraft:stone_depth',surface_type:'floor',offset,
        add_surface_depth:false,secondary_depth_range:0});
    return {type:'minecraft:sequence',sequence:[
        when(depth(0),{type:'minecraft:sequence',sequence:[
            when({type:'minecraft:biome',biome_is:['riichicraft:regions/rice/canal_paddies']},block('riichicraft:paddy_silt')),
            block('riichicraft:golden_bank')
        ]}),
        when(depth(2),block('minecraft:clay')),
        block('minecraft:stone')
    ]};
}

function tofuStrata() {
    const stone=name=>({type:'minecraft:block',result_state:{Name:'riichicraft:'+name+'_tofustone'}});
    const when=(if_true,then_run)=>({type:'minecraft:condition',if_true,then_run});
    const depth=offset=>({type:'minecraft:stone_depth',surface_type:'floor',offset,
        add_surface_depth:false,secondary_depth_range:0});
    return {type:'minecraft:sequence',sequence:[
        when(depth(0),{type:'minecraft:sequence',sequence:[
            when({type:'minecraft:biome',biome_is:['riichicraft:regions/tofu/pod_meadow']},stone('golden')),
            stone('silken')
        ]}),
        when(depth(5),stone('layered')),
        stone('dense')
    ]};
}

const ns='riichicraft:', terrain=ns+'terrain_test/';
const dimension=read(data+'dimension/terrain_test.json');
const settings=read(world+'noise_settings/terrain_test.json');
const [bedrock]=settings.surface_rule.sequence;
const fallback=settings.surface_rule.sequence.at(-1);
const entries=[], rules=[], palette=[];
for (const column of [0,2,3]) {
    if (new Set(themes.map(row=>row[column])).size!==themes.length)
        throw new Error('Duplicate theme, dye or map colour in column '+column);
}
const lang=['en_us','zh_cn'].map(code=>root+'assets/riichicraft/lang/'+code+'.json');
const [en,zh]=lang.map(read);
for (const dict of [en,zh]) for (const key of Object.keys(dict))
    if (/^biome\.riichicraft\.(test_region_|regions\.)/.test(key)) delete dict[key];
const title=s=>s.replaceAll('_',' ').replace(/\b[a-z]/g,x=>x.toUpperCase());
const any=[-2,2], low=n=>[-2,n], high=n=>[n,2];
// Keep every box disjoint on Minecraft's 1/10000 climate grid.
// Continentalness separates the shelf. Depth is (uninterpolated height - 80) / 64.
// Each inland elevation band has its own climate partitions.
const coast=low(-.1), inland=high(-.0999);
const marsh=low(-.04), plain=[-.0399,.22], hills=[.2201,.57], peaks=high(.5701);
const dry=low(0), wet=high(.0001);
const zones={
    salt:[coast,any,any,any,low(-.1)], harbour:[coast,any,any,any,high(-.0999)],
    rice:[inland,marsh,any,dry], lotus:[inland,marsh,any,wet],
    tofu:[inland,plain,low(-.16),dry], porcelain:[inland,plain,[-.1599,.16],dry],
    dye:[inland,plain,high(.1601),dry], amber:[inland,plain,high(.1601),wet],
    fungus:[inland,plain,low(-.16),wet], lacquer:[inland,plain,[-.1599,.16],wet],
    maple:[inland,hills,any,dry], tea:[inland,hills,any,wet],
    copper:[inland,peaks,high(.0001),dry], wind:[inland,peaks,high(.0001),wet],
    snow:[inland,peaks,low(0),wet], star:[inland,peaks,low(0),dry]
};
for (const [theme,name,dye,colour,...variants] of themes) {
    const [continentalness,depth,temperature,humidity,erosion=any]=zones[theme];
    const ids=[];
    for (const i of [0,2]) {
        const path='regions/'+theme+'/'+variants[i], biome=ns+path;
        const key='biome.riichicraft.'+path.replaceAll('/','.');
        en[key]=title(variants[i]); zh[key]=name+' · '+variants[i+1];
        ids.push(biome);
        palette.push([biome,dye,colour].join(' '));
        // Seed new files only. Each biome owns its subsequent features and effects.
        const file=world+'biome/'+path+'.json';
        if (!existsSync(file)) save(file,{
            attributes:{'minecraft:visual/sky_color':'#78a7ff'},carvers:[],downfall:0,
            effects:{water_color:'#3f76e4'},features:[],has_precipitation:false,
            spawn_costs:{},spawners:{},temperature:0.8
        });
        entries.push({biome,parameters:{temperature,humidity,continentalness,erosion,depth,
            weirdness:i===0?low(0):high(.0001),offset:0}});
    }
    save(data+'tags/worldgen/biome/regions/'+theme+'.json',{values:ids});
    rules.push({type:'minecraft:condition',if_true:{type:'minecraft:biome',biome_is:ids},
        then_run:theme==='rice'?riceStrata():theme==='tofu'?tofuStrata():{type:'minecraft:block',result_state:{Name:'minecraft:'+dye+'_concrete'}}});
}
// Verify the boxes partition the climate grid after Minecraft float quantization.
// Disjoint boxes covering the full volume leave no ambiguous or missing cells.
const axes=['temperature','humidity','continentalness','erosion','depth','weirdness'];
const quantize=value=>Math.trunc(Math.fround(Math.fround(value)*10000));
const boxes=[];
let volume=0n;
for (const {biome,parameters} of entries) {
    const box=axes.map(axis=>parameters[axis].map(quantize));
    if (box.some(([lo,hi])=>lo>hi || lo < -20000 || hi > 20000))
        throw new Error('Invalid climate bounds for '+biome);
    for (const other of boxes) {
        if (box.every(([lo,hi],i)=>other[i][0]<=hi && other[i][1]>=lo))
            throw new Error('Climate overlap at '+biome);
    }
    boxes.push(box);
    volume+=box.reduce((size,[lo,hi])=>size*BigInt(hi-lo+1),1n);
}
if (volume!==40001n**6n) throw new Error('Incomplete climate partition');

for (const [name,octave] of [['humidity',-10],['locality',-8]]) {
    save(world+'noise/terrain_test/'+name+'.json',{firstOctave:octave,amplitudes:[1,.25]});
    save(world+'density_function/terrain_test/'+name+'.json',{type:'minecraft:noise',noise:terrain+name,xz_scale:1,y_scale:0});
}
save(world+'density_function/terrain_test/elevation.json',{
    type:'minecraft:add',argument1:-1.25,argument2:{type:'minecraft:mul',argument1:0.015625,argument2:terrain+'height'}
});
Object.assign(settings.noise_router,{continents:terrain+'continentalness',vegetation:terrain+'humidity',
    erosion:terrain+'landform',depth:terrain+'elevation',ridges:terrain+'locality'});
settings.surface_rule.sequence=[bedrock,...rules,fallback];
dimension.generator.biome_source.biomes=entries;
save(data+'dimension/terrain_test.json',dimension);
save(world+'noise_settings/terrain_test.json',settings);
save(lang[0],en); save(lang[1],zh);
writeFileSync('src/gametest/resources/region-palette.txt',palette.join('\n')+'\n');
