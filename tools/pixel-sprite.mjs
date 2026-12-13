import {crc32,deflateSync} from 'node:zlib';
import {mkdirSync,writeFileSync} from 'node:fs';
const assets='src/main/resources/assets/riichicraft/';
function save(path,value) {
    mkdirSync(path.slice(0,path.lastIndexOf('/')),{recursive:true});
    writeFileSync(path,value);
}
function word(n){const b=Buffer.alloc(4);b.writeUInt32BE(n);return b;}
function chunk(tag,data){
    const bytes=Buffer.concat([Buffer.from(tag),data]);
    return Buffer.concat([word(data.length),bytes,word(crc32(bytes))]);
}
const palette={F:'936b45',B:'71533d',H:'543f34',M:'81624d',g:'a3a64b',P:'a990e6',V:'6247a6',i:'16234d',j:'293f78',z:'324b88',r:'de5560',h:'9e314d',k:'342d35',l:'837e84',f:'bbbcc6',a:'365631',b:'588139',c:'89ac49',d:'bada71',e:'e5ef96',
    m:'7f582d',n:'b68441',o:'dfae54',p:'ffdb7c',q:'fff4b9',
    s:'817d49',t:'aaa85e',u:'d1cd83',v:'f6ecab',w:'fffdf1',x:'d2c3d8'};
export function sprite(path,draw){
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
