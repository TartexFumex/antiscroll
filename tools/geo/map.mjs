// Génère app/src/main/assets/world.txt (voir tools/geo/README.md).
import {createRequire} from 'module';const require=createRequire(process.cwd()+'/x.js');
const topo=require('topojson-client'),d3=require('d3-geo'),c=require('i18n-iso-countries');
const t=require('world-atlas/countries-110m.json');
const fc=topo.feature(t,t.objects.countries);
fc.features=fc.features.filter(f=>f.id!=='010');
const W=1000;const proj=d3.geoNaturalEarth1().fitWidth(W,fc);
const path=d3.geoPath(proj);const b=path.bounds(fc);const H=Math.ceil(b[1][1]-b[0][1]);
proj.translate([proj.translate()[0]-b[0][0],proj.translate()[1]-b[0][1]]);
const lines=[`${W} ${H}`];
for(const f of fc.features){
  const a2=c.numericToAlpha2(f.id)||'--';
  const polys=f.geometry.type==='Polygon'?[f.geometry.coordinates]:f.geometry.coordinates;
  let best=null,bestA=-1;const enc=[];
  for(const p of polys){const g={type:'Polygon',coordinates:p};const a=path.area(g);if(a>bestA){bestA=a;best=g}
  }
  const ctx={rings:[],cur:null,moveTo(x,y){this.cur=[[Math.round(x),Math.round(y)]];this.rings.push(this.cur)},lineTo(x,y){const X=Math.round(x),Y=Math.round(y),l=this.cur[this.cur.length-1];if(l[0]!==X||l[1]!==Y)this.cur.push([X,Y])},closePath(){},arc(){}};
  d3.geoPath(proj,ctx)(f);
  for(const r of ctx.rings)if(r.length>=3)enc.push(r.map(p=>p.join(',')).join(' '));
  const [cx,cy]=path.centroid(best);const bb=path.bounds(best);const r=Math.max(bb[1][0]-bb[0][0],bb[1][1]-bb[0][1])/2;
  lines.push([a2,Math.round(cx),Math.round(cy),Math.round(r),enc.join('|')].join(';'));
}
require('fs').writeFileSync(process.argv[2],lines.join('\n')+'\n');
