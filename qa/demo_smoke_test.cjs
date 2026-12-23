/* Static-execution smoke test of the offline ATIK walkthrough using Node VM. */
const fs=require('fs');const vm=require('vm');const path=require('path');
const script=fs.readFileSync(path.join(__dirname,'../app/src/main/assets/atik_demo/app.js'),'utf8');
class FakeEl {
  constructor(){this.innerHTML='';this.textContent='';this.classList={toggle(){},add(){},remove(){}};this.style={};this.listeners={};this.dataset={};}
  addEventListener(name,fn){this.listeners[name]=fn;}
  querySelector(){return {scrollTop:0,focus(){}};}
  append(){};
  setAttribute(){};
  remove(){};
}
const elements=new Map();const listeners={};
const document={getElementById(id){if(!elements.has(id))elements.set(id,new FakeEl());return elements.get(id);},querySelectorAll(){return [];},querySelector(){return null;},addEventListener(name,cb){listeners[name]=cb;},createElement(){return new FakeEl()}};
const window={confirm(){return true},prompt(){return null},print(){},navigator:{},location:{}, setTimeout(){},URL:{createObjectURL(){return 'blob:demo'},revokeObjectURL(){}}};
const context={document,window,navigator:{userAgent:'ATIKTest'},Blob:class{},URL:{createObjectURL(){return 'blob:demo'},revokeObjectURL(){}},setTimeout:()=>{},console};
vm.createContext(context);vm.runInContext(script,context,{timeout:5000});
const pages=['login','register','verify','account','home','explore','detail','buyer','confirm','methods','instructions','success','tickets','eticket','dashboard','eoverify','myevents','editor','participants','checkin','report','staff','plans','campaign'];
const app=document.getElementById('app');
function fire(name,type='go'){const el={dataset:type==='go'?{go:name}:{action:name}};const target={closest(){return el;}};listeners.click({target});return app.innerHTML;}
let passed=0;for(const key of pages){let html=fire(key);if(!html||html.length<500)throw new Error('Empty '+key);if(!html.includes('PRATINJAU CLIENT'))throw new Error('Missing demo label '+key);if(html.includes('undefined')){const parts=html.match(/.{0,30}undefined.{0,30}/g)||[];throw new Error('Undefined in '+key+': '+parts.join('|'));}passed++;}
let popups=['ticket','filter','cancel'];for(const p of popups){let html=fire(p,'action');if(!html.includes('modal-backdrop'))throw new Error('Missing popup '+p);passed++;fire('closeModal','action');}
// Exercise key flows and design transitions without network.
fire('home');fire('detail');fire('ticket','action');fire('incQty','action');fire('ticketContinue','action');fire('buyer');fire('dashboard');fire('myevents');fire('plans');fire('activatePlan','action');fire('campaign');
if(!app.innerHTML.includes('Kelola promosi'))throw new Error('Campaign navigation failed');
console.log(JSON.stringify({status:'PASS',pages:pages.length,popups:popups.length,testCases:passed,flow:'Home → Detail → Ticket → Buyer; EO → Acara → Promosi → Campaign',note:'Node VM DOM harness only; does not verify visual rendering or Android compilation'},null,2));
