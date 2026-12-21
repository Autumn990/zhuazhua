import { chromium } from 'playwright-core'
import fs from 'node:fs'
const CHROME='C:/Program Files/Google/Chrome/Application/chrome.exe'
const ADMIN='http://127.0.0.1:5174', WEB='http://127.0.0.1:5173', MP='http://127.0.0.1:5175'
async function api(method,p,{token,body}={}){const r=await fetch('http://127.0.0.1:8081'+p,{method,headers:{...(token?{Authorization:token}:{}),...(body?{'Content-Type':'application/json'}:{})},body:body?JSON.stringify(body):undefined});return r.json()}
const login=await api('POST','/api/auth/login-password',{body:{username:'test_admin',password:'Zz123456'}});const admin=login.data
const ulog=await api('POST','/api/auth/login-password',{body:{username:'test_adopter',password:'Zz123456'}});const u=ulog.data
const browser=await chromium.launch({executablePath:CHROME,headless:true,args:['--no-sandbox']})
const out=[]
async function check(viewport,url,storage,label){
  const ctx=await browser.newContext({viewport,locale:'zh-CN'})
  if(storage) await ctx.addInitScript((s)=>{for(const [k,v] of Object.entries(s)) localStorage.setItem(k,v)}, storage)
  const page=await ctx.newPage(); const errs=[]; page.on('pageerror',e=>errs.push(String(e))); page.on('console',m=>{if(m.type()==='error'&&!m.text().includes('favicon')) errs.push(m.text())})
  await page.goto(url,{waitUntil:'domcontentloaded'}); await page.waitForTimeout(1300)
  const info=await page.evaluate(()=>{const de=document.documentElement;const vw=innerWidth;const bad=[];for(const el of document.querySelectorAll('body *')){const cs=getComputedStyle(el);if(cs.display==='none'||cs.visibility==='hidden'||cs.position==='fixed')continue;const r=el.getBoundingClientRect();if(r.width>1&&r.height>1&&r.right>vw+2){bad.push(el.tagName+'.'+String(el.className||'').slice(0,40)+'@'+Math.round(r.right));if(bad.length>=5)break}}return {sw:de.scrollWidth,cw:de.clientWidth,over:de.scrollWidth>de.clientWidth+2,bad}})
  const fname=`qa/screenshots/resp-${label}.png`; await page.screenshot({path:fname,fullPage:true})
  const rec={label,viewport:`${viewport.width}x${viewport.height}`,url,...info,errs:errs.slice(0,3),screenshot:fname}
  out.push(rec); console.log(`${info.over?'OVERFLOW':'OK'} ${label} ${viewport.width} | ${info.sw}/${info.cw} errs=${errs.length} ${info.bad.join(' ')}`)
  await ctx.close()
}
const adminStorage={'zz_admin_token':admin.token,'zz_admin_user':JSON.stringify(admin)}
const webStorage={'zz_web_token':u.token,'zz_web_user':JSON.stringify({...u,id:u.userId})}
for(const vp of [{width:1280,height:720},{width:1024,height:768}]){
  for(const p of ['/dashboard','/pets','/adoptions','/activities','/orders','/products','/stats']) await check(vp,ADMIN+p,adminStorage,'admin'+p.replace(/\//g,'-')+'-'+vp.width)
  for(const p of ['/','/pets','/mall','/community','/profile']) await check(vp,WEB+p,webStorage,'web'+p.replace(/\//g,'-')+'-'+vp.width)
}
for(const vp of [{width:360,height:740},{width:320,height:640}]){
  await check(vp,MP+'/pages/index/index',{'zz_mp_token':u.token,'zz_mp_user':JSON.stringify({...u,userId:u.userId})},'mp-index-'+vp.width)
  await check(vp,MP+'/pages/user/profile',{'zz_mp_token':u.token,'zz_mp_user':JSON.stringify({...u,userId:u.userId})},'mp-profile-'+vp.width)
  await check(vp,MP+'/pages/pet/detail?id=118',null,'mp-pet118-'+vp.width)
}
await browser.close(); fs.writeFileSync('qa/ui_responsive.json',JSON.stringify(out,null,2))
