// 三端页面巡检截图脚本：通过 Chrome Headless + CDP 批量截取各页面
import { spawn } from 'node:child_process'
import fs from 'node:fs'
import path from 'node:path'

const CHROME = process.env.CHROME_BIN || 'C:/Program Files/Google/Chrome/Application/chrome.exe'
const PORT = 9223
const OUT = 'qa/ui_shots'
const API = 'http://127.0.0.1:8081'

fs.mkdirSync(OUT, { recursive: true })

const sleep = (ms) => new Promise((r) => setTimeout(r, ms))

async function login(username, password) {
  const r = await fetch(API + '/api/auth/login-password', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password }),
  })
  const j = await r.json()
  if (j.code !== 200) throw new Error('login failed ' + username + ' ' + j.message)
  return j.data
}

const userData = await login('xiaonuan', '123456')
const adminData = await login('admin1', '123456')
console.log('tokens ok, user role=', userData.role, 'admin role=', adminData.role)

const profileDir = path.resolve('qa/_chrome_profile_' + Date.now())

const chrome = spawn(CHROME, [
  '--headless=new',
  `--remote-debugging-port=${PORT}`,
  `--user-data-dir=${profileDir}`,
  '--no-first-run', '--no-default-browser-check', '--disable-gpu',
  '--hide-scrollbars', '--force-device-scale-factor=1',
  '--window-size=1440,900',
  'about:blank',
], { stdio: 'ignore' })

async function waitPort() {
  for (let i = 0; i < 40; i++) {
    try {
      const r = await fetch(`http://127.0.0.1:${PORT}/json/version`)
      if (r.ok) return await r.json()
    } catch {}
    await sleep(250)
  }
  throw new Error('chrome devtools not ready')
}

const version = await waitPort()
const ws = new WebSocket(version.webSocketDebuggerUrl)
await new Promise((res, rej) => { ws.onopen = res; ws.onerror = rej })

let msgId = 0
const pending = new Map()
ws.onmessage = (ev) => {
  const m = JSON.parse(ev.data)
  if (m.id && pending.has(m.id)) {
    const { res, rej } = pending.get(m.id)
    pending.delete(m.id)
    if (m.error) rej(new Error(JSON.stringify(m.error)))
    else res(m.result)
  }
}
function send(method, params = {}, sessionId) {
  const id = ++msgId
  return new Promise((res, rej) => {
    pending.set(id, { res, rej })
    ws.send(JSON.stringify({ id, method, params, ...(sessionId ? { sessionId } : {}) }))
  })
}

const { targetId } = await send('Target.createTarget', { url: 'about:blank' })
const { sessionId } = await send('Target.attachToTarget', { targetId, flatten: true })
const S = (m, p) => send(m, p, sessionId)

await S('Page.enable')
await S('Runtime.enable')
await S('Network.enable')

async function evalJS(expression) {
  const r = await S('Runtime.evaluate', { expression, awaitPromise: true, returnByValue: true })
  return r.result?.value
}

async function goto(url, waitMs = 2200) {
  await S('Page.navigate', { url })
  for (let i = 0; i < 40; i++) {
    await sleep(200)
    const ready = await evalJS('document.readyState')
    if (ready === 'complete') break
  }
  await sleep(waitMs)
}

async function shot(group, name, opts = {}) {
  const { fullPage = true, scrollSel = null, scrollTo = 0 } = opts
  if (scrollSel) {
    await evalJS(`(() => { const el = document.querySelector('${scrollSel}'); if (el) el.scrollTop = ${scrollTo}; return !!el })()`)
    await sleep(500)
  }
  let clip
  if (fullPage) {
    const metrics = await S('Page.getLayoutMetrics')
    const cs = metrics.cssContentSize
    const w = opts.width || 1440
    const h = Math.min(Math.max(cs.height, 600), 4200)
    clip = { x: 0, y: 0, width: w, height: h, scale: 1 }
  }
  const r = await S('Page.captureScreenshot', {
    format: 'jpeg', quality: 72,
    ...(clip ? { clip, captureBeyondViewport: true } : {}),
  })
  const file = path.join(OUT, group, name + '.jpg')
  fs.mkdirSync(path.dirname(file), { recursive: true })
  fs.writeFileSync(file, Buffer.from(r.data, 'base64'))
  const title = await evalJS('document.title')
  const errText = await evalJS(`(() => {
    const t = document.body?.innerText || ''
    const bad = ['Failed to fetch', 'Cannot read', 'is not defined', 'undefined is not', 'NaN', 'Internal Server Error', '[object Object]']
    return bad.filter((b) => t.includes(b)).join('|')
  })()`)
  console.log(`shot ${group}/${name} title="${title}" issues=${errText || '-'}`)
}

async function setViewport(width, height, mobile = false) {
  await S('Emulation.setDeviceMetricsOverride', { width, height, deviceScaleFactor: 1, mobile })
}

async function setStorage(origin, items) {
  await goto(origin + '/__blank__', 300)
  await evalJS(`(() => {
    localStorage.clear();
    const items = ${JSON.stringify(items)};
    for (const [k, v] of Object.entries(items)) localStorage.setItem(k, v);
    return true;
  })()`)
}

// ============ WEB ============
const WEB = 'http://127.0.0.1:5173'
await setViewport(1440, 900)
await setStorage(WEB, {})

const webAnon = [
  ['home', '/'],
  ['pets', '/pets'],
  ['pet-detail', '/pets/1'],
  ['mall', '/mall'],
  ['activity-detail', '/mall/activities/1'],
  ['supplies', '/supplies'],
  ['supply-detail', '/supplies/1'],
  ['community', '/community'],
  ['post-detail', '/community/63'],
  ['search', '/search?keyword=' + encodeURIComponent('猫')],
  ['login', '/login'],
]
for (const [name, p] of webAnon) {
  await goto(WEB + p, 2200)
  await shot('web', name, { width: 1440 })
}

// 登录态
await setStorage(WEB, { zz_web_token: userData.token, zz_web_user: JSON.stringify(userData) })
const webUser = [
  ['profile', '/profile'],
  ['my-pets', '/my-pets'],
  ['pet-publish', '/pets/publish'],
  ['supply-orders', '/supplies/orders'],
  ['user-home', '/users/1'],
]
for (const [name, p] of webUser) {
  await goto(WEB + p, 2400)
  await shot('web', name, { width: 1440 })
}

// ============ ADMIN ============
const ADMIN = 'http://127.0.0.1:5174'
await setStorage(ADMIN, {})
await goto(ADMIN + '/login', 2000)
await shot('admin', 'login', { width: 1440 })

await setStorage(ADMIN, { zz_admin_token: adminData.token, zz_admin_user: JSON.stringify(adminData) })
const adminPages = [
  ['dashboard', '/dashboard'],
  ['pets', '/pets'],
  ['pet-new', '/pets/new'],
  ['pet-reviews', '/pet-reviews'],
  ['adoptions', '/adoptions'],
  ['adoption-detail', '/adoptions/1'],
  ['activities', '/activities'],
  ['products', '/products'],
  ['orders', '/orders'],
  ['supply-orders', '/supply-orders'],
  ['community', '/community'],
  ['users', '/users'],
  ['stats', '/stats'],
  ['settings', '/settings'],
  ['notice', '/notice'],
]
for (const [name, p] of adminPages) {
  await goto(ADMIN + p, 2400)
  await shot('admin', name, { width: 1440 })
}

// ============ MP ============
const MP = 'http://127.0.0.1:5175'
await setViewport(430, 900, true)
await setStorage(MP, {})
const mpAnon = [
  ['index', '/pages/index/index'],
  ['pet-list', '/pages/pet/list'],
  ['pet-detail', '/pages/pet/detail?id=1'],
  ['flash-index', '/pages/flash/index'],
  ['flash-detail', '/pages/flash/detail?id=1'],
  ['supply-index', '/pages/supply/index'],
  ['supply-detail', '/pages/supply/detail?id=1'],
  ['community-index', '/pages/community/index'],
  ['community-detail', '/pages/community/detail?id=63'],
  ['login', '/pages/user/login'],
]
for (const [name, p] of mpAnon) {
  await goto(MP + p, 2400)
  await shot('mp', name, { fullPage: false, width: 430 })
}

await setStorage(MP, { zz_mp_token: userData.token, zz_mp_user: JSON.stringify(userData) })
const mpUser = [
  ['profile', '/pages/user/profile'],
  ['my-pets', '/pages/user/my-pets'],
  ['pet-publish', '/pages/pet/publish'],
  ['supply-orders', '/pages/supply/orders'],
  ['order-list', '/pages/order/list'],
  ['messages', '/pages/user/messages'],
  ['community-publish', '/pages/community/publish'],
  ['search', '/pages/search/index'],
  ['sign', '/pages/user/sign'],
  ['edit', '/pages/user/edit'],
  ['user-home', '/pages/user/home?id=1'],
  ['follows', '/pages/user/follows?uid=3&type=following'],
]
for (const [name, p] of mpUser) {
  await goto(MP + p, 2400)
  await shot('mp', name, { fullPage: false, width: 430 })
}

// 首页与抢购列表滚到底部各截一张
await goto(MP + '/pages/index/index', 2200)
await shot('mp', 'index-bottom', { fullPage: false, scrollSel: '.mp-scroll', scrollTo: 9999 })
await goto(MP + '/pages/flash/index', 2200)
await shot('mp', 'flash-index-bottom', { fullPage: false, scrollSel: '.mp-scroll', scrollTo: 9999 })

ws.close()
chrome.kill()
await sleep(500)
// 保留临时 profile 目录（沙箱内删除受限）
console.log('DONE')
process.exit(0)
