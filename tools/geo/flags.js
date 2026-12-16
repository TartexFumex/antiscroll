// Rend les drapeaux flag-icons (SVG) en PNG 160×120 (voir tools/geo/README.md).
const {chromium}=require('playwright');const fs=require('fs');
(async()=>{const codes=process.argv[2].split(',');
const b=await chromium.launch();const p=await b.newPage({viewport:{width:160,height:120}});
fs.mkdirSync(process.argv[3],{recursive:true});
for(const c of codes){const svg=fs.readFileSync(`node_modules/flag-icons/flags/4x3/${c.toLowerCase()}.svg`,'utf8');
await p.setContent(`<html><body style="margin:0"><div style="width:160px;height:120px">${svg.replace('<svg','<svg width="160" height="120" preserveAspectRatio="none"')}</div></body></html>`);
await p.screenshot({path:`${process.argv[3]}/${c.toLowerCase()}.png`,clip:{x:0,y:0,width:160,height:120}});}
await b.close();})();
