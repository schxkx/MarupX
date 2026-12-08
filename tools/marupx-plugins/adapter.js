// Independent, restricted compatibility adapter. Executed ONLY in the Android JS sandbox.
function runInu(input, metadata, load) {
  'use strict';
  const old = input.state || {}, saved = Object.assign(Object.create(null), old.storage || {});
  const pages = [], actions = [], notices = [];
  let root = null, current = null, stack = [], offset = 0, choice = null;
  const str = v => String(v ?? '');
  const clip = (v, n) => str(v).slice(0, n);
  const fail = name => { throw Error('Unsupported MarupX compatibility API: ' + name); };
  const sync = v => { if (v && typeof v.then === 'function') throw Error('Async callbacks not supported'); return v; };
  const call = (f, ...args) => { if (typeof f !== 'function') throw Error('Missing callback'); return sync(f(...args)); };
  const localStorage = Object.freeze({get length(){return Object.keys(saved).length;},key:i=>Object.keys(saved)[i]??null,
    getItem:k=>Object.prototype.hasOwnProperty.call(saved,str(k))?saved[str(k)]:null,
    setItem:(k,v)=>{k=str(k);v=str(v);if(k.length>80||v.length>1024)throw Error('Storage quota');saved[k]=v;if(JSON.stringify(saved).length>1200)throw Error('Storage quota');},
    removeItem:k=>{delete saved[str(k)];},clear:()=>{for(const k of Object.keys(saved))delete saved[k];}});
  function page(p) {
    if (!p || typeof p.items !== 'function' || pages.length>=16) throw Error('Invalid page or page limit');
    if (p.transient || p.onClose) fail('page lifecycle');
    const o={id:pages.length, p, disposed:false, invalidate(){},dispose(){this.disposed=true;}};pages.push(o);return o;
  }
  function open(p) { if (!pages.includes(p)||p.disposed) fail('openPage target'); if(current!==null)stack.push(current);current=p.id;offset=0;choice=null; }
  function register(p) {if(root!==null||!pages.includes(p))throw Error('One settings root supported');root=p.id;return ()=>{root=null;};}
  function action(p) {if(!p||typeof p.callback!=='function'||actions.length>=8)throw Error('Invalid global action');actions.push(p);return ()=>{const i=actions.indexOf(p);if(i>=0)actions.splice(i,1);};}
  const row = (kind,p)=>Object.assign({},p,{kind});
  const ui = Object.freeze({settingsPage:page,openPage:open,header:text=>row('text',{text}),separator:text=>row('text',{text}),
    button:p=>row('button',p),check:p=>row('check',p),select:p=>row('select',p),slider:p=>row('slider',p),
    toast:t=>notices.push(clip(t,200)),
    alert:()=>fail('ui.alert'),prompt:()=>fail('ui.prompt'),confirm:()=>fail('ui.confirm')});
  const inu = Object.freeze({ui,registerSettings:register,registerGlobalAction:action,
    info:()=>({platform:'android',appVersion:'MarupX-preview',appBuild:'unverified',apiVersion:1,layer:0,language:'en',header:metadata}),
    icons:Object.freeze({common:n=>Object.freeze({name:str(n)})}),
    accounts:()=>fail('accounts'),account:()=>fail('account'),invokeRpc:()=>fail('invokeRpc'),invokeRaw:()=>fail('invokeRaw'),
    registerChatAction:()=>fail('registerChatAction'),registerProfileAction:()=>fail('registerProfileAction'),registerMessageAction:()=>fail('registerMessageAction'),
    openUrl:()=>fail('openUrl'),onUnload:()=>fail('onUnload'),onAppVisibilityChange:()=>fail('onAppVisibilityChange')});
  sync(load(inu,localStorage));
  if(root===null && !actions.length)throw Error('No supported settings or global actions registered');
  if(input.event!=='open') {current=old.current;stack=Array.isArray(old.stack)?old.stack.slice(0,16):[];offset=Number.isInteger(old.offset)?old.offset:0;choice=old.choice||null;}
  else {current=root;stack=[];offset=0;choice=null;}
  function build() {
    let rows=[];
    if(current!==null){const p=pages[current];if(!p||p.disposed)throw Error('Page unavailable');rows=call(p.p.items);if(!Array.isArray(rows)||rows.length>40)throw Error('Invalid page rows');rows=rows.slice();if(p.p.bottomButton)rows.push(row('button',{...p.p.bottomButton,id:'bottom'}));}
    if(current===root)for(const a of actions){if(!a.visible||call(a.visible))rows.push(row('button',{text:typeof a.text==='function'?call(a.text):a.text,onClick:()=>call(a.callback,{}),id:'global-'+a.id}));}
    const ids=new Set();return rows.map((r,i)=>{if(!r||!['text','button','check','select','slider'].includes(r.kind))throw Error('Unsupported UI element');if(r.kind==='text')return r;
      const id=str(r.id??('row-'+i));if(!/^[a-zA-Z0-9._-]{1,48}$/.test(id)||ids.has(id))throw Error('Invalid or duplicate row ID');ids.add(id);return {...r,id};});
  }
  function label(r){let t=clip(r.text||r.id,35);if(r.kind==='check')t+=r.checked?' [ON]':' [OFF]';if(r.kind==='select'){if(!Array.isArray(r.items)||r.items.length===0||r.items.length>20)throw Error('Invalid select');const x=r.items[r.selected];t+=': '+clip(typeof x==='object'?x?.text:x,20);}if(r.kind==='slider')t+=': '+clip(typeof r.label==='function'?call(r.label,r.value):r.value,20);return clip(t,60);}
  function render(){
    const rows=build(), controls=rows.filter(r=>r.kind!=='text'), lines=rows.filter(r=>r.kind==='text').map(r=>clip(r.text,200)), commands=[];
    const add=(label,fn)=>commands.push({label:clip(label,60),fn});
    if(choice){const r=controls.find(r=>r.id===choice.id);if(!r||r.kind!==choice.kind)throw Error('Selection changed');
      if(r.kind==='select'){const n=r.items.length;for(let i=0;i<n;i++){const x=r.items[i];add((i===r.selected?'✓ ':'')+str(typeof x==='object'?x.text:x),()=>{choice=null;offset=0;call(r.onChange,i);});}}
      else {const {min,max,step=1,value}=r;if(![min,max,step,value].every(Number.isFinite)||step<=0||min>max||value<min||value>max)throw Error('Invalid slider');
        add('− '+step,()=>{call(r.onChange,Math.max(min,value-step));});add('+ '+step,()=>{call(r.onChange,Math.min(max,value+step));});if(Number.isFinite(r.default)&&r.default>=min&&r.default<=max)add('Reset',()=>call(r.onChange,r.default));}
    }else for(const r of controls){add(label(r),()=>{if(r.kind==='check')call(r.onChange,!r.checked);else if(r.kind==='button')call(r.onClick,Object.freeze({openMenu:()=>fail('anchor.openMenu')}));else{choice={id:r.id,kind:r.kind};offset=0;}});if(typeof r.onSecondaryClick==='function')add('More: '+clip(r.text,48),()=>call(r.onSecondaryClick,Object.freeze({openMenu:()=>fail('anchor.openMenu')})));}
    const nav=[];let max=4;offset=Math.max(0,Math.min(offset,Math.max(0,Math.floor((commands.length-1)/max)*max)));
    if(offset>0)nav.push({label:'Previous',fn:()=>{offset-=max;}});if(offset+max<commands.length)nav.push({label:'Next',fn:()=>{offset+=max;}});
    if(choice||stack.length){max=3;offset=Math.max(0,Math.min(Math.floor(offset/3)*3,Math.max(0,Math.floor((commands.length-1)/3)*3)));nav.length=0;if(offset>0)nav.push({label:'Previous',fn:()=>{offset-=3;}});if(offset+3<commands.length)nav.push({label:'Next',fn:()=>{offset+=3;}});nav.push({label:'Back',fn:()=>{if(choice)choice=null;else current=stack.pop();offset=0;}});}
    const visible=commands.slice(offset,offset+max).concat(nav);
    return {visible, text:clip(lines.concat(notices).join('\n'),1800),title:clip(current===null?'Plugin actions':pages[current].p.title,80)};
  }
  let screen=render();if(input.event!=='open'){const m=/^e([0-5])$/.exec(input.event);if(!m||!screen.visible[+m[1]])throw Error('Unknown action');screen.visible[+m[1]].fn();screen=render();}
  return {title:screen.title,text:screen.text,buttons:screen.visible.map((r,i)=>({label:r.label,event:'e'+i})),state:{storage:saved,current,stack,offset,choice}};
}
