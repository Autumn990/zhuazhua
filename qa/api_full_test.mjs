// 爪爪星球 全量接口测试（Node 22+，内置 fetch）
// 运行前置条件（重置基线，保证用例可重复；按需先 export MYSQL_USER/MYSQL_PASSWORD/REDIS_PASSWORD）：
//   mysql -u$MYSQL_USER -p$MYSQL_PASSWORD --default-character-set=utf8mb4 < zhuazhua-server/sql/schema.sql
//   mysql -u$MYSQL_USER -p$MYSQL_PASSWORD --default-character-set=utf8mb4 < zhuazhua-server/sql/data.sql
//   mysql -u$MYSQL_USER -p$MYSQL_PASSWORD --default-character-set=utf8mb4 < zhuazhua-server/sql/test_data.sql
//   redis-cli -a $REDIS_PASSWORD FLUSHDB
//   后端 127.0.0.1:8081 已启动（MQ / Redis / MySQL 可用）
// 运行：node qa/api_full_test.mjs
import { execFileSync } from 'node:child_process'
import fs from 'node:fs'

const BASE = 'http://127.0.0.1:8081'
const REDIS = process.env.REDIS_CLI || 'redis-cli'
const REDIS_PWD = process.env.REDIS_PASSWORD || ''
const results = []
let currentSection = 'INIT'
const routeHits = new Map()

// ---------- 全部接口清单（用于覆盖率核对） ----------
const ROUTES = [
  ['GET', '/api/auth/captcha', /^\/api\/auth\/captcha$/],
  ['POST', '/api/auth/code', /^\/api\/auth\/code$/],
  ['POST', '/api/auth/login', /^\/api\/auth\/login$/],
  ['POST', '/api/auth/login-password', /^\/api\/auth\/login-password$/],
  ['POST', '/api/auth/register', /^\/api\/auth\/register$/],
  ['POST', '/api/auth/logout', /^\/api\/auth\/logout$/],
  ['GET', '/api/user/me', /^\/api\/user\/me$/],
  ['PUT', '/api/user/me', /^\/api\/user\/me$/],
  ['POST', '/api/user/sign', /^\/api\/user\/sign$/],
  ['GET', '/api/user/sign/info', /^\/api\/user\/sign\/info$/],
  ['GET', '/api/messages', /^\/api\/messages$/],
  ['GET', '/api/messages/unread-count', /^\/api\/messages\/unread-count$/],
  ['POST', '/api/messages/{id}/read', /^\/api\/messages\/[^/]+\/read$/],
  ['POST', '/api/messages/read-all', /^\/api\/messages\/read-all$/],
  ['POST', '/api/upload', /^\/api\/upload$/],
  ['GET', '/api/home', /^\/api\/home$/],
  ['GET', '/api/search', /^\/api\/search$/],
  ['GET', '/api/shelters', /^\/api\/shelters$/],
  ['GET', '/api/shelters/{id}', /^\/api\/shelters\/[^/]+$/],
  ['GET', '/api/pets', /^\/api\/pets$/],
  ['GET', '/api/pets/{id}', /^\/api\/pets\/(?!favorites$)[^/]+$/],
  ['GET', '/api/shelters/{id}/notice', /^\/api\/shelters\/[^/]+\/notice$/],
  ['POST', '/api/pet-submissions', /^\/api\/pet-submissions$/],
  ['GET', '/api/pet-submissions/mine', /^\/api\/pet-submissions\/mine$/],
  ['GET', '/api/pet-submissions/{id}', /^\/api\/pet-submissions\/(?!mine$)[^/]+$/],
  ['PUT', '/api/pet-submissions/{id}', /^\/api\/pet-submissions\/[^/]+$/],
  ['POST', '/api/pet-submissions/{id}/withdraw', /^\/api\/pet-submissions\/[^/]+\/withdraw$/],
  ['DELETE', '/api/pet-submissions/{id}', /^\/api\/pet-submissions\/[^/]+$/],
  ['GET', '/api/pets/favorites', /^\/api\/pets\/favorites$/],
  ['POST', '/api/pets/{id}/favorite', /^\/api\/pets\/[^/]+\/favorite$/],
  ['POST', '/api/adoptions', /^\/api\/adoptions$/],
  ['GET', '/api/adoptions/mine', /^\/api\/adoptions\/mine$/],
  ['GET', '/api/adoptions/{id}', /^\/api\/adoptions\/[^/]+$/],
  ['POST', '/api/adoptions/{id}/cancel', /^\/api\/adoptions\/[^/]+\/cancel$/],
  ['GET', '/api/mall/products', /^\/api\/mall\/products$/],
  ['GET', '/api/mall/products/{id}', /^\/api\/mall\/products\/[^/]+$/],
  ['GET', '/api/mall/activities', /^\/api\/mall\/activities$/],
  ['GET', '/api/mall/activities/{id}', /^\/api\/mall\/activities\/[^/]+$/],
  ['GET', '/api/mall/supplies', /^\/api\/mall\/supplies$/],
  ['GET', '/api/mall/supplies/orders/mine', /^\/api\/mall\/supplies\/orders\/mine$/],
  ['GET', '/api/mall/supplies/orders/{orderNo}', /^\/api\/mall\/supplies\/orders\/[^/]+$/],
  ['POST', '/api/mall/supplies/orders/{orderNo}/confirm', /^\/api\/mall\/supplies\/orders\/[^/]+\/confirm$/],
  ['POST', '/api/mall/supplies/{id}/orders', /^\/api\/mall\/supplies\/[^/]+\/orders$/],
  ['GET', '/api/mall/supplies/{id}', /^\/api\/mall\/supplies\/(?!orders$)[^/]+$/],
  ['GET', '/api/orders/mine', /^\/api\/orders\/mine$/],
  ['GET', '/api/orders/{orderNo}', /^\/api\/orders\/(?!mine$)[^/]+$/],
  ['POST', '/api/orders/{orderNo}/confirm', /^\/api\/orders\/[^/]+\/confirm$/],
  ['POST', '/api/mall/flash/{activityId}/grab', /^\/api\/mall\/flash\/[^/]+\/grab$/],
  ['GET', '/api/orders/{orderNo}/status', /^\/api\/orders\/[^/]+\/status$/],
  ['GET', '/api/posts', /^\/api\/posts$/],
  ['GET', '/api/posts/{id}', /^\/api\/posts\/[^/]+$/],
  ['POST', '/api/posts', /^\/api\/posts$/],
  ['DELETE', '/api/posts/{id}', /^\/api\/posts\/[^/]+$/],
  ['POST', '/api/posts/{id}/like', /^\/api\/posts\/[^/]+\/like$/],
  ['GET', '/api/posts/{id}/comments', /^\/api\/posts\/[^/]+\/comments$/],
  ['POST', '/api/posts/{id}/comments', /^\/api\/posts\/[^/]+\/comments$/],
  ['DELETE', '/api/posts/{id}/comments/{cid}', /^\/api\/posts\/[^/]+\/comments\/[^/]+$/],
  ['POST', '/api/posts/{id}/report', /^\/api\/posts\/[^/]+\/report$/],
  ['POST', '/api/follow/{uid}', /^\/api\/follow\/[^/]+$/],
  ['DELETE', '/api/follow/{uid}', /^\/api\/follow\/[^/]+$/],
  ['GET', '/api/users/{uid}/following', /^\/api\/users\/[^/]+\/following$/],
  ['GET', '/api/users/{uid}/followers', /^\/api\/users\/[^/]+\/followers$/],
  ['GET', '/api/follow/common/{uid}', /^\/api\/follow\/common\/[^/]+$/],
  ['GET', '/api/users/{uid}/home', /^\/api\/users\/[^/]+\/home$/],
  ['GET', '/api/users/{uid}/posts', /^\/api\/users\/[^/]+\/posts$/],
  ['GET', '/admin/dashboard', /^\/admin\/dashboard$/],
  ['GET', '/admin/stats/trend', /^\/admin\/stats\/trend$/],
  ['GET', '/admin/stats/category', /^\/admin\/stats\/category$/],
  ['GET', '/admin/users', /^\/admin\/users$/],
  ['GET', '/admin/shelter', /^\/admin\/shelter$/],
  ['PUT', '/admin/shelter', /^\/admin\/shelter$/],
  ['POST', '/admin/shelter/cert', /^\/admin\/shelter\/cert$/],
  ['GET', '/admin/pets', /^\/admin\/pets$/],
  ['GET', '/admin/pets/{id}', /^\/admin\/pets\/(?!page$)[^/]+$/],
  ['POST', '/admin/pets', /^\/admin\/pets$/],
  ['PUT', '/admin/pets/{id}', /^\/admin\/pets\/[^/]+$/],
  ['POST', '/admin/pets/{id}/status', /^\/admin\/pets\/[^/]+\/status$/],
  ['GET', '/admin/pets/page', /^\/admin\/pets\/page$/],
  ['GET', '/admin/pet-submissions', /^\/admin\/pet-submissions$/],
  ['GET', '/admin/pet-submissions/pending-count', /^\/admin\/pet-submissions\/pending-count$/],
  ['GET', '/admin/pet-submissions/{id}', /^\/admin\/pet-submissions\/(?!pending-count$)[^/]+$/],
  ['POST', '/admin/pet-submissions/{id}/approve', /^\/admin\/pet-submissions\/[^/]+\/approve$/],
  ['POST', '/admin/pet-submissions/{id}/reject', /^\/admin\/pet-submissions\/[^/]+\/reject$/],
  ['GET', '/admin/adoptions', /^\/admin\/adoptions$/],
  ['GET', '/admin/adoptions/{id}', /^\/admin\/adoptions\/[^/]+$/],
  ['POST', '/admin/adoptions/{id}/approve', /^\/admin\/adoptions\/[^/]+\/approve$/],
  ['POST', '/admin/adoptions/{id}/reject', /^\/admin\/adoptions\/[^/]+\/reject$/],
  ['GET', '/admin/notice', /^\/admin\/notice$/],
  ['POST', '/admin/notice/publish', /^\/admin\/notice\/publish$/],
  ['GET', '/admin/products', /^\/admin\/products$/],
  ['POST', '/admin/products', /^\/admin\/products$/],
  ['PUT', '/admin/products/{id}', /^\/admin\/products\/[^/]+$/],
  ['GET', '/admin/activities', /^\/admin\/activities$/],
  ['GET', '/admin/activities/{id}', /^\/admin\/activities\/[^/]+$/],
  ['POST', '/admin/activities', /^\/admin\/activities$/],
  ['PUT', '/admin/activities/{id}', /^\/admin\/activities\/[^/]+$/],
  ['POST', '/admin/activities/{id}/status', /^\/admin\/activities\/[^/]+\/status$/],
  ['POST', '/admin/activities/{id}/warmup', /^\/admin\/activities\/[^/]+\/warmup$/],
  ['GET', '/admin/activities/{id}/monitor', /^\/admin\/activities\/[^/]+\/monitor$/],
  ['GET', '/admin/orders', /^\/admin\/orders$/],
  ['GET', '/admin/orders/{id}', /^\/admin\/orders\/[^/]+$/],
  ['POST', '/admin/orders/{id}/ship', /^\/admin\/orders\/[^/]+\/ship$/],
  ['GET', '/admin/supply-orders', /^\/admin\/supply-orders$/],
  ['GET', '/admin/supply-orders/{id}', /^\/admin\/supply-orders\/[^/]+$/],
  ['POST', '/admin/supply-orders/{id}/ship', /^\/admin\/supply-orders\/[^/]+\/ship$/],
  ['GET', '/admin/reports', /^\/admin\/reports$/],
  ['POST', '/admin/reports/{id}/handle', /^\/admin\/reports\/[^/]+\/handle$/],
  ['GET', '/admin/posts', /^\/admin\/posts$/],
  ['DELETE', '/admin/posts/{id}', /^\/admin\/posts\/[^/]+$/],
]
const routeIndex = new Map(ROUTES.map(([m, p], i) => [`${m} ${p}`, i]))

// ---------- 基础工具 ----------
const pad = (n) => String(n).padStart(2, '0')
const ymd = (d) => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
const fmtLocal = (d) => `${ymd(d)}T${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
const shiftHours = (h) => new Date(Date.now() + h * 3600 * 1000)
const shiftDays = (n) => new Date(Date.now() + n * 86400 * 1000)
const todayStr = ymd(new Date())
const yesterdayStr = ymd(shiftDays(-1))
const dayOfMonth = new Date().getDate()

function section(name) { currentSection = name; console.log('\n### ' + name) }
function check(id, name, pass, detail = '') {
  results.push({ section: currentSection, id, name, pass: !!pass, detail: String(detail ?? '') })
  console.log(`${pass ? 'PASS' : 'FAIL'} [${id}] ${name}${detail ? ' | ' + String(detail).replace(/\s+/g, ' ').slice(0, 320) : ''}`)
}
function info(id, name, detail = '') {
  results.push({ section: currentSection, id, name, pass: true, info: true, detail: String(detail) })
  console.log(`INFO [${id}] ${name} | ${String(detail).replace(/\s+/g, ' ').slice(0, 400)}`)
}
const j = (x) => { try { return JSON.stringify(x) } catch { return String(x) } }
const brief = (x) => j(x)?.slice(0, 260)

function redis(...args) {
  try {
    const full = REDIS_PWD ? ['-a', REDIS_PWD, ...args] : args
    return execFileSync(REDIS, full, { encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'] }).trim()
  } catch { return '' }
}
function redisKeys(pattern) {
  return redis('--scan', '--pattern', pattern).split(/\r?\n/).filter(Boolean)
}
function recordHit(method, path) {
  const clean = path.split('?')[0]
  for (const [m, label, re] of ROUTES) {
    if (m === method && re.test(clean)) { const k = m + ' ' + label; routeHits.set(k, (routeHits.get(k) || 0) + 1); return }
  }
}
async function call(method, path, { token, json, form, raw, headers = {}, timeout = 30000 } = {}) {
  recordHit(method, path)
  const opts = { method, headers: { ...headers }, signal: AbortSignal.timeout(timeout) }
  if (token) opts.headers.Authorization = token
  if (json !== undefined) {
    opts.headers['Content-Type'] = 'application/json'
    opts.body = typeof json === 'string' ? json : JSON.stringify(json)
  } else if (form !== undefined) {
    opts.body = form
  } else if (raw !== undefined) {
    opts.body = raw
  }
  try {
    const resp = await fetch(BASE + path, opts)
    const text = await resp.text()
    let body = null
    try { body = JSON.parse(text) } catch { body = null }
    return { status: resp.status, body, text, headers: resp.headers }
  } catch (e) {
    return { status: 0, body: null, text: 'FETCH_ERROR: ' + (e?.cause?.code || e?.message || String(e)), error: true }
  }
}
const sleep = (ms) => new Promise((r) => setTimeout(r, ms))
async function poll(fn, pred, tries = 40, interval = 300) {
  let last
  for (let i = 0; i < tries; i++) {
    last = await fn()
    if (pred(last)) return last
    await sleep(interval)
  }
  return last
}

// ---------- 登录辅助 ----------
async function loginPassword(username, password) {
  const r = await call('POST', '/api/auth/login-password', { json: { username, password } })
  return { ...r, token: r.body?.data?.token }
}
async function loginSms(phone, code = '123456') {
  for (const k of redisKeys(`login:code:*${phone}*`)) redis('DEL', k)
  await call('POST', `/api/auth/code?phone=${phone}`)
  const r = await call('POST', '/api/auth/login', { json: { phone, code } })
  return { ...r, token: r.body?.data?.token }
}
async function getCaptcha() {
  const c = await call('GET', '/api/auth/captcha')
  const id = c.body?.data?.captchaId
  return { id, code: redis('GET', 'login:captcha:' + id), res: c }
}
const grabBody = (name, phone = '13900002002', address = '上海市静安区测试路 3 号') => ({ receiver: name, receiverPhone: phone, address })

// =========================================================================
// 1. 认证 / RBAC
// =========================================================================
section('1. 认证 / RBAC')
const lAdmin3 = await loginPassword('test_admin', 'Zz123456')
const admin3 = lAdmin3.token
check('A01', '管理员用户名+BCrypt密码登录：返回 token/userId/role/shelterId', lAdmin3.body?.code === 200 && admin3 && lAdmin3.body?.data?.role === 'SHELTER_ADMIN' && lAdmin3.body?.data?.shelterId === 3 && lAdmin3.body?.data?.userId === 201, `${lAdmin3.status} ${brief(lAdmin3.body)}`)

const lAdopter = await loginPassword('test_adopter', 'Zz123456')
const adopter = lAdopter.token
check('A02', '普通用户登录（领养测试员）：role=USER、userId=202', lAdopter.body?.code === 200 && lAdopter.body?.data?.role === 'USER' && lAdopter.body?.data?.userId === 202, brief(lAdopter.body))

const lBadPwd = await loginPassword('test_adopter', 'WrongPass123')
check('A03', '错误密码被拒绝（业务码 400，不区分账号不存在）', lBadPwd.body?.code === 400, `${lBadPwd.status} ${lBadPwd.text.slice(0, 120)}`)
const lGhost = await loginPassword('no_such_user_qa', 'Zz123456')
check('A04', '不存在账号登录返回业务码 400 且提示与密码错误一致', lGhost.body?.code === 400 && lGhost.body?.message === lBadPwd.body?.message, `${lBadPwd.body?.message} / ${lGhost.body?.message}`)
const lShort = await call('POST', '/api/auth/login-password', { json: { username: 'test_adopter', password: '123' } })
check('A05', '登录参数校验：密码少于 6 位返回 HTTP 400', lShort.status === 400 && lShort.body?.code === 400, `${lShort.status} ${lShort.text.slice(0, 120)}`)
const lBlank = await call('POST', '/api/auth/login-password', { json: { username: '', password: 'Zz123456' } })
check('A06', '登录参数校验：用户名空白返回 HTTP 400', lBlank.status === 400 && lBlank.body?.code === 400, `${lBlank.status}`)
const lPhone = await loginPassword('13900002002', 'Zz123456')
check('A07', '支持使用手机号作为用户名登录', lPhone.body?.code === 200 && lPhone.body?.data?.userId === 202, brief(lPhone.body))

const lPoster = await loginPassword('test_poster', 'Zz123456'); const poster = lPoster.token
const lDonor = await loginPassword('test_donor', 'Zz123456'); const donor = lDonor.token
const lVol = await loginPassword('test_volunteer', 'Zz123456'); const vol = lVol.token
const lBound = await loginPassword('test_boundary', 'Zz123456'); const bound = lBound.token
check('A08', '其余 4 个 QA 账号均可登录并获得可用 Token', !!(poster && donor && vol && bound) && [203, 204, 205, 206].every((id) => [lPoster, lDonor, lVol, lBound].some((x) => x.body?.data?.userId === id)), '')

const lAdmin1 = await loginSms('13800000001')
const admin1 = lAdmin1.token
check('A09', '手机验证码登录（演示管理员 13800000001）：role=SHELTER_ADMIN、shelterId=1', lAdmin1.body?.code === 200 && lAdmin1.body?.data?.role === 'SHELTER_ADMIN' && lAdmin1.body?.data?.shelterId === 1, brief(lAdmin1.body))
const smsBad = await call('POST', '/api/auth/login', { json: { phone: '13800000003', code: '000000' } })
check('A10', '验证码错误登录返回业务码 400', smsBad.body?.code === 400, smsBad.text.slice(0, 120))

const meBearer = await call('GET', '/api/user/me', { headers: { Authorization: 'Bearer ' + adopter } })
check('A11', 'Authorization 头支持 Bearer 前缀', meBearer.status === 200 && meBearer.body?.data?.id === 202, `${meBearer.status} ${brief(meBearer.body?.data)}`)
const meBad = await call('GET', '/api/user/me', { token: 'invalid-token-xyz' })
check('A12', '非法 Token 访问返回 HTTP 401', meBad.status === 401 && meBad.body?.code === 401, `${meBad.status} ${meBad.text.slice(0, 100)}`)

// 未登录访问受保护接口 → 401（全量抽样）
const unauthCases = [
  ['GET', '/api/user/me'], ['PUT', '/api/user/me'], ['POST', '/api/user/sign'], ['GET', '/api/user/sign/info'],
  ['GET', '/api/messages'], ['GET', '/api/messages/unread-count'], ['POST', '/api/messages/901/read'], ['POST', '/api/messages/read-all'],
  ['POST', '/api/upload'], ['POST', '/api/pets/101/favorite'], ['GET', '/api/pets/favorites'],
  ['GET', '/api/adoptions/mine'], ['POST', '/api/adoptions'], ['GET', '/api/adoptions/101'], ['POST', '/api/adoptions/101/cancel'],
  ['GET', '/api/orders/mine'], ['GET', '/api/orders/2026122000000000601'], ['POST', '/api/orders/2026122000000000601/confirm'],
  ['POST', '/api/mall/flash/201/grab'], ['GET', '/api/orders/2026122000000000601/status'],
  ['POST', '/api/posts'], ['DELETE', '/api/posts/301'], ['POST', '/api/posts/301/like'], ['POST', '/api/posts/301/comments'],
  ['DELETE', '/api/posts/301/comments/401'], ['POST', '/api/posts/301/report'], ['POST', '/api/follow/203'], ['DELETE', '/api/follow/203'],
  ['GET', '/api/follow/common/203'], ['POST', '/api/auth/logout'],
  ['GET', '/api/admin-none'], ['GET', '/admin/dashboard'], ['GET', '/admin/stats/trend'], ['GET', '/admin/stats/category'],
  ['GET', '/admin/users'], ['GET', '/admin/shelter'], ['PUT', '/admin/shelter'], ['POST', '/admin/shelter/cert'],
  ['GET', '/admin/pets'], ['GET', '/admin/pets/101'], ['POST', '/admin/pets'], ['PUT', '/admin/pets/101'], ['POST', '/admin/pets/101/status'],
  ['GET', '/admin/pets/page'], ['GET', '/admin/adoptions'], ['GET', '/admin/adoptions/101'], ['POST', '/admin/adoptions/101/approve'],
  ['POST', '/admin/adoptions/101/reject'], ['GET', '/admin/notice'], ['POST', '/admin/notice/publish'], ['GET', '/admin/products'],
  ['POST', '/admin/products'], ['PUT', '/admin/products/201'], ['GET', '/admin/activities'], ['GET', '/admin/activities/201'],
  ['POST', '/admin/activities'], ['PUT', '/admin/activities/201'], ['POST', '/admin/activities/201/status'],
  ['POST', '/admin/activities/201/warmup'], ['GET', '/admin/activities/201/monitor'], ['GET', '/admin/orders'],
  ['GET', '/admin/orders/601'], ['POST', '/admin/orders/601/ship'], ['GET', '/admin/reports'], ['POST', '/admin/reports/701/handle'],
  ['GET', '/admin/posts'], ['DELETE', '/admin/posts/301'], ['GET', '/api/admin-none'],
]
const unauthBad = []
for (const [m, p] of unauthCases) {
  if (p === '/api/admin-none') continue
  const r = await call(m, p)
  if (r.status !== 401 || r.body?.code !== 401) unauthBad.push(`${m} ${p} -> ${r.status}/${r.body?.code}`)
}
check('A13', `未登录访问 ${unauthCases.length - 2} 个受保护接口（C 端 + 后台）均返回 HTTP 401`, unauthBad.length === 0, unauthBad.join(' | '))

// 普通用户越权访问后台 → 403
const forbiddenBad = []
for (const [m, p] of unauthCases.filter(([, p]) => p.startsWith('/admin/'))) {
  const r = await call(m, p, { token: adopter })
  if (r.status !== 403 || r.body?.code !== 403) forbiddenBad.push(`${m} ${p} -> ${r.status}/${r.body?.code}`)
}
check('A14', '普通用户访问全部后台接口均返回 HTTP 403（越权拦截）', forbiddenBad.length === 0, forbiddenBad.join(' | '))

// =========================================================================
// 2. 公共浏览：首页 / 搜索 / 救助站 / 宠物 / 须知 / 公益商品 / 活动
// =========================================================================
section('2. 公共浏览接口（游客可访问）')
const home = await call('GET', '/api/home')
const hd = home.body?.data || {}
check('H01', '首页聚合返回 pets(6)/activities(10)/posts(5)', home.body?.code === 200 && hd.pets?.length === 6 && hd.activities?.length === 10 && hd.posts?.length === 5, `pets=${hd.pets?.length}, activities=${hd.activities?.length}, posts=${hd.posts?.length}`)
check('H02', '首页推荐宠物均为待领养(status=0)且不含已下架', hd.pets?.every((p) => p.status === 0) && !hd.pets?.some((p) => p.id === 113), j((hd.pets || []).map((p) => `${p.id}:${p.status}`)))
check('H03', '首页活动均为已发布(status=1)且 phases 不为 CLOSED', hd.activities?.every((a) => a.status === 1 && a.phase !== 'CLOSED'), j((hd.activities || []).map((a) => `${a.id}:${a.status}:${a.phase}`)).slice(0, 220))
check('H04', '首页热门动态带封面字段（cover=images[0]）', hd.posts?.every((p) => (p.images?.length ? p.cover === p.images[0] : p.cover == null)), j((hd.posts || []).map((p) => `${p.id}:${p.cover}`)))

const searchHit = await call('GET', '/api/search?keyword=' + encodeURIComponent('团子'))
check('H05', '搜索「团子」命中宠物 101（名称含关键词）', searchHit.body?.code === 200 && searchHit.body?.data?.pets?.some((p) => p.id === 101) && searchHit.body.data.pets.every((p) => p.name.includes('团子')) && Array.isArray(searchHit.body?.data?.products), brief(searchHit.body?.data))
const searchProd = await call('GET', '/api/search?keyword=' + encodeURIComponent('公益'))
check('H06', '搜索「公益」命中公益物资且商品名均含关键词', searchProd.body?.data?.products?.length > 0 && searchProd.body.data.products.every((p) => p.name.includes('公益')), `products=${searchProd.body?.data?.products?.length}`)
const searchNone = await call('GET', '/api/search?keyword=' + encodeURIComponent('完全不存在xyz'))
check('H07', '搜索无结果返回 pets=[]、products=[]（HTTP 200）', searchNone.body?.code === 200 && searchNone.body?.data?.pets?.length === 0 && searchNone.body?.data?.products?.length === 0, brief(searchNone.body?.data))

const sh3 = await call('GET', '/api/shelters/3')
check('SH01', '公开救助站资料：3 号站名称与地址正确', sh3.body?.code === 200 && sh3.body?.data?.id === 3 && sh3.body?.data?.name === '爪爪星球测试救助站', brief(sh3.body?.data))
const shGhost = await call('GET', '/api/shelters/999999')
check('SH02', '不存在救助站返回业务码 404', shGhost.body?.code === 404, `http=${shGhost.status} code=${shGhost.body?.code}`)

// 宠物列表与筛选
const petsDefault = await call('GET', '/api/pets?page=1&pageSize=50')
const pList = petsDefault.body?.data?.list || []
check('P01', 'C 端宠物列表默认排除已下架(113)，总数 23', petsDefault.body?.code === 200 && petsDefault.body?.data?.total === 23 && pList.length === 23 && !pList.some((p) => p.id === 113 || p.status === 3), `total=${petsDefault.body?.data?.total}, len=${pList.length}`)
const petsStatus3 = await call('GET', '/api/pets?status=3&pageSize=50')
check('P02', 'C 端不允许通过 status=3 读取已下架宠物（忽略该参数）', petsStatus3.body?.data?.total === 23 && !(petsStatus3.body?.data?.list || []).some((p) => p.status === 3 || p.id === 113), `total=${petsStatus3.body?.data?.total}`)
const petsS0 = await call('GET', '/api/pets?status=0&pageSize=50')
const petsS1 = await call('GET', '/api/pets?status=1&pageSize=50')
const petsS2 = await call('GET', '/api/pets?status=2&pageSize=50')
check('P03', '按状态筛选：待领养=17 / 审核中=3 / 已领养=3 且结果状态一致', petsS0.body?.data?.total === 17 && petsS0.body.data.list.every((p) => p.status === 0) && petsS1.body?.data?.total === 3 && petsS1.body.data.list.every((p) => p.status === 1) && petsS2.body?.data?.total === 3 && petsS2.body.data.list.every((p) => p.status === 2), `${petsS0.body?.data?.total}/${petsS1.body?.data?.total}/${petsS2.body?.data?.total}`)
const cats = await call('GET', '/api/pets?species=' + encodeURIComponent('猫') + '&pageSize=50')
const dogs = await call('GET', '/api/pets?species=' + encodeURIComponent('狗') + '&pageSize=50')
check('P04', '按物种筛选：猫=12 / 狗=9 且结果全部匹配', cats.body?.data?.total === 12 && cats.body.data.list.every((p) => p.species === '猫') && dogs.body?.data?.total === 9 && dogs.body.data.list.every((p) => p.species === '狗'), `猫=${cats.body?.data?.total} 狗=${dogs.body?.data?.total}`)
const comboCats = await call('GET', '/api/pets?species=' + encodeURIComponent('猫') + '&gender=2&pageSize=50')
const combo5 = await call('GET', '/api/pets?species=' + encodeURIComponent('猫') + '&gender=2&neutered=1&ageMin=6&ageMax=24&pageSize=50')
check('P05', '组合筛选：猫+雌性=10；叠加绝育+6~24月龄=3（102/110/2）', comboCats.body?.data?.total === 10 && comboCats.body.data.list.every((p) => p.species === '猫' && p.gender === 2) && combo5.body?.data?.total === 3 && combo5.body.data.list.every((p) => p.species === '猫' && p.gender === 2 && p.neutered === 1 && p.ageMonth >= 6 && p.ageMonth <= 24), `total=${comboCats.body?.data?.total}/${combo5.body?.data?.total}, ids=${(combo5.body?.data?.list || []).map((p) => p.id).join(',')}`)
const unvacc = await call('GET', '/api/pets?vaccinated=0&pageSize=50')
check('P06', '按未免疫(vaccinated=0)筛选：3 只（104/108/116）', unvacc.body?.data?.total === 3 && unvacc.body.data.list.every((p) => p.vaccinated === 0), `total=${unvacc.body?.data?.total}, ids=${(unvacc.body?.data?.list || []).map((p) => p.id).join(',')}`)
const kwPet = await call('GET', '/api/pets?keyword=' + encodeURIComponent('团子'))
check('P07', '宠物关键词搜索「团子」命中 1 条（101）', kwPet.body?.data?.total === 1 && kwPet.body?.data?.list?.[0]?.id === 101, `total=${kwPet.body?.data?.total}`)
const kwNone = await call('GET', '/api/pets?keyword=' + encodeURIComponent('不存在的宠物xyz'))
check('P08', '宠物搜索无结果返回空列表 total=0（非报错）', kwNone.status === 200 && kwNone.body?.code === 200 && kwNone.body?.data?.total === 0 && kwNone.body?.data?.list?.length === 0, brief(kwNone.body?.data))
const pg1 = await call('GET', '/api/pets?page=1&pageSize=5')
const pg2 = await call('GET', '/api/pets?page=2&pageSize=5')
const ids1 = (pg1.body?.data?.list || []).map((p) => p.id)
const ids2 = (pg2.body?.data?.list || []).map((p) => p.id)
check('P09', '分页正确：每页 5 条、total 一致、两页无重复', pg1.body?.data?.list?.length === 5 && pg2.body?.data?.list?.length === 5 && pg1.body?.data?.total === 23 && pg2.body?.data?.total === 23 && ids1.every((id) => !ids2.includes(id)), `p1=${ids1} p2=${ids2}`)
const petsBig = await call('GET', '/api/pets?page=0&pageSize=1000')
check('P10', '异常分页 page=0&pageSize=1000 不报错且单页返回不超过 50 条', petsBig.status === 200 && petsBig.body?.code === 200 && (petsBig.body?.data?.list || []).length <= 50 && petsBig.body?.data?.total === 23, `http=${petsBig.status} len=${petsBig.body?.data?.list?.length} total=${petsBig.body?.data?.total}`)

const pet101 = await call('GET', '/api/pets/101')
check('P11', '宠物详情 101 返回完整字段（含多图 imagesJson 与救助站归属）', pet101.body?.code === 200 && pet101.body?.data?.id === 101 && pet101.body?.data?.name === '团子' && pet101.body?.data?.shelterId === 3 && !!pet101.body?.data?.imagesJson, brief(pet101.body?.data))
const pet113 = await call('GET', '/api/pets/113')
check('P12', '已下架宠物详情 113 返回业务码 404', pet113.body?.code === 404, `http=${pet113.status} code=${pet113.body?.code}`)
const petGhost = await call('GET', '/api/pets/999999')
check('P13', '不存在宠物详情返回业务码 404', petGhost.body?.code === 404, `code=${petGhost.body?.code}`)
const petBad = await call('GET', '/api/pets/abc')
check('P14', '非法路径参数 /api/pets/abc 返回 HTTP 400（非 500）', petBad.status === 400 && petBad.body?.code === 400, `${petBad.status} ${petBad.text.slice(0, 100)}`)

const notice3 = await call('GET', '/api/shelters/3/notice')
check('N01', '3 号站当前领养须知为 v2（status=1，含咨询电话）', notice3.body?.code === 200 && notice3.body?.data?.versionNo === 2 && notice3.body?.data?.status === 1 && String(notice3.body?.data?.content).includes('021-60000003'), brief(notice3.body?.data))
const notice1 = await call('GET', '/api/shelters/1/notice')
check('N02', '1 号站领养须知可正常读取（v1）', notice1.body?.code === 200 && notice1.body?.data?.versionNo === 1, brief(notice1.body?.data)?.slice(0, 120))
const notice999 = await call('GET', '/api/shelters/999/notice')
check('N03', '不存在救助站的领养须知返回业务码 404', notice999.body?.code === 404, `code=${notice999.body?.code}`)

// 公益商品
const prods = await call('GET', '/api/mall/products?page=1&size=50')
const prodList = prods.body?.data?.list || []
check('PR01', 'C 端商品列表仅返回上架商品：共 11 个，不含 206', prods.body?.code === 200 && prods.body?.data?.total === 11 && prodList.length === 11 && !prodList.some((p) => p.id === 206 || p.status !== 1), `total=${prods.body?.data?.total}`)
const prodsFood = await call('GET', '/api/mall/products?category=' + encodeURIComponent('宠物粮') + '&size=50')
check('PR02', '商品分类筛选「宠物粮」：4 个且分类一致', prodsFood.body?.data?.total === 4 && prodsFood.body.data.list.every((p) => p.category === '宠物粮'), `total=${prodsFood.body?.data?.total}`)
const prodsKw = await call('GET', '/api/mall/products?keyword=' + encodeURIComponent('猫粮'))
check('PR03', '商品关键词搜索「猫粮」命中 201', prodsKw.body?.data?.total === 1 && prodsKw.body?.data?.list?.[0]?.id === 201, `total=${prodsKw.body?.data?.total}`)
const prodsNone = await call('GET', '/api/mall/products?keyword=' + encodeURIComponent('不存在商品xyz'))
check('PR04', '商品搜索无结果返回空列表 total=0', prodsNone.body?.code === 200 && prodsNone.body?.data?.total === 0 && prodsNone.body?.data?.list?.length === 0, brief(prodsNone.body?.data))
const prodsP3 = await call('GET', '/api/mall/products?page=3&size=5')
check('PR05', '商品分页：第 3 页返回 1 条，total=11', prodsP3.body?.data?.total === 11 && prodsP3.body?.data?.list?.length === 1, `len=${prodsP3.body?.data?.list?.length}`)
const prod206 = await call('GET', '/api/mall/products/206')
check('PR06', '已下架商品详情 206 返回业务码 404', prod206.body?.code === 404, `http=${prod206.status} code=${prod206.body?.code}`)
const prod201 = await call('GET', '/api/mall/products/201')
check('PR07', '商品详情 201 返回名称/价格/封面', prod201.body?.code === 200 && prod201.body?.data?.name?.includes('公益猫粮') && Number(prod201.body?.data?.price) === 29.9 && prod201.body?.data?.cover, brief(prod201.body?.data))
const prodGhost = await call('GET', '/api/mall/products/999999')
check('PR08', '不存在商品详情返回业务码 404', prodGhost.body?.code === 404, `code=${prodGhost.body?.code}`)

// 抢购活动
const acts = await call('GET', '/api/mall/activities')
const alist = acts.body?.data || []
const actMap = Object.fromEntries(alist.map((a) => [a.id, a]))
const actIds = alist.map((a) => a.id).sort((a, b) => a - b)
check('AC01', 'C 端活动列表共 10 个：含演示 1-4 与 QA 201-205/208，不含已关闭 206 与未发布 207', acts.body?.code === 200 && j(actIds) === j([1, 2, 3, 4, 201, 202, 203, 204, 205, 208]), `ids=${actIds.join(',')}`)
check('AC02', '活动阶段与剩余库存正确（201 ONGOING 10 / 202 ONGOING 6 / 203 SOLD_OUT 0 / 204 NOT_STARTED 20 / 205 ENDED 3 / 208 ONGOING 2）', actMap[201]?.phase === 'ONGOING' && actMap[201]?.remainStock === 10 && actMap[202]?.phase === 'ONGOING' && actMap[202]?.remainStock === 6 && actMap[203]?.phase === 'SOLD_OUT' && actMap[203]?.remainStock === 0 && actMap[204]?.phase === 'NOT_STARTED' && actMap[204]?.remainStock === 20 && actMap[205]?.phase === 'ENDED' && actMap[205]?.remainStock === 3 && actMap[208]?.phase === 'ONGOING' && actMap[208]?.remainStock === 2, j([201, 202, 203, 204, 205, 208].map((id) => ({ id, phase: actMap[id]?.phase, remain: actMap[id]?.remainStock }))))
const pct = (a) => (a.totalStock ? Math.round(((a.totalStock - a.remainStock) / a.totalStock) * 100) : 0)
check('AC03', '演示活动 1 为进行中且库存 100；活动 3 为未开始', actMap[1]?.phase === 'ONGOING' && actMap[1]?.remainStock === 100 && actMap[3]?.phase === 'NOT_STARTED', j({ a1: actMap[1]?.phase, a3: actMap[3]?.phase }))
check('AC04', '活动进度百分比与库存一致（201 0% / 202 40% / 203 100% / 205 63% / 208 67%）', pct(actMap[201]) === 0 && pct(actMap[202]) === 40 && pct(actMap[203]) === 100 && pct(actMap[205]) === 63 && pct(actMap[208]) === 67, j([201, 202, 203, 205, 208].map((id) => pct(actMap[id]))))
const act201 = await call('GET', '/api/mall/activities/201')
check('AC05', '活动详情 201 返回标题/商品名称/原价/限购/起止时间', act201.body?.code === 200 && String(act201.body?.data?.title).includes('公益猫粮0元抢') && act201.body?.data?.productName?.includes('公益猫粮') && Number(act201.body?.data?.originalPrice) === 29.9 && act201.body?.data?.limitPerUser === 1 && !!act201.body?.data?.startTime && !!act201.body?.data?.endTime, brief(act201.body?.data)?.slice(0, 240))
const act206 = await call('GET', '/api/mall/activities/206')
const act207 = await call('GET', '/api/mall/activities/207')
const actGhost = await call('GET', '/api/mall/activities/999999')
check('AC06', '已关闭(206)/未发布(207)/不存在活动 C 端详情均返回业务码 404', act206.body?.code === 404 && act207.body?.code === 404 && actGhost.body?.code === 404, `${act206.body?.code}/${act207.body?.code}/${actGhost.body?.code}`)
// 活动按城市筛选（首页按当前城市展示；不传 city 时保持原列表行为）
// 测试基线：演示站 1/2 与 QA 测试站 3 均在上海，北京无救助站
const actsSh = await call('GET', '/api/mall/activities?city=' + encodeURIComponent('上海'))
const shList = actsSh.body?.data || []
const shPhases = shList.map((a) => a.phase)
check('AC07', '按城市筛选活动（上海：演示站 + 测试站同城）：返回全部 10 个已发布活动，均含 city=上海 与 shelterName，进行中(6) → 未开始(2) → 售罄(1) → 已结束(1)', actsSh.body?.code === 200 && shList.length === 10 && j(shList.map((a) => a.id).sort((a, b) => a - b)) === j([1, 2, 3, 4, 201, 202, 203, 204, 205, 208]) && shList.every((a) => a.city === '上海' && !!a.shelterName) && j(shPhases) === j(['ONGOING', 'ONGOING', 'ONGOING', 'ONGOING', 'ONGOING', 'ONGOING', 'NOT_STARTED', 'NOT_STARTED', 'SOLD_OUT', 'ENDED']), `phases=${shPhases.join(',')}`)
const actsShF = await call('GET', '/api/mall/activities?city=' + encodeURIComponent('上海市'))
const actsBj = await call('GET', '/api/mall/activities?city=' + encodeURIComponent('北京'))
check('AC08', '城市写法兼容与无活动城市：city=上海市 与 city=上海 结果一致（10 个）；北京无救助站返回空数组', actsShF.body?.code === 200 && j((actsShF.body?.data || []).map((a) => a.id)) === j(shList.map((a) => a.id)) && actsBj.body?.code === 200 && (actsBj.body?.data || []).length === 0, `上海=${shList.length} 上海市=${(actsShF.body?.data || []).length} 北京=${(actsBj.body?.data || []).length}`)
const homeSh = await call('GET', '/api/home?city=' + encodeURIComponent('上海'))
const homeBj = await call('GET', '/api/home?city=' + encodeURIComponent('北京'))
check('AC09', '首页聚合按城市：/api/home?city=上海 返回 10 个且均 city=上海；/api/home?city=北京 活动为空数组', homeSh.body?.code === 200 && (homeSh.body?.data?.activities || []).length === 10 && homeSh.body.data.activities.every((a) => a.city === '上海') && homeBj.body?.code === 200 && (homeBj.body?.data?.activities || []).length === 0, `上海=${(homeSh.body?.data?.activities || []).length} 北京=${(homeBj.body?.data?.activities || []).length}`)

// =========================================================================
// 3. 社区只读基线
// =========================================================================
section('3. 社区只读基线')
const feed1 = await call('GET', '/api/posts?tab=recommend&page=1&size=5')
const feed2 = await call('GET', '/api/posts?tab=recommend&page=2&size=5')
const feed3 = await call('GET', '/api/posts?tab=recommend&page=3&size=5')
const f1 = feed1.body?.data?.list || []
const f2 = feed2.body?.data?.list || []
const score = (p) => (p.likeCount || 0) * 2 + (p.commentCount || 0)
check('C01', '推荐流分页：total=15，每页 5 条且跨页无重复', feed1.body?.code === 200 && feed1.body?.data?.total === 15 && f1.length === 5 && f2.length === 5 && (feed3.body?.data?.list || []).length === 5 && !f1.some((a) => f2.some((b) => b.id === a.id)), `total=${feed1.body?.data?.total}, len=${f1.length}/${f2.length}/${(feed3.body?.data?.list || []).length}`)
check('C02', '推荐流按热度分排序（like*2+comment 降序）', f1.every((p, i) => i === 0 || score(f1[i - 1]) >= score(p)), `scores=${f1.map(score).join(',')}`)
check('C03', '列表动态均带封面字段（cover=images[0] 或空）', [...f1, ...f2].every((p) => (p.images?.length ? p.cover === p.images[0] : p.cover == null)), '')
const cityGuest = await call('GET', '/api/posts?tab=city&page=1&size=20')
check('C04', '游客访问同城 tab 未指定城市返回空列表', cityGuest.body?.code === 200 && cityGuest.body?.data?.total === 0 && cityGuest.body?.data?.list?.length === 0, brief(cityGuest.body?.data))
const citySh = await call('GET', '/api/posts?tab=city&city=' + encodeURIComponent('上海') + '&size=20')
check('C05', '同城筛选「上海」返回 7 条且城市全部为上海', citySh.body?.data?.total === 7 && citySh.body.data.list?.length === 7 && citySh.body.data.list.every((p) => p.city === '上海'), `total=${citySh.body?.data?.total}, cities=${[...new Set((citySh.body?.data?.list || []).map((p) => p.city))].join(',')}`)
const cityShLogin = await call('GET', '/api/posts?tab=city&size=20', { token: adopter })
check('C06', '登录用户(城市=上海)访问同城 tab 不传 city 时默认按其城市过滤', cityShLogin.body?.data?.total === 7 && cityShLogin.body.data.list.every((p) => p.city === '上海'), `total=${cityShLogin.body?.data?.total}`)
const cityBj = await call('GET', '/api/posts?tab=city&city=' + encodeURIComponent('北京') + '&size=20')
check('C07', '同城筛选「北京」返回 3 条且城市全部为北京', cityBj.body?.data?.total === 3 && cityBj.body.data.list.every((p) => p.city === '北京'), `total=${cityBj.body?.data?.total}`)
const followFeed = await call('GET', '/api/posts?tab=follow&size=20', { token: adopter })
check('C08', '关注流仅包含关注对象(203/205)的动态，共 5 条且 followed=true', followFeed.body?.data?.total === 5 && followFeed.body.data.list.every((p) => [203, 205].includes(p.userId) && p.followed === true), `total=${followFeed.body?.data?.total}, authors=${[...new Set((followFeed.body?.data?.list || []).map((p) => p.userId))].join(',')}`)
const followGuest = await call('GET', '/api/posts?tab=follow&size=20')
check('C09', '游客访问关注流返回空列表（非报错）', followGuest.body?.code === 200 && followGuest.body?.data?.total === 0 && followGuest.body?.data?.list?.length === 0, brief(followGuest.body?.data))
const followNoOne = await call('GET', '/api/posts?tab=follow&size=20', { token: bound })
check('C10', '未关注任何人的用户关注流为空列表', followNoOne.body?.code === 200 && followNoOne.body?.data?.total === 0 && followNoOne.body?.data?.list?.length === 0, brief(followNoOne.body?.data))

const post301 = await call('GET', '/api/posts/301')
const p301 = post301.body?.data || {}
check('C11', '动态详情 301（游客）：作者/城市/话题/图片/封面/计数正确、liked=false', post301.body?.code === 200 && p301.id === 301 && p301.nickname === '社区发帖员' && p301.city === '北京' && p301.topic === '毛孩子日常' && j(p301.images) === j(['/static/pet/naitang.jpg']) && p301.cover === p301.images[0] && p301.likeCount === 3 && p301.commentCount === 2 && p301.liked === false && p301.followed === false, brief(p301))
const post301Login = await call('GET', '/api/posts/301', { token: adopter })
check('C12', '动态详情 301（登录领养测试员）：liked=true（已赞）、followed=true（已关注作者）', post301Login.body?.data?.liked === true && post301Login.body?.data?.followed === true, j({ liked: post301Login.body?.data?.liked, followed: post301Login.body?.data?.followed }))
const postGhost2 = await call('GET', '/api/posts/999999')
check('C13', '不存在动态详情返回业务码 404', postGhost2.body?.code === 404, `code=${postGhost2.body?.code}`)

const cm301 = await call('GET', '/api/posts/301/comments?page=1&size=20')
const cmList = cm301.body?.data?.list || []
check('C14', '评论列表 301：共 2 条，为 401/402 且均含昵称与时间（种子两条 create_time 相同，不约束先后）', cm301.body?.code === 200 && cm301.body?.data?.total === 2 && cmList.length === 2 && j(cmList.map((c) => c.id).sort((a, b) => a - b)) === j([401, 402]) && cmList.every((c) => !!c.nickname && !!c.createTime), `total=${cm301.body?.data?.total}, ids=${cmList.map((c) => c.id).join(',')}`)
const cm301p2 = await call('GET', '/api/posts/301/comments?page=2&size=1')
check('C15', '评论分页：page=2&size=1 返回 1 条，total=2', cm301p2.body?.data?.total === 2 && cm301p2.body?.data?.list?.length === 1, `len=${cm301p2.body?.data?.list?.length}`)
const cmGhost = await call('GET', '/api/posts/999999/comments')
check('C16', '不存在动态的评论列表返回业务码 404', cmGhost.body?.code === 404, `code=${cmGhost.body?.code}`)

const userHome202 = await call('GET', '/api/users/202/home')
const uh = userHome202.body?.data || {}
check('C17', '用户主页 202（游客）：昵称/城市/关注 2/粉丝 2/动态 2，followed=false', userHome202.body?.code === 200 && uh.id === 202 && uh.nickname === '领养测试员' && uh.city === '上海' && uh.followingCount === 2 && uh.followerCount === 2 && uh.postCount === 2 && uh.followed === false, brief(uh))
const userHome202b = await call('GET', '/api/users/202/home', { token: poster })
check('C18', '用户主页 202（203 视角）：followed=true（203 已关注 202）', userHome202b.body?.data?.followed === true, `followed=${userHome202b.body?.data?.followed}`)
const homeGhost = await call('GET', '/api/users/999999/home')
check('C19', '不存在用户主页返回业务码 404', homeGhost.body?.code === 404, `code=${homeGhost.body?.code}`)
const uposts202 = await call('GET', '/api/users/202/posts?page=1&size=10')
const upd202 = uposts202.body?.data?.list || []
check('C20', '用户动态 202：共 2 条（302/310）且按时间倒序', uposts202.body?.code === 200 && uposts202.body?.data?.total === 2 && upd202.length === 2 && j(upd202.map((p) => p.id).sort()) === j([302, 310]) && upd202[0].id === 310, `ids=${upd202.map((p) => p.id).join(',')}`)

const following202 = await call('GET', '/api/users/202/following?page=1&size=20')
const fo202 = following202.body?.data?.list || []
check('C21', '关注列表 202（游客）：2 人（205/203）且 followed 均为 false', following202.body?.code === 200 && following202.body?.data?.total === 2 && j(fo202.map((u) => u.id).sort()) === j([203, 205]) && fo202.every((u) => u.followed === false), brief(following202.body?.data))
const following202b = await call('GET', '/api/users/202/following?page=1&size=20', { token: adopter })
check('C22', '关注列表 202（本人视角）：followed 均为 true，含昵称/头像', following202b.body?.data?.list?.every((u) => u.followed === true && !!u.nickname && !!u.avatar), brief(following202b.body?.data?.list?.[0]))
const followers202 = await call('GET', '/api/users/202/followers?page=1&size=20')
check('C23', '粉丝列表 202（游客）：2 人（203/205）', followers202.body?.code === 200 && followers202.body?.data?.total === 2 && j(followers202.body.data.list.map((u) => u.id).sort()) === j([203, 205]), brief(followers202.body?.data))
const followersPage = await call('GET', '/api/users/202/followers?page=1&size=1')
check('C24', '粉丝列表分页：size=1 返回 1 条，total=2', followersPage.body?.data?.total === 2 && followersPage.body?.data?.list?.length === 1, `len=${followersPage.body?.data?.list?.length}`)
const common204 = await call('GET', '/api/follow/common/204', { token: adopter })
check('C25', '共同关注（202 与 204）：返回 [205] 且 followed=true', common204.body?.code === 200 && Array.isArray(common204.body?.data) && common204.body.data.length === 1 && common204.body.data[0].id === 205 && common204.body.data[0].followed === true, brief(common204.body?.data))

// =========================================================================
// 4. 个人中心：资料 / 收藏 / 签到 / 消息 / 上传
// =========================================================================
section('4. 个人中心 / 收藏 / 签到 / 消息 / 上传')
const me = await call('GET', '/api/user/me', { token: adopter })
const meD = me.body?.data || {}
check('PRF01', '当前登录用户信息（202）：手机号脱敏为 139****2002、不返回密码哈希', me.body?.code === 200 && meD.id === 202 && meD.phone === '139****2002' && meD.role === 'USER' && meD.points === 120 && (meD.passwordHash === undefined || meD.passwordHash === null), brief(meD))
const meAdmin = await call('GET', '/api/user/me', { token: admin3 })
check('PRF02', '管理员 Token 可访问 C 端 /api/user/me：手机号脱敏、带 shelterId=3', meAdmin.body?.code === 200 && meAdmin.body?.data?.id === 201 && meAdmin.body?.data?.phone === '139****2001' && meAdmin.body?.data?.shelterId === 3, brief(meAdmin.body?.data))

const me206Before = await call('GET', '/api/user/me', { token: bound })
check('PRF03', '用户 206 初始资料与基线一致', me206Before.body?.data?.nickname === '边界测试员' && me206Before.body?.data?.city === '深圳' && me206Before.body?.data?.gender === 0 && me206Before.body?.data?.points === 0, brief(me206Before.body?.data))
const upd206 = await call('PUT', '/api/user/me', { token: bound, json: { nickname: '  边界测试员QA  ', gender: 2, city: '成都', bio: 'QA 资料更新', avatar: '/static/avatar/u5.png' } })
const me206After = await call('GET', '/api/user/me', { token: bound })
check('PRF04', '编辑资料成功：昵称去首尾空格后持久化，性别/城市/简介/头像更新', upd206.body?.code === 200 && me206After.body?.data?.nickname === '边界测试员QA' && me206After.body?.data?.gender === 2 && me206After.body?.data?.city === '成都' && me206After.body?.data?.bio === 'QA 资料更新' && me206After.body?.data?.avatar === '/static/avatar/u5.png', brief(me206After.body?.data))
const updBlank = await call('PUT', '/api/user/me', { token: bound, json: { nickname: '   ' } })
check('PRF05', '资料校验：纯空白昵称返回 HTTP 400', updBlank.status === 400 && updBlank.body?.code === 400, `${updBlank.status} ${updBlank.text.slice(0, 100)}`)
const updLongNick = await call('PUT', '/api/user/me', { token: bound, json: { nickname: '昵'.repeat(21) } })
check('PRF06', '资料校验：昵称超过 20 字返回 HTTP 400', updLongNick.status === 400 && updLongNick.body?.code === 400, `${updLongNick.status}`)
const updBadGender = await call('PUT', '/api/user/me', { token: bound, json: { gender: 5 } })
const updNegGender = await call('PUT', '/api/user/me', { token: bound, json: { gender: -1 } })
check('PRF07', '资料校验：非法性别 5 / -1 返回 HTTP 400', updBadGender.status === 400 && updNegGender.status === 400, `${updBadGender.status}/${updNegGender.status}`)
const updLongBio = await call('PUT', '/api/user/me', { token: bound, json: { bio: '简'.repeat(201) } })
check('PRF08', '资料校验：简介超过 200 字返回 HTTP 400', updLongBio.status === 400 && updLongBio.body?.code === 400, `${updLongBio.status}`)
const updLongCity = await call('PUT', '/api/user/me', { token: bound, json: { city: '城'.repeat(40) } })
check('PRF09', '资料校验：城市超过数据库长度(32)应返回 4xx 而非 500', updLongCity.status >= 400 && updLongCity.status < 500 && updLongCity.body?.code !== 500, `http=${updLongCity.status} body=${updLongCity.text.slice(0, 120)}`)
const updRestore = await call('PUT', '/api/user/me', { token: bound, json: { nickname: '边界测试员', gender: 0, city: '深圳', bio: '用于空状态、超长文本、并发冲突等边界验证', avatar: '/static/logo/logo-web.png' } })
const me206Restored = await call('GET', '/api/user/me', { token: bound })
check('PRF10', '恢复 206 基线资料成功', updRestore.body?.code === 200 && me206Restored.body?.data?.nickname === '边界测试员' && me206Restored.body?.data?.city === '深圳' && me206Restored.body?.data?.gender === 0, brief(me206Restored.body?.data))

// 宠物收藏
const favList0 = await call('GET', '/api/pets/favorites', { token: adopter })
check('F01', '我的收藏列表（202）初始为 [101]', favList0.body?.code === 200 && favList0.body?.data?.length === 1 && favList0.body?.data?.[0]?.id === 101, brief((favList0.body?.data || []).map((p) => p.id)))
const favAdd = await call('POST', '/api/pets/103/favorite', { token: adopter })
const favList1 = await call('GET', '/api/pets/favorites', { token: adopter })
const favDel = await call('POST', '/api/pets/103/favorite', { token: adopter })
const favList2 = await call('GET', '/api/pets/favorites', { token: adopter })
check('F02', '收藏切换：收藏 103 → 列表 [101,103] → 再点取消 → 列表回到 [101]', favAdd.body?.data?.favorited === true && favList1.body?.data?.length === 2 && j(favList1.body.data.map((p) => p.id).sort()) === j([101, 103]) && favDel.body?.data?.favorited === false && favList2.body?.data?.length === 1 && favList2.body?.data?.[0]?.id === 101, `${j(favAdd.body?.data)} / ${j((favList1.body?.data || []).map((p) => p.id))} / ${j(favDel.body?.data)}`)
const favGhost = await call('POST', '/api/pets/999999/favorite', { token: adopter })
check('F03', '收藏不存在宠物返回业务码 404', favGhost.body?.code === 404, `code=${favGhost.body?.code}`)
const favOfflineProbe = await call('POST', '/api/pets/113/favorite', { token: adopter })
const favOfflineList = await call('GET', '/api/pets/favorites', { token: adopter })
info('F04', '收藏已下架宠物 113 的观察结果', `toggle=${j(favOfflineProbe.body?.data)}; 收藏列表=${j((favOfflineList.body?.data || []).map((p) => `${p.id}:${p.status}`))}`)
if (favOfflineProbe.body?.data?.favorited === true) await call('POST', '/api/pets/113/favorite', { token: adopter })

// 签到
const signBefore = await call('GET', '/api/user/sign/info', { token: bound })
check('S01', '签到信息（206 初始）：未签到、连续 0 天、积分 0、本月已签日为空', signBefore.body?.code === 200 && signBefore.body?.data?.signedToday === false && signBefore.body?.data?.continuousDays === 0 && signBefore.body?.data?.points === 0 && signBefore.body?.data?.monthSignedDays?.length === 0, brief(signBefore.body?.data))
const sign1 = await call('POST', '/api/user/sign', { token: bound })
check('S02', '每日签到成功：积分 +5、连续 1 天、积分余额 5、本月已签到日包含今天', sign1.body?.code === 200 && sign1.body?.data?.signedToday === true && sign1.body?.data?.pointsGain === 5 && sign1.body?.data?.continuousDays === 1 && sign1.body?.data?.points === 5 && sign1.body?.data?.monthSignedDays?.includes(dayOfMonth), brief(sign1.body?.data))
const sign2 = await call('POST', '/api/user/sign', { token: bound })
check('S03', '重复签到被拒绝（业务码 400，提示今日已签到）', sign2.body?.code === 400 && String(sign2.body?.message).includes('签到'), `code=${sign2.body?.code} msg=${sign2.body?.message}`)
const signInfoAfter = await call('GET', '/api/user/sign/info', { token: bound })
check('S04', '签到信息（签到后）：signedToday=true、pointsGain=5、points=5、连续 1 天', signInfoAfter.body?.data?.signedToday === true && signInfoAfter.body?.data?.pointsGain === 5 && signInfoAfter.body?.data?.points === 5 && signInfoAfter.body?.data?.continuousDays === 1, brief(signInfoAfter.body?.data))
// 并发签到：同一用户 5 个并发请求，只能成功 1 次
const signConcurrent = await Promise.all(Array.from({ length: 5 }, () => call('POST', '/api/user/sign', { token: vol })))
const signOkCount = signConcurrent.filter((r) => r.status === 200 && r.body?.code === 200).length
const signFailCodes = signConcurrent.filter((r) => !(r.status === 200 && r.body?.code === 200)).map((r) => `${r.status}/${r.body?.code}`)
const volInfo = await call('GET', '/api/user/sign/info', { token: vol })
check('S05', '并发签到（205 同时 5 次）：仅 1 次成功、其余业务码 400、积分只 +5（45→50）', signOkCount === 1 && signFailCodes.every((c) => c === '200/400') && volInfo.body?.data?.points === 50 && volInfo.body?.data?.signedToday === true, `ok=${signOkCount}, others=${signFailCodes.join(',')}, points=${volInfo.body?.data?.points}`)

// 消息
const unread202 = await call('GET', '/api/messages/unread-count', { token: adopter })
check('MS01', '未读数（202 初始）：1', unread202.body?.code === 200 && unread202.body?.data?.count === 1, brief(unread202.body?.data))
const msgAll = await call('GET', '/api/messages?page=1&size=20', { token: adopter })
check('MS02', '消息列表（202）：共 2 条，时间倒序（902 已读在前、901 未读在后）', msgAll.body?.code === 200 && msgAll.body?.data?.total === 2 && msgAll.body?.data?.list?.length === 2 && msgAll.body?.data?.list?.[0]?.id === 902 && msgAll.body?.data?.list?.[0]?.isRead === 1 && msgAll.body?.data?.list?.[1]?.id === 901 && msgAll.body?.data?.list?.[1]?.isRead === 0, brief(msgAll.body?.data?.list?.map((m) => `${m.id}:${m.isRead}`)))
const msgSys = await call('GET', '/api/messages?type=SYSTEM&size=20', { token: adopter })
const msgAd = await call('GET', '/api/messages?type=ADOPTION&size=20', { token: adopter })
const msgOrder0 = await call('GET', '/api/messages?type=ORDER&size=20', { token: adopter })
const msgBadType = await call('GET', '/api/messages?type=NOT_EXIST&size=20', { token: adopter })
check('MS03', '消息按类型筛选：SYSTEM=1、ADOPTION=1、ORDER=0、未知类型=0 且类型匹配', msgSys.body?.data?.total === 1 && msgSys.body.data.list.every((m) => m.type === 'SYSTEM') && msgAd.body?.data?.total === 1 && msgAd.body.data.list.every((m) => m.type === 'ADOPTION') && msgOrder0.body?.data?.total === 0 && msgBadType.body?.data?.total === 0, `${msgSys.body?.data?.total}/${msgAd.body?.data?.total}/${msgOrder0.body?.data?.total}/${msgBadType.body?.data?.total}`)
const msgPage2 = await call('GET', '/api/messages?page=2&size=1', { token: adopter })
check('MS04', '消息分页：page=2&size=1 返回 1 条（901），total=2', msgPage2.body?.data?.total === 2 && msgPage2.body?.data?.list?.length === 1 && msgPage2.body?.data?.list?.[0]?.id === 901, brief(msgPage2.body?.data?.list?.[0]))
const read901 = await call('POST', '/api/messages/901/read', { token: adopter })
const read901again = await call('POST', '/api/messages/901/read', { token: adopter })
const unread202b = await call('GET', '/api/messages/unread-count', { token: adopter })
const msgAll2 = await call('GET', '/api/messages?size=20', { token: adopter })
check('MS05', '单条标记已读：901 变为已读、未读数 1→0，重复标记幂等', read901.body?.code === 200 && read901again.body?.code === 200 && unread202b.body?.data?.count === 0 && msgAll2.body?.data?.list?.every((m) => m.isRead === 1), `unread=${unread202b.body?.data?.count}`)
const unread203a = await call('GET', '/api/messages/unread-count', { token: poster })
const crossRead = await call('POST', '/api/messages/903/read', { token: adopter })
const unread203b = await call('GET', '/api/messages/unread-count', { token: poster })
const msg203 = await call('GET', '/api/messages?size=20', { token: poster })
const ghostRead = await call('POST', '/api/messages/999999/read', { token: adopter })
check('MS06', '越权标记他人消息(903)/不存在消息(999999)均返回业务码 404 且他人消息保持未读', crossRead.body?.code === 404 && ghostRead.body?.code === 404 && unread203a.body?.data?.count === 1 && unread203b.body?.data?.count === 1 && msg203.body?.data?.list?.find((m) => m.id === 903)?.isRead === 0, `cross=${crossRead.body?.code}/${crossRead.body?.message} ghost=${ghostRead.body?.code}, 203unread=${unread203b.body?.data?.count}`)
const readAll203 = await call('POST', '/api/messages/read-all', { token: poster })
const readAll203again = await call('POST', '/api/messages/read-all', { token: poster })
const unread203c = await call('GET', '/api/messages/unread-count', { token: poster })
const msg203b = await call('GET', '/api/messages?size=20', { token: poster })
check('MS07', '全部已读：203 未读数 1→0、全部 isRead=1，重复调用幂等', readAll203.body?.code === 200 && readAll203again.body?.code === 200 && unread203c.body?.data?.count === 0 && msg203b.body?.data?.list?.every((m) => m.isRead === 1), `unread=${unread203c.body?.data?.count}`)
const unread206pre = await call('GET', '/api/messages/unread-count', { token: bound })
check('MS08', '用户 206 初始未读数为 0（906 已读）', unread206pre.body?.data?.count === 0, `count=${unread206pre.body?.data?.count}`)

// 上传
const fdTxt = new FormData()
fdTxt.append('file', new Blob(['hello'], { type: 'text/plain' }), 'qa.txt')
const upTxt = await call('POST', '/api/upload', { token: adopter, form: fdTxt })
check('U01', '上传非图片类型(.txt)被拒绝（业务码 400）', upTxt.body?.code === 400 && String(upTxt.body?.message).includes('jpg'), `http=${upTxt.status} body=${upTxt.text.slice(0, 120)}`)
const upNoFile = await call('POST', '/api/upload', { token: adopter, form: new FormData() })
check('U02', '上传缺少 file 字段应返回 4xx 而非 500', upNoFile.status >= 400 && upNoFile.status < 500, `http=${upNoFile.status} body=${upNoFile.text.slice(0, 120)}`)
const pngBytes = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAFgwJ/lQnGXQAAAABJRU5ErkJggg==', 'base64')
const fdPng = new FormData()
fdPng.append('file', new Blob([pngBytes], { type: 'image/png' }), 'qa.png')
const upPng = await call('POST', '/api/upload', { token: adopter, form: fdPng })
const uploadedUrl = upPng.body?.data
let upFileRes = { status: 0, buf: null, type: '' }
if (uploadedUrl) {
  try {
    const rr = await fetch(BASE + uploadedUrl)
    upFileRes = { status: rr.status, buf: Buffer.from(await rr.arrayBuffer()), type: rr.headers.get('content-type') || '' }
  } catch (e) { upFileRes = { status: 0, buf: null, type: String(e) } }
}
check('U03', '上传 PNG 成功：返回 /files/yyyyMMdd/32位hex.png 且可访问（HTTP 200、字节一致）', upPng.body?.code === 200 && /^\/files\/\d{8}\/[a-f0-9]{32}\.png$/.test(uploadedUrl || '') && upFileRes.status === 200 && upFileRes.buf?.equals(pngBytes), `url=${uploadedUrl} http=${upFileRes.status} bytes=${upFileRes.buf?.length}`)
const bigPng = Buffer.alloc(Math.floor(5.5 * 1024 * 1024), 1)
const fdBig = new FormData()
fdBig.append('file', new Blob([bigPng], { type: 'image/png' }), 'big.png')
const upBig = await call('POST', '/api/upload', { token: adopter, form: fdBig })
check('U04', '上传超过 5MB 的图片应返回 4xx（文件过大提示）而非 500/断连', upBig.status >= 400 && upBig.status < 500, `http=${upBig.status} body=${String(upBig.text).slice(0, 140)}`)

// =========================================================================
// 5. 后台只读基线
// =========================================================================
section('5. 后台只读基线（管理端 3 号站）')
const dash = await call('GET', '/admin/dashboard', { token: admin3 })
const dd = dash.body?.data || {}
check('ADM01', '工作台 KPI 字段完整且数值与基线一致（宠物 17/待领养 11/已领养 3/待审 3/举报 1/进行中活动 4/待发货 4）', dash.body?.code === 200 && ['totalPets', 'waitingPets', 'adoptedPets', 'pendingApplications', 'todayOrders', 'toShipOrders', 'ongoingActivities', 'pendingReports'].every((k) => typeof dd[k] === 'number') && dd.totalPets === 17 && dd.waitingPets === 11 && dd.adoptedPets === 3 && dd.pendingApplications === 3 && dd.pendingReports === 1 && dd.ongoingActivities === 4 && dd.toShipOrders === 4 && dd.todayOrders >= 0 && dd.todayOrders <= 18, j(dd))

const trend30 = await call('GET', '/admin/stats/trend?days=30', { token: admin3 })
const tr30 = trend30.body?.data || []
check('ADM02', '趋势统计 days=30：返回 30 条、日期升序、首尾日期正确、字段完整', trend30.body?.code === 200 && tr30.length === 30 && tr30[0].date === ymd(shiftDays(-29)) && tr30[29].date === todayStr && tr30.every((r, i) => i === 0 || r.date > tr30[i - 1].date) && tr30.every((r) => ['date', 'newPets', 'newApplications', 'adopted', 'newOrders', 'pageViews'].every((k) => k in r)), `len=${tr30.length} first=${tr30[0]?.date} last=${tr30[29]?.date}`)
const yRow = tr30.find((r) => r.date === yesterdayStr)
check('ADM03', '趋势统计历史日期取 daily_stat 种子值：昨日 newPets=1/newApplications=2/adopted=1/newOrders=1/pageViews=211', !!yRow && yRow.newPets === 1 && yRow.newApplications === 2 && yRow.adopted === 1 && yRow.newOrders === 1 && yRow.pageViews === 211, j(yRow))
const trend0 = await call('GET', '/admin/stats/trend?days=0', { token: admin3 })
const trendNeg = await call('GET', '/admin/stats/trend?days=-5', { token: admin3 })
const trend999 = await call('GET', '/admin/stats/trend?days=999', { token: admin3 })
check('ADM04', '趋势统计参数钳制：days=0→1、days=-5→1、days=999→90', trend0.body?.data?.length === 1 && trendNeg.body?.data?.length === 1 && trend999.body?.data?.length === 90 && trend0.body.data[0].date === todayStr, `${trend0.body?.data?.length}/${trendNeg.body?.data?.length}/${trend999.body?.data?.length}`)

const catRes = await call('GET', '/admin/stats/category', { token: admin3 })
const cat = catRes.body?.data || {}
const speciesMap = Object.fromEntries((cat.petSpecies || []).map((x) => [x.name, Number(x.value)]))
const statusMap = Object.fromEntries((cat.petStatus || []).map((x) => [x.name, Number(x.value)]))
const orderCatMap = Object.fromEntries((cat.orderCategory || []).map((x) => [x.name, Number(x.value)]))
check('ADM05', '类别分布：宠物物种 猫9/狗6/其他2；状态 待领养11/审核中3/已领养3', catRes.body?.code === 200 && speciesMap['猫'] === 9 && speciesMap['狗'] === 6 && speciesMap['其他'] === 2 && statusMap['待领养'] === 11 && statusMap['审核中'] === 3 && statusMap['已领养'] === 3 && (cat.petStatus || []).length === 3, j({ speciesMap, statusMap }))
check('ADM06', '类别分布：订单商品类别聚合 宠物粮8/驱虫药5/其他5（合计 18）', orderCatMap['宠物粮'] === 8 && orderCatMap['驱虫药'] === 5 && orderCatMap['其他'] === 5 && Object.values(orderCatMap).reduce((a, b) => a + b, 0) === 18, j(orderCatMap))

const adminUsers = await call('GET', '/admin/users', { token: admin3 })
check('ADM07', '往来用户列表：5 人（202-206）且手机号全部脱敏', adminUsers.body?.code === 200 && adminUsers.body?.data?.length === 5 && j(adminUsers.body.data.map((u) => u.id).sort()) === j([202, 203, 204, 205, 206]) && adminUsers.body.data.every((u) => !!u.phone && u.phone.includes('****')), brief(adminUsers.body?.data?.map((u) => `${u.id}:${u.phone}`)))
const adminUsersKw = await call('GET', '/admin/users?keyword=' + encodeURIComponent('志愿者'), { token: admin3 })
check('ADM08', '往来用户按关键词「志愿者」筛选：仅命中 205 救助志愿者', adminUsersKw.body?.data?.length === 1 && adminUsersKw.body?.data?.[0]?.id === 205, brief(adminUsersKw.body?.data?.map((u) => u.nickname)))
const adminUsersNone = await call('GET', '/admin/users?keyword=' + encodeURIComponent('不存在关键词'), { token: admin3 })
check('ADM09', '往来用户关键词无结果返回空数组', adminUsersNone.body?.code === 200 && adminUsersNone.body?.data?.length === 0, `len=${adminUsersNone.body?.data?.length}`)
const adminUsers1 = await call('GET', '/admin/users', { token: admin1 })
check('ADM10', '管理员数据隔离：1 号站无领养/订单往来用户，列表为空', adminUsers1.body?.code === 200 && adminUsers1.body?.data?.length === 0, `len=${adminUsers1.body?.data?.length}`)

const shAdmin3 = await call('GET', '/admin/shelter', { token: admin3 })
check('ADM11', '后台读取救助站资料（admin3）：id=3、名称正确、certStatus=2', shAdmin3.body?.code === 200 && shAdmin3.body?.data?.id === 3 && shAdmin3.body?.data?.name === '爪爪星球测试救助站' && shAdmin3.body?.data?.certStatus === 2, brief(shAdmin3.body?.data))
const shAdmin1 = await call('GET', '/admin/shelter', { token: admin1 })
check('ADM12', '管理员数据隔离：admin1 只读到 1 号站资料（id=1）', shAdmin1.body?.data?.id === 1 && shAdmin1.body?.data?.name === '阳光流浪动物救助站', brief(shAdmin1.body?.data))

// 后台宠物只读
const apList = await call('GET', '/admin/pets', { token: admin3 })
check('ADM13', '后台宠物列表（admin3）：18 只且全部归属 3 号站（含已下架 113）', apList.body?.code === 200 && apList.body?.data?.length === 18 && apList.body.data.every((p) => p.shelterId === 3) && apList.body.data.some((p) => p.id === 113 && p.status === 3), `len=${apList.body?.data?.length}`)
const apList1 = await call('GET', '/admin/pets', { token: admin1 })
check('ADM14', '管理员数据隔离：admin1 后台宠物列表仅 5 只且归属 1 号站', apList1.body?.data?.length === 5 && apList1.body.data.every((p) => p.shelterId === 1), `len=${apList1.body?.data?.length}`)
const apPage = await call('GET', '/admin/pets/page?page=1&pageSize=10', { token: admin3 })
check('ADM15', '后台宠物分页默认展示全部状态：total=18、第 1 页 10 条', apPage.body?.code === 200 && apPage.body?.data?.total === 18 && apPage.body?.data?.list?.length === 10, `total=${apPage.body?.data?.total} len=${apPage.body?.data?.list?.length}`)
const apPageOff = await call('GET', '/admin/pets/page?status=3&page=1&pageSize=10', { token: admin3 })
check('ADM16', '后台按状态筛选已下架(3)：total=1 且 id=113', apPageOff.body?.data?.total === 1 && apPageOff.body?.data?.list?.[0]?.id === 113, `total=${apPageOff.body?.data?.total}`)
const apPage0 = await call('GET', '/admin/pets/page?status=0&page=1&pageSize=5', { token: admin3 })
const apPageCat = await call('GET', '/admin/pets/page?species=' + encodeURIComponent('猫') + '&pageSize=50', { token: admin3 })
const apPageKw = await call('GET', '/admin/pets/page?keyword=' + encodeURIComponent('团子'), { token: admin3 })
check('ADM17', '后台宠物筛选：待领养 total=11；猫 total=9；关键词团子命中 101', apPage0.body?.data?.total === 11 && apPageCat.body?.data?.total === 9 && apPageKw.body?.data?.total === 1 && apPageKw.body?.data?.list?.[0]?.id === 101, `${apPage0.body?.data?.total}/${apPageCat.body?.data?.total}/${apPageKw.body?.data?.total}`)
const apPage4 = await call('GET', '/admin/pets/page?page=4&pageSize=5', { token: admin3 })
check('ADM18', '后台宠物分页边界：page=4&pageSize=5 返回 3 条（18 总数）', apPage4.body?.data?.total === 18 && apPage4.body?.data?.list?.length === 3, `len=${apPage4.body?.data?.list?.length}`)
const ap101 = await call('GET', '/admin/pets/101', { token: admin3 })
const ap113 = await call('GET', '/admin/pets/113', { token: admin3 })
check('ADM19', '后台宠物详情可读取已下架宠物（113 status=3），也可读取正常宠物 101', ap101.body?.data?.id === 101 && ap113.body?.data?.id === 113 && ap113.body?.data?.status === 3, `${ap101.body?.data?.id}/${ap113.body?.data?.status}`)
const apCross = await call('GET', '/admin/pets/101', { token: admin1 })
const apGhost = await call('GET', '/admin/pets/999999', { token: admin3 })
check('ADM20', '跨站读取宠物 101 返回业务码 404；不存在宠物返回 404', apCross.body?.code === 404 && apGhost.body?.code === 404, `${apCross.body?.code}/${apGhost.body?.code}`)

// 后台领养申请只读
const aaAll = await call('GET', '/admin/adoptions?page=1&size=20', { token: admin3 })
const aa0 = await call('GET', '/admin/adoptions?status=0&page=1&size=10', { token: admin3 })
const aa1 = await call('GET', '/admin/adoptions?status=1&size=10', { token: admin3 })
const aa2 = await call('GET', '/admin/adoptions?status=2&size=10', { token: admin3 })
const aa3 = await call('GET', '/admin/adoptions?status=3&size=10', { token: admin3 })
check('ADM21', '后台申请列表基线：总数 10（待审 3 / 通过 3 / 驳回 2 / 已取消 2）且筛选结果状态一致', aaAll.body?.code === 200 && aaAll.body?.data?.total === 10 && aa0.body?.data?.total === 3 && aa0.body.data.list.every((x) => x.application.status === 0) && aa1.body?.data?.total === 3 && aa2.body?.data?.total === 2 && aa3.body?.data?.total === 2 && aaAll.body.data.list.every((x) => x.petName && x.application), `${aaAll.body?.data?.total}:${aa0.body?.data?.total}/${aa1.body?.data?.total}/${aa2.body?.data?.total}/${aa3.body?.data?.total}`)
const aaKw = await call('GET', '/admin/adoptions?keyword=' + encodeURIComponent('林小满') + '&size=20', { token: admin3 })
const aaKwNo = await call('GET', '/admin/adoptions?keyword=ADQA202612200101&size=20', { token: admin3 })
const aaKwGhost = await call('GET', '/admin/adoptions?keyword=' + encodeURIComponent('零结果关键字') + '&size=20', { token: admin3 })
check('ADM22', '后台申请关键词筛选：林小满 3 条、appNo 精确 1 条、无结果 0 条', aaKw.body?.data?.total === 3 && aaKw.body.data.list.every((x) => x.application.realName === '林小满') && aaKwNo.body?.data?.total === 1 && aaKwNo.body?.data?.list?.[0]?.application?.id === 101 && aaKwGhost.body?.data?.total === 0, `${aaKw.body?.data?.total}/${aaKwNo.body?.data?.total}/${aaKwGhost.body?.data?.total}`)
const aaP2 = await call('GET', '/admin/adoptions?page=2&size=4', { token: admin3 })
check('ADM23', '后台申请分页：page=2&size=4 返回 4 条，total=10', aaP2.body?.data?.total === 10 && aaP2.body?.data?.list?.length === 4, `len=${aaP2.body?.data?.list?.length}`)
const aa101 = await call('GET', '/admin/adoptions/101', { token: admin3 })
check('ADM24', '后台申请详情 101：含 2 条时间线、宠物名称/封面、申请人昵称', aa101.body?.code === 200 && aa101.body?.data?.application?.id === 101 && aa101.body?.data?.timeline?.length === 2 && aa101.body?.data?.petName === '团子' && aa101.body?.data?.petCover && aa101.body?.data?.applicantNickname === '领养测试员', brief(aa101.body?.data)?.slice(0, 220))
const aaCross = await call('GET', '/admin/adoptions/101', { token: admin1 })
const aaGhost = await call('GET', '/admin/adoptions/999999', { token: admin3 })
const aaList1 = await call('GET', '/admin/adoptions?size=10', { token: admin1 })
check('ADM25', '管理员数据隔离：admin1 不可读 3 号站申请（详情 404、列表为空）；不存在申请 404', aaCross.body?.code === 404 && aaGhost.body?.code === 404 && aaList1.body?.code === 200 && aaList1.body?.data?.total === 0, `${aaCross.body?.code}/${aaGhost.body?.code}/admin1Total=${aaList1.body?.data?.total}`)

// 后台商品只读
const apr = await call('GET', '/admin/products?page=1&size=20', { token: admin3 })
const aprFood = await call('GET', '/admin/products?category=' + encodeURIComponent('宠物粮') + '&size=20', { token: admin3 })
const aprOff = await call('GET', '/admin/products?status=0&size=20', { token: admin3 })
const aprKw = await call('GET', '/admin/products?keyword=' + encodeURIComponent('猫粮') + '&size=20', { token: admin3 })
const aprNo = await call('GET', '/admin/products?keyword=' + encodeURIComponent('无此商品') + '&size=20', { token: admin3 })
check('ADM26', '后台商品列表（admin3）：8 个；宠物粮 3（201/202/208）；下架(status=0) 1 个(206)；关键词猫粮命中 201；无结果 0', apr.body?.code === 200 && apr.body?.data?.total === 8 && apr.body.data.list.every((p) => p.shelterId === 3) && aprFood.body?.data?.total === 3 && j(aprFood.body.data.list.map((p) => p.id).sort((a, b) => a - b)) === j([201, 202, 208]) && aprOff.body?.data?.total === 1 && aprOff.body.data.list[0].id === 206 && aprKw.body?.data?.total === 1 && aprKw.body?.data?.list?.[0]?.id === 201 && aprNo.body?.data?.total === 0, `${apr.body?.data?.total}/${aprFood.body?.data?.total}/${aprOff.body?.data?.total}/${aprKw.body?.data?.total}/${aprNo.body?.data?.total}`)
const aprP2 = await call('GET', '/admin/products?page=2&size=5', { token: admin3 })
check('ADM27', '后台商品分页：page=2&size=5 返回 3 条，total=8', aprP2.body?.data?.total === 8 && aprP2.body?.data?.list?.length === 3, `len=${aprP2.body?.data?.list?.length}`)
const apr1 = await call('GET', '/admin/products?size=20', { token: admin1 })
check('ADM28', '管理员数据隔离：admin1 商品列表仅 3 个且全部归属 1 号站', apr1.body?.data?.total === 3 && apr1.body.data.list.every((p) => p.shelterId === 1), `total=${apr1.body?.data?.total}`)

// 后台活动只读
const aact = await call('GET', '/admin/activities', { token: admin3 })
const aactList = aact.body?.data || []
const aactMap = Object.fromEntries(aactList.map((a) => [a.id, a]))
check('ADM29', '后台活动列表（admin3）：8 个（201-208），包含已关闭 206(status=2/CLOSED) 与未发布 207(status=0/DRAFT/未预热)', aact.body?.code === 200 && aactList.length === 8 && j(aactList.map((a) => a.id).sort()) === j([201, 202, 203, 204, 205, 206, 207, 208]) && aactMap[206]?.status === 2 && aactMap[206]?.phase === 'CLOSED' && aactMap[207]?.status === 0 && aactMap[207]?.phase === 'DRAFT' && aactMap[201]?.warmedUp === 0 && aactMap[201]?.remainStock === 10, brief(aactList.map((a) => `${a.id}:${a.status}:${a.phase}:${a.warmedUp}`)))
const aact1 = await call('GET', '/admin/activities', { token: admin1 })
check('ADM30', '管理员数据隔离：admin1 活动列表仅 3 个且归属 1 号站', aact1.body?.data?.length === 3 && aact1.body.data.every((a) => a.shelterId === 1), `len=${aact1.body?.data?.length}`)
const aact201 = await call('GET', '/admin/activities/201', { token: admin3 })
const aact207 = await call('GET', '/admin/activities/207', { token: admin3 })
const aactCross = await call('GET', '/admin/activities/201', { token: admin1 })
const aactGhost = await call('GET', '/admin/activities/999999', { token: admin3 })
check('ADM31', '后台活动详情：201/未发布 207 均可读；跨站 201 与不存在活动返回 404', aact201.body?.data?.id === 201 && aact207.body?.data?.id === 207 && aact207.body?.data?.status === 0 && aactCross.body?.code === 404 && aactGhost.body?.code === 404, `${aact201.body?.data?.id}/${aact207.body?.data?.status}/${aactCross.body?.code}/${aactGhost.body?.code}`)

// 后台订单只读
const aoAll = await call('GET', '/admin/orders?page=1&size=50', { token: admin3 })
const ao1 = await call('GET', '/admin/orders?status=1&size=50', { token: admin3 })
const ao2 = await call('GET', '/admin/orders?status=2&size=50', { token: admin3 })
const ao3 = await call('GET', '/admin/orders?status=3&size=50', { token: admin3 })
check('ADM32', '后台订单列表基线：total=18，待发货 4 / 已发货 4 / 已完成 10 且状态一致', aoAll.body?.code === 200 && aoAll.body?.data?.total === 18 && ao1.body?.data?.total === 4 && ao1.body.data.list.every((x) => x.order?.status === 1) && ao2.body?.data?.total === 4 && ao3.body?.data?.total === 10, `${aoAll.body?.data?.total}:${ao1.body?.data?.total}/${ao2.body?.data?.total}/${ao3.body?.data?.total}`)
const aoKwName = await call('GET', '/admin/orders?keyword=' + encodeURIComponent('林小满') + '&size=50', { token: admin3 })
const aoKwNo = await call('GET', '/admin/orders?keyword=2026122000000000617&size=50', { token: admin3 })
const aoKwPhone = await call('GET', '/admin/orders?keyword=13900002005&size=50', { token: admin3 })
check('ADM33', '后台订单关键词筛选：收货人林小满=4、订单号 617=1、手机号 13900002005=4', aoKwName.body?.data?.total === 4 && aoKwNo.body?.data?.total === 1 && aoKwNo.body?.data?.list?.[0]?.order?.id === 617 && aoKwPhone.body?.data?.total === 4, `${aoKwName.body?.data?.total}/${aoKwNo.body?.data?.total}/${aoKwPhone.body?.data?.total}`)
const aoP4 = await call('GET', '/admin/orders?page=4&size=5', { token: admin3 })
check('ADM34', '后台订单分页：page=4&size=5 返回 3 条，total=18', aoP4.body?.data?.total === 18 && aoP4.body?.data?.list?.length === 3, `len=${aoP4.body?.data?.list?.length}`)
const ao601 = await call('GET', '/admin/orders/601', { token: admin3 })
const o601 = ao601.body?.data || {}
check('ADM35', '订单详情 601：商品名/买家昵称/收货人/脱敏手机号/状态名正确', ao601.body?.code === 200 && o601.productName === '公益狗粮 5kg（进行中）' && o601.buyerNickname === '领养测试员' && o601.order?.receiver === '林小满' && o601.order?.receiverPhone === '139****2002' && o601.statusName === 'PENDING_SHIP', brief(o601))
check('ADM36', '订单号精度：响应中两处 orderNo 均为字符串且与原始 19 位订单号一致（无精度丢失）', o601.orderNo === '2026122000000000601' && o601.order?.orderNo === '2026122000000000601' && (ao601.text.match(/"orderNo":"2026122000000000601"/g) || []).length >= 2 && !/"orderNo":\s*\d/.test(ao601.text), `raw=${ao601.text.match(/"orderNo":[^,}]+/g)?.join(' | ')}`)
const aoAdmin1 = await call('GET', '/admin/orders?size=10', { token: admin1 })
const aoAdmin1Detail = await call('GET', '/admin/orders/601', { token: admin1 })
const aoGhost = await call('GET', '/admin/orders/999999', { token: admin3 })
check('ADM37', '管理员数据隔离：admin1 订单列表为空、跨站订单详情 404；不存在订单 404', aoAdmin1.body?.data?.total === 0 && aoAdmin1Detail.body?.code === 404 && aoGhost.body?.code === 404, `${aoAdmin1.body?.data?.total}/${aoAdmin1Detail.body?.code}/${aoGhost.body?.code}`)

// 后台举报只读
const arAll = await call('GET', '/admin/reports?page=1&size=10', { token: admin3 })
const ar0 = await call('GET', '/admin/reports?status=0&size=10', { token: admin3 })
const ar2 = await call('GET', '/admin/reports?status=2&size=10', { token: admin3 })
const ar1 = await call('GET', '/admin/reports?status=1&size=10', { token: admin3 })
check('ADM38', '举报列表（admin3）：共 2 条（701 待处理 / 702 已驳回）；待处理 1、已驳回 1、已下架 0；含动态内容与举报人', arAll.body?.code === 200 && arAll.body?.data?.total === 2 && j(arAll.body.data.list.map((x) => x.report.id).sort()) === j([701, 702]) && ar0.body?.data?.total === 1 && ar0.body?.data?.list?.[0]?.report?.id === 701 && ar2.body?.data?.total === 1 && ar1.body?.data?.total === 0 && ar0.body.data.list[0].postContent && ar0.body.data.list[0].reporter === '领养测试员', `${arAll.body?.data?.total}:${ar0.body?.data?.total}/${ar2.body?.data?.total}/${ar1.body?.data?.total}`)
const arAdmin1 = await call('GET', '/admin/reports?size=10', { token: admin1 })
check('ADM39', '管理员数据隔离：admin1 举报列表仅含本站 1 条（id=1）', arAdmin1.body?.data?.total === 1 && arAdmin1.body?.data?.list?.[0]?.report?.id === 1, brief(arAdmin1.body?.data?.list?.[0]?.report?.id))

// 后台动态只读
const aposts = await call('GET', '/admin/posts?page=1&size=20', { token: admin3 })
const aposts1 = await call('GET', '/admin/posts?status=1&size=20', { token: admin3 })
const aposts0 = await call('GET', '/admin/posts?status=0&size=20', { token: admin3 })
const apostsCity = await call('GET', '/admin/posts?city=' + encodeURIComponent('北京') + '&size=20', { token: admin3 })
const apostsKw = await call('GET', '/admin/posts?keyword=' + encodeURIComponent('团子') + '&size=20', { token: admin3 })
check('APM01', '后台动态列表基线：共 15 条（正常 15 / 下架 0）；城市北京 3；关键词团子 1（301）', aposts.body?.code === 200 && aposts.body?.data?.total === 15 && aposts1.body?.data?.total === 15 && aposts0.body?.data?.total === 0 && apostsCity.body?.data?.total === 3 && apostsCity.body.data.list.every((p) => p.city === '北京') && apostsKw.body?.data?.total === 1 && apostsKw.body?.data?.list?.[0]?.id === 301, `${aposts.body?.data?.total}/${aposts1.body?.data?.total}/${aposts0.body?.data?.total}/${apostsCity.body?.data?.total}/${apostsKw.body?.data?.total}`)
const apostsItem = apostsKw.body?.data?.list?.[0] || {}
check('APM02', '后台动态字段完整：作者昵称/图片数组/话题/点赞评论数/状态', apostsItem.nickname === '社区发帖员' && j(apostsItem.images) === j(['/static/pet/naitang.jpg']) && apostsItem.topic === '毛孩子日常' && apostsItem.likeCount === 3 && apostsItem.commentCount === 2 && apostsItem.status === 1, brief(apostsItem))
const apostsP2 = await call('GET', '/admin/posts?page=2&size=5', { token: admin3 })
const apostsP4 = await call('GET', '/admin/posts?page=4&size=5', { token: admin3 })
check('APM03', '后台动态分页：page=2&size=5 返回 5 条；page=4 返回 0 条（共 15 条）', apostsP2.body?.data?.list?.length === 5 && apostsP4.body?.data?.total === 15 && apostsP4.body?.data?.list?.length === 0, `${apostsP2.body?.data?.list?.length}/${apostsP4.body?.data?.list?.length}`)

// 后台须知只读
const anHist = await call('GET', '/admin/notice', { token: admin3 })
check('ADM40', '须知版本历史（admin3）：2 个版本，v2 为当前发布(status=1)、v1 为历史(status=2)', anHist.body?.code === 200 && anHist.body?.data?.length === 2 && anHist.body.data[0].versionNo === 2 && anHist.body.data[0].status === 1 && anHist.body.data[1].versionNo === 1 && anHist.body.data[1].status === 2, brief(anHist.body?.data?.map((n) => `${n.versionNo}:${n.status}`)))
const anHist1 = await call('GET', '/admin/notice', { token: admin1 })
check('ADM41', '管理员数据隔离：admin1 须知历史仅 1 条（1 号站 v1）', anHist1.body?.data?.length === 1 && anHist1.body?.data?.[0]?.versionNo === 1, `len=${anHist1.body?.data?.length}`)

// =========================================================================
// 6. 领养全流程
// =========================================================================
section('6. 领养申请全流程')
const mine0 = await call('GET', '/api/adoptions/mine', { token: adopter })
const mine0List = mine0.body?.data || []
check('AD01', '我的申请列表（202 基线）：3 条（101 待审 / 102 通过 / 104 已取消）且带宠物名/封面/申请人昵称', mine0.body?.code === 200 && mine0List.length === 3 && j(mine0List.map((x) => x.application.id).sort()) === j([101, 102, 104]) && mine0List.every((x) => x.petName && x.petCover && x.applicantNickname === '领养测试员'), brief(mine0List.map((x) => `${x.application.id}:${x.application.status}:${x.petName}`)))
const ad101 = await call('GET', '/api/adoptions/101', { token: adopter })
check('AD02', '申请详情 101（本人）：状态 0、宠物团子、时间线 2 条（提交申请/审核中）', ad101.body?.code === 200 && ad101.body?.data?.application?.id === 101 && ad101.body?.data?.application?.status === 0 && ad101.body?.data?.petName === '团子' && ad101.body?.data?.timeline?.length === 2 && ad101.body.data.timeline[0].node === '提交申请' && ad101.body.data.timeline[1].node === '救助站审核中', brief(ad101.body?.data)?.slice(0, 200))
const ad101Other = await call('GET', '/api/adoptions/101', { token: poster })
const adGhost = await call('GET', '/api/adoptions/999999', { token: adopter })
check('AD03', '申请详情越权/不存在：他人查看 101 与不存在申请均返回业务码 404', ad101Other.body?.code === 404 && adGhost.body?.code === 404, `${ad101Other.body?.code}/${adGhost.body?.code}`)

const adoptBase = { petId: 114, realName: '林小满', phone: '13900002002', city: '上海', occupation: '产品经理', housing: '整租一居室', hasExperience: 1, familyAgree: 1, reason: '希望给芝麻糊一个温暖的家' }
const adBadPhone = await call('POST', '/api/adoptions', { token: adopter, json: { ...adoptBase, phone: '12345' } })
const adBlankName = await call('POST', '/api/adoptions', { token: adopter, json: { ...adoptBase, realName: '  ' } })
const adNoAgree = await call('POST', '/api/adoptions', { token: adopter, json: { ...adoptBase, familyAgree: 0 } })
const adNoPet = await call('POST', '/api/adoptions', { token: adopter, json: { ...adoptBase, petId: null } })
const adBlankReason = await call('POST', '/api/adoptions', { token: adopter, json: { ...adoptBase, reason: '' } })
const adBlankHousing = await call('POST', '/api/adoptions', { token: adopter, json: { ...adoptBase, housing: '' } })
const adLongReason = await call('POST', '/api/adoptions', { token: adopter, json: { ...adoptBase, reason: '因'.repeat(1001) } })
check('AD04', '提交申请参数校验：手机号/姓名/家人同意/宠物/原因/居住情况/原因超长 均返回 HTTP 400', [adBadPhone, adBlankName, adNoAgree, adNoPet, adBlankReason, adBlankHousing, adLongReason].every((r) => r.status === 400 && r.body?.code === 400), [adBadPhone, adBlankName, adNoAgree, adNoPet, adBlankReason, adBlankHousing, adLongReason].map((r) => r.status).join(','))
const adGhostPet = await call('POST', '/api/adoptions', { token: adopter, json: { ...adoptBase, petId: 999999 } })
const adOffPet = await call('POST', '/api/adoptions', { token: adopter, json: { ...adoptBase, petId: 113 } })
const adLockedPet = await call('POST', '/api/adoptions', { token: poster, json: { ...adoptBase, petId: 101, realName: '周阿哲', phone: '13900002003' } })
check('AD05', '提交申请业务校验：不存在宠物 404、已下架宠物 113 返回 404、已被他人锁定审核中的宠物 101 返回 409', adGhostPet.body?.code === 404 && adOffPet.body?.code === 404 && adLockedPet.body?.code === 409, `${adGhostPet.body?.code}/${adOffPet.body?.code}/${adLockedPet.body?.code}`)

const sub114 = await call('POST', '/api/adoptions', { token: adopter, json: adoptBase })
const app114 = sub114.body?.data?.id
check('AD06', '提交申请成功：返回申请 ID', sub114.body?.code === 200 && app114 > 0, brief(sub114.body))
const pet114a = await call('GET', '/api/pets/114')
check('AD07', '提交后宠物联动：114 状态变为审核中(1)，C 端详情仍可访问', pet114a.body?.data?.status === 1, `status=${pet114a.body?.data?.status}`)
const subDup = await call('POST', '/api/adoptions', { token: adopter, json: adoptBase })
const subByOther = await call('POST', '/api/adoptions', { token: poster, json: { ...adoptBase, realName: '周阿哲', phone: '13900002003' } })
check('AD08', '重复申请：同一用户重复提交 409；其他用户申请审核中宠物 409（并发锁宠）', subDup.body?.code === 409 && subByOther.body?.code === 409, `${subDup.body?.code}/${subByOther.body?.code}`)
const mine1 = await call('GET', '/api/adoptions/mine', { token: adopter })
check('AD09', '我的申请列表更新为 4 条，含新申请（宠物芝麻糊）', mine1.body?.data?.length === 4 && mine1.body.data.some((x) => x.application.id === app114 && x.petName === '芝麻糊' && x.application.status === 0), `len=${mine1.body?.data?.length}`)
const ad114 = await call('GET', `/api/adoptions/${app114}`, { token: adopter })
check('AD10', '申请详情（本人新申请）：时间线 2 条（提交申请/审核中）', ad114.body?.data?.timeline?.length === 2 && ad114.body?.data?.application?.status === 0, `timeline=${ad114.body?.data?.timeline?.length}`)
const cancelOther = await call('POST', `/api/adoptions/${app114}/cancel`, { token: poster })
check('AD11', '他人不可撤回申请（业务码 404）', cancelOther.body?.code === 404, `code=${cancelOther.body?.code}`)
const cancelOk = await call('POST', `/api/adoptions/${app114}/cancel`, { token: adopter })
const pet114b = await call('GET', '/api/pets/114')
const ad114b = await call('GET', `/api/adoptions/${app114}`, { token: adopter })
check('AD12', '本人撤回待审核申请成功：申请状态 3、宠物回到待领养 0、时间线新增「用户取消申请」', cancelOk.body?.code === 200 && pet114b.body?.data?.status === 0 && ad114b.body?.data?.application?.status === 3 && ad114b.body?.data?.timeline?.length === 3 && ad114b.body.data.timeline[2].node === '用户取消申请', `pet=${pet114b.body?.data?.status} app=${ad114b.body?.data?.application?.status} timeline=${(ad114b.body?.data?.timeline || []).map((t) => t.node).join('/')}`)
const cancelAgain = await call('POST', `/api/adoptions/${app114}/cancel`, { token: adopter })
check('AD13', '重复撤回已取消申请返回业务码 409', cancelAgain.body?.code === 409, `code=${cancelAgain.body?.code}`)

// 审核通过
const sub114b = await call('POST', '/api/adoptions', { token: adopter, json: adoptBase })
const app114b = sub114b.body?.data?.id
const apprCross = await call('POST', `/admin/adoptions/${app114b}/approve`, { token: admin1 })
check('AD14', '跨站管理员审核 3 号站申请返回业务码 404', apprCross.body?.code === 404, `code=${apprCross.body?.code}`)
const apprOk = await call('POST', `/admin/adoptions/${app114b}/approve`, { token: admin3 })
const pet114c = await call('GET', '/api/pets/114')
const ad114c = await call('GET', `/api/adoptions/${app114b}`, { token: adopter })
check('AD15', '审核通过：申请→1、宠物→已领养(2)、时间线新增「审核通过」', apprOk.body?.code === 200 && pet114c.body?.data?.status === 2 && ad114c.body?.data?.application?.status === 1 && ad114c.body?.data?.application?.reviewerId === 201 && ad114c.body?.data?.timeline?.some((t) => t.node === '审核通过'), `pet=${pet114c.body?.data?.status} app=${ad114c.body?.data?.application?.status} timeline=${(ad114c.body?.data?.timeline || []).map((t) => t.node).join('/')}`)
const apprAgain = await call('POST', `/admin/adoptions/${app114b}/approve`, { token: admin3 })
const rejectApproved = await call('POST', `/admin/adoptions/${app114b}/reject`, { token: admin3, json: { reason: '重复处理' } })
const cancelApproved = await call('POST', `/api/adoptions/${app114b}/cancel`, { token: adopter })
check('AD16', '状态机防重复：已通过申请再次通过/驳回/撤回均返回业务码 409', apprAgain.body?.code === 409 && rejectApproved.body?.code === 409 && cancelApproved.body?.code === 409, `${apprAgain.body?.code}/${rejectApproved.body?.code}/${cancelApproved.body?.code}`)

// 审核驳回
const sub116 = await call('POST', '/api/adoptions', { token: adopter, json: { ...adoptBase, petId: 116, reason: '想领养糯米' } })
const app116 = sub116.body?.data?.id
const rejEmpty = await call('POST', `/admin/adoptions/${app116}/reject`, { token: admin3, json: { reason: '   ' } })
const rejCross = await call('POST', `/admin/adoptions/${app116}/reject`, { token: admin1, json: { reason: '越权驳回' } })
check('AD17', '驳回校验：原因为空返回业务码 400；跨站管理员驳回返回 404', rejEmpty.body?.code === 400 && rejCross.body?.code === 404, `${rejEmpty.body?.code}/${rejCross.body?.code}`)
const rejOk = await call('POST', `/admin/adoptions/${app116}/reject`, { token: admin3, json: { reason: '当前居住环境不适合饲养兔子' } })
const pet116 = await call('GET', '/api/pets/116')
const ad116 = await call('GET', `/api/adoptions/${app116}`, { token: adopter })
check('AD18', '审核驳回：申请→2 记录原因、宠物→待领养(0)、时间线新增「审核驳回」', rejOk.body?.code === 200 && pet116.body?.data?.status === 0 && ad116.body?.data?.application?.status === 2 && ad116.body?.data?.application?.rejectReason === '当前居住环境不适合饲养兔子' && ad116.body?.data?.timeline?.some((t) => t.node === '审核驳回'), `pet=${pet116.body?.data?.status} app=${ad116.body?.data?.application?.status} reason=${ad116.body?.data?.application?.rejectReason}`)
const rejAgain = await call('POST', `/admin/adoptions/${app116}/reject`, { token: admin3, json: { reason: '重复驳回' } })
check('AD19', '重复驳回已处理申请返回业务码 409', rejAgain.body?.code === 409, `code=${rejAgain.body?.code}`)

// 并发抢同一只宠物
const [cA, cB] = await Promise.all([
  call('POST', '/api/adoptions', { token: adopter, json: { ...adoptBase, petId: 115, realName: '林小满', phone: '13900002002', reason: '并发申请甲' } }),
  call('POST', '/api/adoptions', { token: poster, json: { ...adoptBase, petId: 115, realName: '周阿哲', phone: '13900002003', reason: '并发申请乙' } }),
])
const pet115 = await call('GET', '/api/pets/115')
const cCodes = [cA.body?.code, cB.body?.code].sort((x, y) => x - y)
check('AD20', '两个用户并发申请同一只宠物(115)：仅 1 个成功、另 1 个 409，宠物状态为审核中(1)', j(cCodes) === j([200, 409]) && pet115.body?.data?.status === 1, `codes=${j(cCodes)}, petStatus=${pet115.body?.data?.status}`)

// =========================================================================
// 7. 订单 / 抢购 / 活动状态
// =========================================================================
section('7. 公益订单与抢购')
const mineOrd = await call('GET', '/api/orders/mine?page=1&size=20', { token: adopter })
const moList = mineOrd.body?.data?.list || []
check('OR01', '我的订单（202 基线）：共 4 单（601/605/615 待发货 + 610 已发货），含商品名/封面/状态名', mineOrd.body?.code === 200 && mineOrd.body?.data?.total === 4 && j(moList.map((x) => x.orderNo).sort()) === j(['2026122000000000601', '2026122000000000605', '2026122000000000610', '2026122000000000615']) && moList.every((x) => x.productName && x.cover && x.statusName) && moList.find((x) => x.orderNo === '2026122000000000610')?.order?.status === 2, brief(moList.map((x) => `${x.orderNo?.slice(-3)}:${x.order?.status}`)))
const mineOrd1 = await call('GET', '/api/orders/mine?status=1&size=20', { token: adopter })
const mineOrd2 = await call('GET', '/api/orders/mine?status=2&size=20', { token: adopter })
const mineOrd3 = await call('GET', '/api/orders/mine?status=3&size=20', { token: adopter })
const mineOrd9 = await call('GET', '/api/orders/mine?status=9&size=20', { token: adopter })
check('OR02', '我的订单状态筛选：待发货 3 / 已发货 1 / 已完成 0 / 非法状态 0', mineOrd1.body?.data?.total === 3 && mineOrd1.body.data.list.every((x) => x.order?.status === 1) && mineOrd2.body?.data?.total === 1 && mineOrd2.body?.data?.list?.[0]?.order?.status === 2 && mineOrd3.body?.data?.total === 0 && mineOrd9.body?.data?.total === 0, `${mineOrd1.body?.data?.total}/${mineOrd2.body?.data?.total}/${mineOrd3.body?.data?.total}/${mineOrd9.body?.data?.total}`)
const mineOrdP2 = await call('GET', '/api/orders/mine?page=2&size=2', { token: adopter })
check('OR03', '我的订单分页：page=2&size=2 返回 2 条，total=4', mineOrdP2.body?.data?.total === 4 && mineOrdP2.body?.data?.list?.length === 2, `len=${mineOrdP2.body?.data?.list?.length}`)

const ord601 = await call('GET', '/api/orders/2026122000000000601', { token: adopter })
check('OR04', '订单详情 601（本人）：字段/商品/状态正确，订单号以字符串返回', ord601.body?.code === 200 && ord601.body?.data?.orderNo === '2026122000000000601' && ord601.body?.data?.order?.orderNo === '2026122000000000601' && ord601.body?.data?.productName === '公益狗粮 5kg（进行中）' && ord601.body?.data?.buyerNickname === '领养测试员' && ord601.body?.data?.order?.status === 1 && ord601.body?.data?.statusName === 'PENDING_SHIP' && ord601.body?.data?.order?.receiver === '林小满', brief(ord601.body?.data)?.slice(0, 240))
check('OR05', '订单详情 JSON 中 19 位订单号未被序列化为数字（无 JS 精度丢失）', !/"orderNo":\s*\d/.test(ord601.text) && (ord601.text.match(/"orderNo":"2026122000000000601"/g) || []).length >= 2, ord601.text.match(/"orderNo":[^,}]+/g)?.join(' | '))
const ordOther = await call('GET', '/api/orders/2026122000000000602', { token: adopter })
const ordGhost = await call('GET', '/api/orders/999999999999999999', { token: adopter })
check('OR06', '订单详情越权/不存在：他人订单 602 返回 404；不存在订单返回 404', ordOther.body?.code === 404 && ordGhost.body?.code === 404, `${ordOther.body?.code}/${ordGhost.body?.code}`)

const confirmOther = await call('POST', '/api/orders/2026122000000000602/confirm', { token: adopter })
const confirmUnshipped = await call('POST', '/api/orders/2026122000000000601/confirm', { token: adopter })
const confirmGhost = await call('POST', '/api/orders/999999999999999999/confirm', { token: adopter })
check('OR07', '确认收货前置校验：他人订单/待发货订单/不存在订单均返回业务码 409', confirmOther.body?.code === 409 && confirmUnshipped.body?.code === 409 && confirmGhost.body?.code === 409, `${confirmOther.body?.code}/${confirmUnshipped.body?.code}/${confirmGhost.body?.code}`)
const confirmOk = await call('POST', '/api/orders/2026122000000000610/confirm', { token: adopter })
const ord610 = await call('GET', '/api/orders/2026122000000000610', { token: adopter })
const mineOrd3b = await call('GET', '/api/orders/mine?status=3&size=20', { token: adopter })
check('OR08', '确认收货成功：610 状态 2→3（statusName=DONE），已发货列表 1→0、已完成 0→1', confirmOk.body?.code === 200 && ord610.body?.data?.order?.status === 3 && ord610.body?.data?.statusName === 'DONE' && mineOrd2.body?.data?.total === 1 && mineOrd3b.body?.data?.total === 1 && mineOrd3b.body?.data?.list?.[0]?.orderNo === '2026122000000000610', `status=${ord610.body?.data?.order?.status} doneTotal=${mineOrd3b.body?.data?.total}`)
const confirmAgain = await call('POST', '/api/orders/2026122000000000610/confirm', { token: adopter })
check('OR09', '重复确认收货返回业务码 409', confirmAgain.body?.code === 409, `code=${confirmAgain.body?.code}`)

// 订单状态轮询
const st601 = await call('GET', '/api/orders/2026122000000000601/status', { token: adopter })
check('OR10', '订单状态轮询（601 本人）：PENDING_SHIP，物流字段为空', st601.body?.code === 200 && st601.body?.data?.status === 'PENDING_SHIP' && st601.body?.data?.orderNo === '2026122000000000601' && !st601.body?.data?.logisticsNo, brief(st601.body?.data))
const st602owner = await call('GET', '/api/orders/2026122000000000602/status', { token: poster })
check('OR11', '订单状态轮询（602 本人，已发货）：返回 SHIPPED 及物流公司/单号', st602owner.body?.code === 200 && st602owner.body?.data?.status === 'SHIPPED' && st602owner.body?.data?.logisticsCompany === '顺丰速运' && st602owner.body?.data?.logisticsNo === 'SF2026122000602', brief(st602owner.body?.data))
const st602other = await call('GET', '/api/orders/2026122000000000602/status', { token: adopter })
const stGhost = await call('GET', '/api/orders/123456789012345678/status', { token: adopter })
check('OR12', '订单状态轮询越权/不存在：他人订单 404、不存在订单 404', st602other.body?.code === 404 && stGhost.body?.code === 404, `${st602other.body?.code}/${stGhost.body?.code}`)

// 后台发货
const shipBlank = await call('POST', '/admin/orders/601/ship', { token: admin3, json: { company: '顺丰速运', logisticsNo: '   ' } })
const shipNoField = await call('POST', '/admin/orders/601/ship', { token: admin3, json: { company: '顺丰速运' } })
check('OR13', '发货校验：物流单号空白或缺失返回业务码 400', shipBlank.body?.code === 400 && shipNoField.body?.code === 400, `${shipBlank.body?.code}/${shipNoField.body?.code}`)
const shipCross = await call('POST', '/admin/orders/601/ship', { token: admin1, json: { company: '顺丰速运', logisticsNo: 'SFX' } })
const shipGhost = await call('POST', '/admin/orders/999999/ship', { token: admin3, json: { logisticsNo: 'X1' } })
const shipDoneOrder = await call('POST', '/admin/orders/602/ship', { token: admin3, json: { company: '顺丰速运', logisticsNo: 'SFX2' } })
check('OR14', '发货异常：跨站 404、不存在订单 404、已发货订单 409', shipCross.body?.code === 404 && shipGhost.body?.code === 404 && shipDoneOrder.body?.code === 409, `${shipCross.body?.code}/${shipGhost.body?.code}/${shipDoneOrder.body?.code}`)
const shipOk = await call('POST', '/admin/orders/601/ship', { token: admin3, json: { company: '顺丰速运', logisticsNo: 'SFQA2026122001' } })
const ao601After = await call('GET', '/admin/orders/601', { token: admin3 })
const ao1After = await call('GET', '/admin/orders?status=1&size=50', { token: admin3 })
check('OR15', '发货成功：601 状态 1→2，记录物流公司/单号/发货时间；待发货总数 4→3', shipOk.body?.code === 200 && ao601After.body?.data?.order?.status === 2 && ao601After.body?.data?.statusName === 'SHIPPED' && ao601After.body?.data?.order?.logisticsCompany === '顺丰速运' && ao601After.body?.data?.order?.logisticsNo === 'SFQA2026122001' && !!ao601After.body?.data?.order?.shipTime && ao1After.body?.data?.total === 3, `status=${ao601After.body?.data?.order?.status} toShip=${ao1After.body?.data?.total}`)
const shipAgain = await call('POST', '/admin/orders/601/ship', { token: admin3, json: { company: '顺丰速运', logisticsNo: 'SFQA2' } })
check('OR16', '重复发货返回业务码 409（条件更新防并发）', shipAgain.body?.code === 409, `code=${shipAgain.body?.code}`)
const msgOrderAfter = await call('GET', '/api/messages?type=ORDER&size=20', { token: adopter })
check('OR17', '发货后通知买家 202：新增 ORDER 类型消息「已发货」', msgOrderAfter.body?.code === 200 && msgOrderAfter.body?.data?.list?.some((m) => m.type === 'ORDER' && String(m.title).includes('已发货') && String(m.content).includes('SFQA2026122001')), brief(msgOrderAfter.body?.data?.list?.map((m) => `${m.title}:${m.isRead}`)))

// 抢购
const grab202Unwarmed = await call('POST', '/api/mall/flash/202/grab', { token: poster, json: grabBody('周阿哲', '13900002003', '北京市朝阳区测试街 8 号') })
check('FL01', '未预热活动抢购返回 NOT_WARMED（不扣库存）', grab202Unwarmed.body?.code === 200 && grab202Unwarmed.body?.data?.state === 'NOT_WARMED', brief(grab202Unwarmed.body))
const grabClosed = await call('POST', '/api/mall/flash/206/grab', { token: donor, json: grabBody('陈果果', '13900002004', '广州市天河区测试巷 6 号') })
check('FL02', '已关闭活动抢购返回业务码 409', grabClosed.body?.code === 409, `code=${grabClosed.body?.code} msg=${grabClosed.body?.message}`)
const grabGhostAct = await call('POST', '/api/mall/flash/999999/grab', { token: adopter, json: grabBody('林小满') })
check('FL03', '不存在活动抢购返回业务码 404（非 NOT_WARMED 假成功）', grabGhostAct.body?.code === 404, `code=${grabGhostAct.body?.code}`)
const grabBadPhone = await call('POST', '/api/mall/flash/201/grab', { token: adopter, json: grabBody('林小满', '12345') })
const grabNoReceiver = await call('POST', '/api/mall/flash/201/grab', { token: adopter, json: { receiverPhone: '13900002002', address: '上海市静安区测试路 3 号' } })
const grabLongReceiver = await call('POST', '/api/mall/flash/201/grab', { token: adopter, json: grabBody('收'.repeat(33)) })
const grabLongAddr = await call('POST', '/api/mall/flash/201/grab', { token: adopter, json: grabBody('林小满', '13900002002', '址'.repeat(129)) })
check('FL04', '抢购参数校验（未开始扣减前）：非法手机号/缺收货人/收货人>32字/地址>128字 均返回 HTTP 400', [grabBadPhone, grabNoReceiver, grabLongReceiver, grabLongAddr].every((r) => r.status === 400 && r.body?.code === 400), [grabBadPhone, grabNoReceiver, grabLongReceiver, grabLongAddr].map((r) => r.status).join(','))

const mon201a = await call('GET', '/admin/activities/201/monitor', { token: admin3 })
check('FL05', '活动 201 预热前监控：dbStock=10、redisStock=null、dbOrders=0、warmedUp=0、redisBoughtUsers=0', mon201a.body?.code === 200 && mon201a.body?.data?.dbStock === 10 && mon201a.body?.data?.redisStock == null && mon201a.body?.data?.dbOrders === 0 && mon201a.body?.data?.warmedUp === 0 && mon201a.body?.data?.redisBoughtUsers === 0, j(mon201a.body?.data))
const warmCross = await call('POST', '/admin/activities/201/warmup', { token: admin1 })
const monCross = await call('GET', '/admin/activities/201/monitor', { token: admin1 })
const warmGhost = await call('POST', '/admin/activities/999999/warmup', { token: admin3 })
const monGhost = await call('GET', '/admin/activities/999999/monitor', { token: admin3 })
check('FL06', '预热/监控越权与不存在：跨站 404、不存在 404', warmCross.body?.code === 404 && monCross.body?.code === 404 && warmGhost.body?.code === 404 && monGhost.body?.code === 404, `${warmCross.body?.code}/${monCross.body?.code}/${warmGhost.body?.code}/${monGhost.body?.code}`)
const warm201 = await call('POST', '/admin/activities/201/warmup', { token: admin3 })
const mon201b = await call('GET', '/admin/activities/201/monitor', { token: admin3 })
check('FL07', '预热活动 201 成功：Redis 库存=10、warmedUp=1、dbOrders=0', warm201.body?.code === 200 && mon201b.body?.data?.redisStock === 10 && mon201b.body?.data?.warmedUp === 1 && mon201b.body?.data?.dbStock === 10 && mon201b.body?.data?.dbOrders === 0, j(mon201b.body?.data))
const warmAgain = await call('POST', '/admin/activities/201/warmup', { token: admin3 })
check('FL08', '活动已开始后重复预热返回业务码 409', warmAgain.body?.code === 409, `code=${warmAgain.body?.code}`)

const grab201 = await call('POST', '/api/mall/flash/201/grab', { token: adopter, json: grabBody('林小满', '13900002002', '上海市静安区测试路 3 号 1 室') })
const orderNoA = grab201.body?.data?.orderNo
check('FL09', '抢购 201 成功：返回 ASYNC_PROCESSING 与订单号', grab201.body?.code === 200 && grab201.body?.data?.state === 'ASYNC_PROCESSING' && !!orderNoA && /^\d+$/.test(String(orderNoA)), brief(grab201.body?.data))
const pollA = await poll(async () => (await call('GET', `/api/orders/${orderNoA}/status`, { token: adopter })).body?.data, (d) => d && d.status && d.status !== 'CREATING')
check('FL10', 'MQ 异步下单完成：轮询订单状态由 CREATING 变为 PENDING_SHIP', pollA?.status === 'PENDING_SHIP' && String(pollA?.orderNo) === String(orderNoA), brief(pollA))
const mon201c = await call('GET', '/admin/activities/201/monitor', { token: admin3 })
check('FL11', '抢购后实时一致：Redis 库存 9、DB 库存 9、订单数 1、已购用户 1', mon201c.body?.data?.redisStock === 9 && mon201c.body?.data?.dbStock === 9 && mon201c.body?.data?.dbOrders === 1 && mon201c.body?.data?.redisBoughtUsers === 1, j(mon201c.body?.data))
const grab201Dup = await call('POST', '/api/mall/flash/201/grab', { token: adopter, json: grabBody('林小满') })
check('FL12', '同一用户重复抢购 201 返回 LIMITED（一人一单，库存不变）', grab201Dup.body?.data?.state === 'LIMITED', brief(grab201Dup.body?.data))
const actsAfterGrab = await call('GET', '/api/mall/activities/201')
check('FL13', 'C 端活动详情 201 剩余库存同步为 9', actsAfterGrab.body?.data?.remainStock === 9, `remain=${actsAfterGrab.body?.data?.remainStock}`)

// 新建活动 A：完整生命周期（编辑 / 发布 / 预热 / 抢购 / 改禁 / 关闭）
const tAStart = fmtLocal(shiftHours(-1))
const tAEnd = fmtLocal(shiftHours(48))
const aA = await call('POST', '/admin/activities', { token: admin3, json: { title: 'QA全量活动A', productId: 202, flashPrice: 0, totalStock: 10, startTime: tAStart, endTime: tAEnd } })
const actA = aA.body?.data?.id
check('FL14', '新增活动 A 成功（未发布，返回 ID）', aA.body?.code === 200 && actA > 0, brief(aA.body))
const cActA0 = await call('GET', `/api/mall/activities/${actA}`)
const admActA0 = await call('GET', `/admin/activities/${actA}`, { token: admin3 })
check('FL15', '未发布活动 A：C 端详情 404；后台详情可读（status=0、phase=DRAFT、warmedUp=0、库存 10、未预热）', cActA0.body?.code === 404 && admActA0.body?.data?.status === 0 && admActA0.body?.data?.phase === 'DRAFT' && admActA0.body?.data?.warmedUp === 0 && admActA0.body?.data?.totalStock === 10 && admActA0.body?.data?.remainStock === 10, `c=${cActA0.body?.code} admin=${brief(admActA0.body?.data)?.slice(0, 140)}`)
const aAUpd = await call('PUT', `/admin/activities/${actA}`, { token: admin3, json: { title: 'QA全量活动A(改)', productId: 202, flashPrice: 1.5, totalStock: 8, startTime: tAStart, endTime: tAEnd } })
const admActA1 = await call('GET', `/admin/activities/${actA}`, { token: admin3 })
check('FL16', '编辑未预热活动 A 成功：标题/价格/库存/商品更新', aAUpd.body?.code === 200 && admActA1.body?.data?.title === 'QA全量活动A(改)' && Number(admActA1.body?.data?.flashPrice) === 1.5 && admActA1.body?.data?.totalStock === 8 && admActA1.body?.data?.productId === 202, brief(admActA1.body?.data)?.slice(0, 180))
const aAStatus = await call('POST', `/admin/activities/${actA}/status?status=1`, { token: admin3 })
const cActA1 = await call('GET', `/api/mall/activities/${actA}`)
const actsListA = await call('GET', '/api/mall/activities')
check('FL17', '发布活动 A(status=1)：C 端详情可见（ONGOING、库存 8）且出现在活动列表', aAStatus.body?.code === 200 && cActA1.body?.code === 200 && cActA1.body?.data?.status === 1 && cActA1.body?.data?.phase === 'ONGOING' && cActA1.body?.data?.remainStock === 8 && (actsListA.body?.data || []).some((a) => a.id === actA), `c=${cActA1.body?.code} phase=${cActA1.body?.data?.phase}`)
const warmA = await call('POST', `/admin/activities/${actA}/warmup`, { token: admin3 })
const monA1 = await call('GET', `/admin/activities/${actA}/monitor`, { token: admin3 })
check('FL18', '预热活动 A：Redis 库存=8、warmedUp=1', warmA.body?.code === 200 && monA1.body?.data?.redisStock === 8 && monA1.body?.data?.dbStock === 8 && monA1.body?.data?.warmedUp === 1, j(monA1.body?.data))
const aAUpdWarmed = await call('PUT', `/admin/activities/${actA}`, { token: admin3, json: { title: '预热后修改', productId: 202, flashPrice: 0, totalStock: 20, startTime: tAStart, endTime: tAEnd } })
check('FL19', '已预热活动不可编辑：返回业务码 409', aAUpdWarmed.body?.code === 409, `code=${aAUpdWarmed.body?.code}`)
const grabA = await call('POST', `/api/mall/flash/${actA}/grab`, { token: poster, json: grabBody('周阿哲', '13900002003', '北京市朝阳区测试街 8 号') })
const orderNoA2 = grabA.body?.data?.orderNo
const pollA2 = await poll(async () => (await call('GET', `/api/orders/${orderNoA2}/status`, { token: poster })).body?.data, (d) => d && d.status && d.status !== 'CREATING')
const monA2 = await call('GET', `/admin/activities/${actA}/monitor`, { token: admin3 })
check('FL20', '活动 A 抢购并异步下单成功；监控 7/7/1 一致', grabA.body?.data?.state === 'ASYNC_PROCESSING' && pollA2?.status === 'PENDING_SHIP' && monA2.body?.data?.redisStock === 7 && monA2.body?.data?.dbStock === 7 && monA2.body?.data?.dbOrders === 1, `grab=${grabA.body?.data?.state} poll=${pollA2?.status} mon=${j(monA2.body?.data)}`)
const closeA = await call('POST', `/admin/activities/${actA}/status?status=2`, { token: admin3 })
const monA3 = await call('GET', `/admin/activities/${actA}/monitor`, { token: admin3 })
const cActA2 = await call('GET', `/api/mall/activities/${actA}`)
check('FL21', '关闭活动 A：状态→2、清除 Redis 预热(warmedUp=0/redisStock=null)、C 端详情 404', closeA.body?.code === 200 && monA3.body?.data?.warmedUp === 0 && monA3.body?.data?.redisStock == null && monA3.body?.data?.dbStock === 7 && cActA2.body?.code === 404, `mon=${j(monA3.body?.data)} c=${cActA2.body?.code}`)
const grabClosedA = await call('POST', `/api/mall/flash/${actA}/grab`, { token: adopter, json: grabBody('林小满') })
const warmClosedA = await call('POST', `/admin/activities/${actA}/warmup`, { token: admin3 })
const closeCross = await call('POST', '/admin/activities/201/status?status=2', { token: admin1 })
const statusGhost = await call('POST', '/admin/activities/999999/status?status=1', { token: admin3 })
check('FL22', '关闭后：抢购 409、再次预热 409；跨站改状态 404、不存在活动改状态 404', grabClosedA.body?.code === 409 && warmClosedA.body?.code === 409 && closeCross.body?.code === 404 && statusGhost.body?.code === 404, `${grabClosedA.body?.code}/${warmClosedA.body?.code}/${closeCross.body?.code}/${statusGhost.body?.code}`)

// 活动 B：空请求体/空 JSON 校验
const aB = await call('POST', '/admin/activities', { token: admin3, json: { title: 'QA全量活动B', productId: 202, flashPrice: 0, totalStock: 2, startTime: tAStart, endTime: tAEnd } })
const actB = aB.body?.data?.id
await call('POST', `/admin/activities/${actB}/status?status=1`, { token: admin3 })
await call('POST', `/admin/activities/${actB}/warmup`, { token: admin3 })
const grabBEmptyJson = await call('POST', `/api/mall/flash/${actB}/grab`, { token: adopter, json: {} })
check('FL23', '抢购传空对象 {} 触发字段校验返回 HTTP 400', grabBEmptyJson.status === 400 && grabBEmptyJson.body?.code === 400, `http=${grabBEmptyJson.status} ${grabBEmptyJson.text.slice(0, 100)}`)
// 活动 P：未发布草稿直接预热 → 自动上架发布（管理端「预热并发布」）
const aPub = await call('POST', '/admin/activities', { token: admin3, json: { title: 'QA全量活动P(预热发布)', productId: 202, flashPrice: 0, totalStock: 3, startTime: tAStart, endTime: tAEnd } })
const actPub = aPub.body?.data?.id
const admPub0 = await call('GET', `/admin/activities/${actPub}`, { token: admin3 })
const warmPub = await call('POST', `/admin/activities/${actPub}/warmup`, { token: admin3 })
const admPub1 = await call('GET', `/admin/activities/${actPub}`, { token: admin3 })
const cActPub = await call('GET', `/api/mall/activities/${actPub}`)
check('FL23B', '未发布草稿活动 P 直接预热：自动发布（status 0→1）、warmedUp=1、C 端可见（ONGOING、剩余 3）', aPub.body?.code === 200 && admPub0.body?.data?.status === 0 && warmPub.body?.code === 200 && admPub1.body?.data?.status === 1 && admPub1.body?.data?.warmedUp === 1 && cActPub.body?.code === 200 && cActPub.body?.data?.phase === 'ONGOING' && cActPub.body?.data?.remainStock === 3, `before=${admPub0.body?.data?.status} warm=${warmPub.body?.code} after=${admPub1.body?.data?.status}/${admPub1.body?.data?.warmedUp} c=${cActPub.body?.code}`)
await call('POST', `/admin/activities/${actPub}/status?status=2`, { token: admin3 })
const grabBNoBody = await call('POST', `/api/mall/flash/${actB}/grab`, { token: adopter })
check('FL24', '抢购完全缺少请求体（无收货信息）应被拒绝返回 4xx（不得创建无收货人订单）', grabBNoBody.status >= 400 && grabBNoBody.status < 500, `http=${grabBNoBody.status} body=${String(grabBNoBody.text).slice(0, 200)}`)

// 活动 C：并发防超卖（库存 3，5 人并发抢）
const aC = await call('POST', '/admin/activities', { token: admin3, json: { title: 'QA全量活动C-并发', productId: 208, flashPrice: 0, totalStock: 3, startTime: tAStart, endTime: tAEnd } })
const actC = aC.body?.data?.id
await call('POST', `/admin/activities/${actC}/status?status=1`, { token: admin3 })
const warmC = await call('POST', `/admin/activities/${actC}/warmup`, { token: admin3 })
const monC0 = await call('GET', `/admin/activities/${actC}/monitor`, { token: admin3 })
check('FL25', '并发活动 C 准备完成：库存 3 已预热到 Redis', aC.body?.code === 200 && warmC.body?.code === 200 && monC0.body?.data?.redisStock === 3 && monC0.body?.data?.dbStock === 3 && monC0.body?.data?.warmedUp === 1, j(monC0.body?.data))
const grabbers = [
  ['adopter', adopter, '林小满', '13900002002', '上海市静安区测试路 3 号'],
  ['poster', poster, '周阿哲', '13900002003', '北京市朝阳区测试街 8 号'],
  ['donor', donor, '陈果果', '13900002004', '广州市天河区测试巷 6 号'],
  ['vol', vol, '苏小禾', '13900002005', '上海市徐汇区测试弄 9 号'],
  ['bound', bound, '何一一', '13900002006', '深圳市南山区测试道 2 号'],
]
const grabC = await Promise.all(grabbers.map(([n, tk, r, p, a]) => call('POST', `/api/mall/flash/${actC}/grab`, { token: tk, json: grabBody(r, p, a) })))
const winPairs = grabC.map((r, i) => ({ state: r.body?.data?.state, orderNo: r.body?.data?.orderNo, token: grabbers[i][1] })).filter((x) => !!x.orderNo)
const states = grabC.map((r) => r.body?.data?.state)
const winOrders = winPairs.map((x) => x.orderNo)
check('FL26', '5 人并发抢库存 3：恰好 3 个 ASYNC_PROCESSING、2 个 SOLD_OUT，无 500', grabC.every((r) => r.status === 200 && r.body?.code === 200) && states.filter((s) => s === 'ASYNC_PROCESSING').length === 3 && states.filter((s) => s === 'SOLD_OUT').length === 2 && winOrders.length === 3 && new Set(winOrders).size === 3, `states=${j(states)}`)
const winStatus = await Promise.all(winPairs.map((w) => poll(async () => (await call('GET', `/api/orders/${w.orderNo}/status`, { token: w.token })).body?.data, (d) => d && d.status && d.status !== 'CREATING')))
const monCFinal = await poll(async () => (await call('GET', `/admin/activities/${actC}/monitor`, { token: admin3 })).body?.data, (d) => d && d.dbOrders === 3 && d.dbStock === 0, 50, 300)
check('FL27', '并发抢购结果落库：3 笔订单均创建成功(PENDING_SHIP)、Redis 库存 0、DB 库存 0、订单数 3、已购用户 3', winStatus.every((s) => s && s.status === 'PENDING_SHIP') && monCFinal?.redisStock === 0 && monCFinal?.dbStock === 0 && monCFinal?.dbOrders === 3 && monCFinal?.redisBoughtUsers === 3, `poll=${j(winStatus.map((s) => s?.status))} mon=${j(monCFinal)}`)
const actCFinal = await call('GET', `/api/mall/activities/${actC}`)
check('FL28', '活动 C 抢完后 C 端状态为 SOLD_OUT、剩余库存 0', actCFinal.body?.data?.phase === 'SOLD_OUT' && actCFinal.body?.data?.remainStock === 0, j({ phase: actCFinal.body?.data?.phase, remain: actCFinal.body?.data?.remainStock }))

// 种子活动其他阶段状态
const warm203 = await call('POST', '/admin/activities/203/warmup', { token: admin3 })
const grab203 = await call('POST', '/api/mall/flash/203/grab', { token: donor, json: grabBody('陈果果', '13900002004', '广州市天河区测试巷 6 号') })
check('FL29', '已售罄活动 203（已预热）抢购返回 SOLD_OUT', warm203.body?.code === 200 && grab203.body?.data?.state === 'SOLD_OUT', `warm=${warm203.body?.code} state=${grab203.body?.data?.state}`)
const warm204 = await call('POST', '/admin/activities/204/warmup', { token: admin3 })
const grab204 = await call('POST', '/api/mall/flash/204/grab', { token: vol, json: grabBody('苏小禾', '13900002005', '上海市徐汇区测试弄 9 号') })
check('FL30', '未开始活动 204（已预热）抢购返回 NOT_STARTED', warm204.body?.code === 200 && grab204.body?.data?.state === 'NOT_STARTED', `warm=${warm204.body?.code} state=${grab204.body?.data?.state}`)
const warm205 = await call('POST', '/admin/activities/205/warmup', { token: admin3 })
const grab205 = await call('POST', '/api/mall/flash/205/grab', { token: bound, json: grabBody('何一一', '13900002006', '深圳市南山区测试道 2 号') })
check('FL31', '已结束活动 205（已预热）抢购返回 ENDED', warm205.body?.code === 200 && grab205.body?.data?.state === 'ENDED', `warm=${warm205.body?.code} state=${grab205.body?.data?.state}`)

// 活动创建/编辑参数校验
const aBadTime = await call('POST', '/admin/activities', { token: admin3, json: { title: '时间倒置', productId: 201, totalStock: 5, startTime: tAEnd, endTime: tAStart } })
const aBadStock = await call('POST', '/admin/activities', { token: admin3, json: { title: '零库存', productId: 201, totalStock: 0, startTime: tAStart, endTime: tAEnd } })
const aBadTitle = await call('POST', '/admin/activities', { token: admin3, json: { title: '   ', productId: 201, totalStock: 5, startTime: tAStart, endTime: tAEnd } })
const aBadProductCross = await call('POST', '/admin/activities', { token: admin3, json: { title: '外站商品', productId: 1, totalStock: 5, startTime: tAStart, endTime: tAEnd } })
const aBadProductGhost = await call('POST', '/admin/activities', { token: admin3, json: { title: '不存在商品', productId: 999999, totalStock: 5, startTime: tAStart, endTime: tAEnd } })
check('FL32', '新增活动校验：结束早于开始 400、库存 0 返回 HTTP 400、标题空白 HTTP 400、外站商品 400、不存在商品 400', aBadTime.body?.code === 400 && aBadStock.status === 400 && aBadStock.body?.code === 400 && aBadTitle.status === 400 && aBadProductCross.body?.code === 400 && aBadProductGhost.body?.code === 400, `${aBadTime.body?.code}/${aBadStock.status}/${aBadTitle.status}/${aBadProductCross.body?.code}/${aBadProductGhost.body?.code}`)
const updActGhost = await call('PUT', '/admin/activities/999999', { token: admin3, json: { title: '不存在', productId: 201, flashPrice: 0, totalStock: 5, startTime: tAStart, endTime: tAEnd } })
check('FL33', '编辑不存在的活动返回业务码 404', updActGhost.body?.code === 404, `code=${updActGhost.body?.code}`)

// =========================================================================
// 8. 社区写操作 / 治理 / 关注 / 举报
// =========================================================================
section('8. 社区写操作与后台治理')
const pubBlank = await call('POST', '/api/posts', { token: adopter, json: { content: '   ' } })
const pubLong = await call('POST', '/api/posts', { token: adopter, json: { content: '长'.repeat(2001) } })
const pubImgs10 = await call('POST', '/api/posts', { token: adopter, json: { content: '十张图', images: Array.from({ length: 10 }, () => '/static/pet/orange.jpg') } })
const pubNoContent = await call('POST', '/api/posts', { token: adopter, json: {} })
check('CM01', '发帖参数校验：空白内容/超 2000 字/超 9 张图/缺内容 均返回 HTTP 400', [pubBlank, pubLong, pubImgs10, pubNoContent].every((r) => r.status === 400 && r.body?.code === 400), [pubBlank, pubLong, pubImgs10, pubNoContent].map((r) => r.status).join(','))

const pubA = await call('POST', '/api/posts', { token: adopter, json: { content: 'QA 全量测试：今天带团子去晒太阳啦！', images: ['/static/pet/naitang.jpg', '/static/pet/orange.jpg', '/static/pet/naitang.jpg'], cover: '/static/pet/orange.jpg', topic: '领养日记' } })
const postA = pubA.body?.data?.id
const detA = await call('GET', `/api/posts/${postA}`)
const dA = detA.body?.data || {}
check('CM02', '发布动态成功（多图去重+选定封面置顶+默认取用户城市上海）', pubA.body?.code === 200 && postA > 0 && dA.nickname === '领养测试员' && dA.city === '上海' && j(dA.images) === j(['/static/pet/orange.jpg', '/static/pet/naitang.jpg']) && dA.cover === '/static/pet/orange.jpg' && dA.topic === '领养日记' && dA.likeCount === 0 && dA.commentCount === 0 && dA.liked === false, brief(dA))

const postCContent = '<script>alert(1)</script>' + '字'.repeat(1975)
const pubC = await call('POST', '/api/posts', { token: adopter, json: { content: postCContent } })
const postC = pubC.body?.data?.id
const detC = await call('GET', `/api/posts/${postC}`)
check('CM03', '边界：恰好 2000 字动态发布成功，内容原样保存（HTML 字符不丢失）', pubC.body?.code === 200 && detC.body?.data?.content?.length === 2000 && detC.body.data.content === postCContent && detC.body?.data?.images?.length === 0, `len=${detC.body?.data?.content?.length}`)
const delC = await call('DELETE', `/api/posts/${postC}`, { token: adopter })
const detC2 = await call('GET', `/api/posts/${postC}`)
check('CM04', '作者删除自己的动态（2000 字动态）成功，详情 404', delC.body?.code === 200 && detC2.body?.code === 404, `${delC.body?.code}/${detC2.body?.code}`)

const pubB = await call('POST', '/api/posts', { token: poster, json: { content: 'QA 后台下架测试动态', city: '北京', topic: '毛孩子日常' } })
const postB = pubB.body?.data?.id
const detB = await call('GET', `/api/posts/${postB}`)
check('CM05', '无图动态发布成功：images=[] 且无封面', pubB.body?.code === 200 && postB > 0 && detB.body?.data?.images?.length === 0 && (detB.body?.data?.cover ?? null) === null && detB.body?.data?.city === '北京', brief(detB.body?.data))

// 评论
const cmEmpty = await call('POST', '/api/posts/301/comments', { token: adopter, json: { content: '   ' } })
const cmLong = await call('POST', '/api/posts/301/comments', { token: adopter, json: { content: '评'.repeat(501) } })
const cmNum = await call('POST', '/api/posts/301/comments', { token: adopter, json: { content: 12345 } })
const cmBadParent = await call('POST', '/api/posts/301/comments', { token: adopter, json: { content: 'bad parent', parentId: 'abc' } })
const cmGhostPost = await call('POST', '/api/posts/999999/comments', { token: adopter, json: { content: '不存在动态' } })
check('CM06', '评论参数校验：空白/501 字/非字符串/非法 parentId 返回 HTTP 400；不存在动态 404', cmEmpty.status === 400 && cmLong.status === 400 && cmNum.status === 400 && cmBadParent.status === 400 && cmGhostPost.body?.code === 404, `${cmEmpty.status}/${cmLong.status}/${cmNum.status}/${cmBadParent.status}/${cmGhostPost.body?.code}`)
const cm1 = await call('POST', '/api/posts/301/comments', { token: adopter, json: { content: 'QA 新评论：团子真棒！' } })
const c1 = cm1.body?.data?.id
const p301c1 = await call('GET', '/api/posts/301')
check('CM07', '发表评论成功：评论数 2→3', cm1.body?.code === 200 && c1 > 0 && p301c1.body?.data?.commentCount === 3, `id=${c1} count=${p301c1.body?.data?.commentCount}`)
const rp1 = await call('POST', '/api/posts/301/comments', { token: poster, json: { content: '回复 QA 评论', parentId: c1 } })
const r1 = rp1.body?.data?.id
const p301c2 = await call('GET', '/api/posts/301')
const cm301After = await call('GET', '/api/posts/301/comments?size=20')
const newComments = (cm301After.body?.data?.list || []).filter((c) => [c1, r1].includes(c.id))
check('CM08', '回复评论成功：评论数 3→4，列表含新评论与回复（parentId 正确、昵称正确）', rp1.body?.code === 200 && p301c2.body?.data?.commentCount === 4 && cm301After.body?.data?.total === 4 && newComments.length === 2 && newComments.find((c) => c.id === r1)?.parentId === c1 && newComments.find((c) => c.id === c1)?.nickname === '领养测试员' && newComments.find((c) => c.id === r1)?.nickname === '社区发帖员', `count=${p301c2.body?.data?.commentCount} listNew=${j(newComments.map((c) => `${c.id}:${c.parentId}:${c.nickname}`))}`)
const cm500 = await call('POST', `/api/posts/${postA}/comments`, { token: poster, json: { content: '评'.repeat(500) } })
const c500 = cm500.body?.data?.id
const pAc1 = await call('GET', `/api/posts/${postA}`)
const postACount = pAc1.body?.data?.commentCount ?? 0
check('CM09', '边界：恰好 500 字评论（评论他人动态）应允许发布，评论数 0→1', cm500.body?.code === 200 && c500 > 0 && postACount === 1, `http=${cm500.status} body=${cm500.text.slice(0, 140)} count=${postACount}`)
// 根因佐证：同一 500 字评论发到自己的动态（不触发跨用户通知拼接）应成功
const self500 = await call('POST', `/api/posts/${postB}/comments`, { token: poster, json: { content: '评'.repeat(500) } })
const self500Id = self500.body?.data?.id
const self500Del = self500Id ? await call('DELETE', `/api/posts/${postB}/comments/${self500Id}`, { token: poster }) : null
check('CM09B', '对照：500 字评论发给自己的动态（不生成跨用户通知）返回 200 且可删除', self500.body?.code === 200 && self500Id > 0 && self500Del?.body?.code === 200, `code=${self500.body?.code} body=${self500.text.slice(0, 100)}`)
const cmShort = await call('POST', `/api/posts/${postA}/comments`, { token: poster, json: { content: '短评论删除测试' } })
const cShort = cmShort.body?.data?.id
const pAcMid = await call('GET', `/api/posts/${postA}`)
const delC500 = await call('DELETE', `/api/posts/${postA}/comments/${cShort}`, { token: poster })
const pAc2 = await call('GET', `/api/posts/${postA}`)
check('CM10', '删除自己的评论成功：评论数 +1 后回落，恢复到删除前', cmShort.body?.code === 200 && cShort > 0 && pAcMid.body?.data?.commentCount === postACount + 1 && delC500.body?.code === 200 && pAc2.body?.data?.commentCount === postACount, `mid=${pAcMid.body?.data?.commentCount} after=${pAc2.body?.data?.commentCount}`)
const delOtherCm = await call('DELETE', '/api/posts/301/comments/401', { token: adopter })
check('CM11', '删除他人评论返回业务码 404（401 属于 204）', delOtherCm.body?.code === 404, `code=${delOtherCm.body?.code}`)
const delReply = await call('DELETE', `/api/posts/301/comments/${r1}`, { token: poster })
const p301c3 = await call('GET', '/api/posts/301')
const delCm1 = await call('DELETE', `/api/posts/301/comments/${c1}`, { token: adopter })
const delCm1Again = await call('DELETE', `/api/posts/301/comments/${c1}`, { token: adopter })
const p301c4 = await call('GET', '/api/posts/301')
const cm301Back = await call('GET', '/api/posts/301/comments?size=20')
check('CM12', '删除评论全流程：删回复(4→3)、删自己的评论(3→2)、重复删除 404，列表恢复为 2 条', delReply.body?.code === 200 && p301c3.body?.data?.commentCount === 3 && delCm1.body?.code === 200 && delCm1Again.body?.code === 404 && p301c4.body?.data?.commentCount === 2 && cm301Back.body?.data?.total === 2, `count=${p301c4.body?.data?.commentCount} list=${cm301Back.body?.data?.total}`)

// 点赞
const like1 = await call('POST', '/api/posts/303/like', { token: adopter })
const det303a = await call('GET', '/api/posts/303', { token: adopter })
const like2 = await call('POST', '/api/posts/303/like', { token: adopter })
const det303b = await call('GET', '/api/posts/303')
check('CM13', '点赞/取消点赞切换：liked true→false、计数 2→3→2 持久化一致', like1.body?.data?.liked === true && like1.body?.data?.likeCount === 3 && det303a.body?.data?.liked === true && det303a.body?.data?.likeCount === 3 && like2.body?.data?.liked === false && like2.body?.data?.likeCount === 2 && det303b.body?.data?.likeCount === 2 && det303b.body?.data?.liked === false, `${j(like1.body?.data)} / ${j(like2.body?.data)}`)
const likeGhost = await call('POST', '/api/posts/999999/like', { token: adopter })
check('CM14', '点赞不存在动态返回业务码 404', likeGhost.body?.code === 404, `code=${likeGhost.body?.code}`)
const likeUsers = [[adopter, 202], [poster, 203], [donor, 204], [vol, 205]]
const likeParallel = await Promise.all(likeUsers.map(([tk]) => call('POST', `/api/posts/${postA}/like`, { token: tk })))
const detAPar = await call('GET', `/api/posts/${postA}`, { token: adopter })
check('CM15', '4 个不同用户并发点赞同一条动态：全部成功、点赞数 0→4、无 500', likeParallel.every((r) => r.status === 200 && r.body?.code === 200 && r.body?.data?.liked === true) && detAPar.body?.data?.likeCount === 4 && detAPar.body?.data?.liked === true, `statuses=${likeParallel.map((r) => `${r.status}/${r.body?.code}`).join(',')} count=${detAPar.body?.data?.likeCount}`)

// 举报
const repOk = await call('POST', '/api/posts/303/report', { token: adopter, json: { reason: 'QA 举报内容测试' } })
const repDup = await call('POST', '/api/posts/303/report', { token: adopter, json: { reason: 'QA 重复举报' } })
const repBlank = await call('POST', '/api/posts/303/report', { token: adopter, json: { reason: '   ' } })
const repNoReason = await call('POST', '/api/posts/303/report', { token: adopter, json: {} })
const repGhost = await call('POST', '/api/posts/999999/report', { token: adopter, json: { reason: 'x' } })
check('CM16', '举报动态：首次成功、重复待处理 409、空原因/缺原因 400、不存在动态 404', repOk.body?.code === 200 && repDup.body?.code === 409 && repBlank.body?.code === 400 && repNoReason.body?.code === 400 && repGhost.body?.code === 404, `${repOk.body?.code}/${repDup.body?.code}/${repBlank.body?.code}/${repNoReason.body?.code}/${repGhost.body?.code}`)

// 关注
const f206 = await call('POST', '/api/follow/206', { token: adopter })
const f206again = await call('POST', '/api/follow/206', { token: adopter })
const followingAfter = await call('GET', '/api/users/202/following?size=20', { token: adopter })
const followers206 = await call('GET', '/api/users/206/followers?size=20', { token: adopter })
check('CM17', '关注用户 206 成功且重复关注幂等：202 关注列表 2→3、206 粉丝 0→1', f206.body?.code === 200 && f206again.body?.code === 200 && followingAfter.body?.data?.total === 3 && followingAfter.body.data.list.filter((u) => u.id === 206).length === 1 && followers206.body?.data?.total === 1 && followers206.body?.data?.list?.[0]?.id === 202, `following=${followingAfter.body?.data?.total} followers=${followers206.body?.data?.total}`)
const home206 = await call('GET', '/api/users/206/home', { token: adopter })
const home202After = await call('GET', '/api/users/202/home', { token: adopter })
check('CM18', '关注关系反映到主页统计：206 粉丝=1 且 followed=true；202 关注=3、粉丝=2、动态=3', home206.body?.data?.followerCount === 1 && home206.body?.data?.followed === true && home202After.body?.data?.followingCount === 3 && home202After.body?.data?.followerCount === 2 && home202After.body?.data?.postCount === 3, `${j({ h206: home206.body?.data?.followerCount, h206f: home206.body?.data?.followed, h202: home202After.body?.data })}`.slice(0, 220))
const followFeed2 = await call('GET', '/api/posts?tab=follow&size=20', { token: adopter })
check('CM19', '关注流（203/205/206）共 8 条（203×3 + 205×3 + 206×2），作者仅含 203/205/206且不含本人 202', followFeed2.body?.data?.total === 8 && followFeed2.body?.data?.list?.length === 8 && followFeed2.body.data.list.every((p) => [203, 205, 206].includes(p.userId)), `total=${followFeed2.body?.data?.total}, authors=${[...new Set((followFeed2.body?.data?.list || []).map((p) => p.userId))].join(',')}`)
const common204b = await call('GET', '/api/follow/common/204', { token: adopter })
check('CM20', '共同关注（202 与 204）保持 [205]', common204b.body?.data?.length === 1 && common204b.body?.data?.[0]?.id === 205, brief(common204b.body?.data))
const uposts202b = await call('GET', '/api/users/202/posts?size=10')
const upd202b = uposts202b.body?.data?.list || []
check('CM21', '用户动态列表（202）随发帖更新：共 3 条，最新为 postA', uposts202b.body?.data?.total === 3 && upd202b[0]?.id === postA && upd202b.some((p) => p.id === 302) && upd202b.some((p) => p.id === 310), `total=${uposts202b.body?.data?.total}, ids=${upd202b.map((p) => p.id).join(',')}`)
const unread206a = await call('GET', '/api/messages/unread-count', { token: bound })
const msg206 = await call('GET', '/api/messages?size=20', { token: bound })
const followMsg = (msg206.body?.data?.list || []).find((m) => m.type === 'INTERACT' && String(m.title).includes('新的粉丝'))
check('CM22', '被关注通知：206 收到 INTERACT「你有新的粉丝」，未读数 0→1，内容含关注人昵称', unread206a.body?.data?.count === 1 && !!followMsg && String(followMsg.content).includes('领养测试员') && followMsg.isRead === 0 && followMsg.refId === 202, brief(followMsg))
const readFollowMsg = await call('POST', `/api/messages/${followMsg?.id}/read`, { token: bound })
const unread206b = await call('GET', '/api/messages/unread-count', { token: bound })
check('CM23', '206 点击单条消息已读后未读数 1→0', readFollowMsg.body?.code === 200 && unread206b.body?.data?.count === 0, `unread=${unread206b.body?.data?.count}`)
const followSelf = await call('POST', '/api/follow/202', { token: adopter })
const followGhost = await call('POST', '/api/follow/999999', { token: adopter })
check('CM24', '关注自己返回业务码 400；关注不存在用户返回 404', followSelf.body?.code === 400 && followGhost.body?.code === 404, `${followSelf.body?.code}/${followGhost.body?.code}`)
const unf206 = await call('DELETE', '/api/follow/206', { token: adopter })
const unf206again = await call('DELETE', '/api/follow/206', { token: adopter })
const followingFinal = await call('GET', '/api/users/202/following?size=20', { token: adopter })
const home206Final = await call('GET', '/api/users/206/home', { token: adopter })
check('CM25', '取消关注成功且幂等：202 关注回到 2、206 粉丝回到 0', unf206.body?.code === 200 && unf206again.body?.code === 200 && followingFinal.body?.data?.total === 2 && home206Final.body?.data?.followerCount === 0, `following=${followingFinal.body?.data?.total} followers206=${home206Final.body?.data?.followerCount}`)

// 删除动态
const delOtherPost = await call('DELETE', '/api/posts/301', { token: adopter })
const delPostOtherAuthor = await call('DELETE', `/api/posts/${postA}`, { token: poster })
check('CM26', '删除他人动态均返回业务码 404（301 属于 203，postA 属于 202）', delOtherPost.body?.code === 404 && delPostOtherAuthor.body?.code === 404, `${delOtherPost.body?.code}/${delPostOtherAuthor.body?.code}`)
const delPostA = await call('DELETE', `/api/posts/${postA}`, { token: adopter })
const detADel = await call('GET', `/api/posts/${postA}`)
const cmADel = await call('GET', `/api/posts/${postA}/comments`)
const likeADel = await call('POST', `/api/posts/${postA}/like`, { token: adopter })
const delPostAgain = await call('DELETE', `/api/posts/${postA}`, { token: adopter })
check('CM27', '作者删除动态成功（软删除）：详情 404、评论列表 404、点赞 404、重复删除 404', delPostA.body?.code === 200 && detADel.body?.code === 404 && cmADel.body?.code === 404 && likeADel.body?.code === 404 && delPostAgain.body?.code === 404, `${delPostA.body?.code}/${detADel.body?.code}/${cmADel.body?.code}/${likeADel.body?.code}/${delPostAgain.body?.code}`)

// 后台举报处理
const handleBad = await call('POST', '/admin/reports/701/handle', { token: admin3, json: { action: 'unknown' } })
const handleNoAction = await call('POST', '/admin/reports/701/handle', { token: admin3, json: {} })
const handleCross = await call('POST', '/admin/reports/701/handle', { token: admin1, json: { action: 'dismiss' } })
const handleGhost = await call('POST', '/admin/reports/999999/handle', { token: admin3, json: { action: 'dismiss' } })
check('R01', '举报处理校验：非法 action/缺少 action 400、跨站 404、不存在举报 404', handleBad.body?.code === 400 && handleNoAction.body?.code === 400 && handleCross.body?.code === 404 && handleGhost.body?.code === 404, `${handleBad.body?.code}/${handleNoAction.body?.code}/${handleCross.body?.code}/${handleGhost.body?.code}`)
const handleOk = await call('POST', '/admin/reports/701/handle', { token: admin3, json: { action: 'takedown', remark: 'QA 下架测试' } })
const post306 = await call('GET', '/api/posts/306')
const arAfterTake = await call('GET', '/admin/reports?status=1&size=10', { token: admin3 })
const rep701 = arAfterTake.body?.data?.list?.find((x) => x.report?.id === 701)
const msgTakedown = await call('GET', '/api/messages?size=20', { token: bound })
check('R02', '举报下架：701 状态→1 记录处理人/备注、动态 306 下架（C 端 404）、作者 206 收到下架通知', handleOk.body?.code === 200 && post306.body?.code === 404 && arAfterTake.body?.data?.total === 1 && rep701?.report?.status === 1 && rep701?.report?.handleRemark === 'QA 下架测试' && rep701?.report?.handlerId === 201 && rep701?.postStatus === 0 && msgTakedown.body?.data?.list?.some((m) => m.type === 'SYSTEM' && String(m.title).includes('下架')), `601=${post306.body?.code} r=${brief(rep701?.report)?.slice(0, 140)}`)
const handleAgain = await call('POST', '/admin/reports/701/handle', { token: admin3, json: { action: 'dismiss' } })
check('R03', '重复处理已处理的举报返回业务码 409', handleAgain.body?.code === 409, `code=${handleAgain.body?.code}`)

// 驳回举报（管理员 1 号站视角：C 端举报默认归属 shelter 1）
const repB = await call('POST', `/api/posts/${postB}/report`, { token: adopter, json: { reason: 'QA 举报用于驳回测试' } })
const ar1pending = await call('GET', '/admin/reports?status=0&size=20', { token: admin1 })
const repBItem = (ar1pending.body?.data?.list || []).find((x) => x.report?.postId === postB)
const repBId = repBItem?.report?.id
const repBCross = await call('POST', `/admin/reports/${repBId}/handle`, { token: admin3, json: { action: 'takedown' } })
const repBDismiss = await call('POST', `/admin/reports/${repBId}/handle`, { token: admin1, json: { action: 'dismiss', remark: 'QA 驳回举报' } })
const ar1After = await call('GET', '/admin/reports?size=20', { token: admin1 })
const repBAfter = (ar1After.body?.data?.list || []).find((x) => x.report?.id === repBId)
const detB2 = await call('GET', `/api/posts/${postB}`)
const ar3After = await call('GET', '/admin/reports?size=20', { token: admin3 })
check('R04', '驳回举报：新举报归属 1 号站、admin3 跨站处理 404；admin1 驳回后状态→2 记录备注，动态保持可见；3 号站举报列表不受影响', repB.body?.code === 200 && !!repBId && repBCross.body?.code === 404 && repBDismiss.body?.code === 200 && repBAfter?.report?.status === 2 && repBAfter?.report?.handleRemark === 'QA 驳回举报' && detB2.body?.code === 200 && ar3After.body?.data?.total === 2 && !(ar3After.body?.data?.list || []).some((x) => x.report?.postId === postB), `repId=${repBId} cross=${repBCross.body?.code} after=${brief(repBAfter?.report)?.slice(0, 120)} detB=${detB2.body?.code} admin3Total=${ar3After.body?.data?.total}`)

// 后台动态管理
const apFindB = await call('GET', '/admin/posts?keyword=' + encodeURIComponent('QA 后台下架') + '&status=1&size=10', { token: admin3 })
check('APM04', '后台动态搜索：按关键词+状态=1 找到 postB（作者社区发帖员、图片数组、状态 1）', apFindB.body?.data?.list?.some((p) => p.id === postB && p.nickname === '社区发帖员' && Array.isArray(p.images)) && apFindB.body?.data?.total === 1, `total=${apFindB.body?.data?.total} ids=${(apFindB.body?.data?.list || []).map((p) => p.id).join(',')}`)
const delOtherPostAdmin = await call('DELETE', '/admin/posts/999999', { token: admin3 })
const delBAdmin = await call('DELETE', `/admin/posts/${postB}`, { token: admin3 })
const detB3 = await call('GET', `/api/posts/${postB}`)
const delBAdminAgain = await call('DELETE', `/admin/posts/${postB}`, { token: admin3 })
const msgPoster = await call('GET', '/api/messages?size=20', { token: poster })
const apStatus0 = await call('GET', '/admin/posts?status=0&size=20', { token: admin3 })
check('APM05', '后台下架动态：postB 200、C 端 404、重复下架 404、不存在 404、作者收到 SYSTEM 通知；下架列表包含 306 与 postB', delBAdmin.body?.code === 200 && detB3.body?.code === 404 && delBAdminAgain.body?.code === 404 && delOtherPostAdmin.body?.code === 404 && msgPoster.body?.data?.list?.some((m) => m.type === 'SYSTEM' && String(m.title).includes('下架')) && apStatus0.body?.data?.list?.some((p) => p.id === postB) && apStatus0.body?.data?.list?.some((p) => p.id === 306), `del=${delBAdmin.body?.code} det=${detB3.body?.code} again=${delBAdminAgain.body?.code} ghost=${delOtherPostAdmin.body?.code} status0=${(apStatus0.body?.data?.list || []).map((p) => p.id).join(',')}`)

// =========================================================================
// 9. 后台写操作：商品 / 宠物 / 救助站 / 须知
// =========================================================================
section('9. 后台写操作（商品 / 宠物 / 救助站 / 须知）')
const pBad1 = await call('POST', '/admin/products', { token: admin3, json: { name: '', category: '宠物粮', price: 1 } })
const pBad2 = await call('POST', '/admin/products', { token: admin3, json: { name: '负价商品', category: '宠物粮', price: -1 } })
check('CR01', '新增商品校验：名称为空/负价格返回业务码 400', pBad1.body?.code === 400 && pBad2.body?.code === 400, `${pBad1.body?.code}/${pBad2.body?.code}`)
const pCreate = await call('POST', '/admin/products', { token: admin3, json: { name: 'QA全量新增商品', category: '其他', price: 12.5, cover: '/static/prod/food.jpg', detail: 'QA 全量测试商品' } })
const newProdId = pCreate.body?.data?.id
check('CR02', '新增商品成功：归属当前救助站(3)、默认上架(status=1)', pCreate.body?.code === 200 && newProdId > 0 && pCreate.body?.data?.shelterId === 3 && pCreate.body?.data?.status === 1 && Number(pCreate.body?.data?.price) === 12.5, brief(pCreate.body?.data))
const pUpd = await call('PUT', `/admin/products/${newProdId}`, { token: admin3, json: { name: 'QA全量新增商品(改)', price: 15.5, status: 0 } })
const pListNew = await call('GET', '/admin/products?keyword=' + encodeURIComponent('QA全量新增商品') + '&size=10', { token: admin3 })
const pCNew = await call('GET', `/api/mall/products/${newProdId}`)
const pCSearch = await call('GET', '/api/mall/products?keyword=' + encodeURIComponent('QA全量新增商品') + '&size=10')
check('CR03', '编辑商品(名称/价格/下架 0)生效：后台列表可见(15.5/status0)，C 端详情与列表均不可见', pUpd.body?.code === 200 && pListNew.body?.data?.list?.length === 1 && pListNew.body.data.list[0].name === 'QA全量新增商品(改)' && Number(pListNew.body.data.list[0].price) === 15.5 && pListNew.body.data.list[0].status === 0 && pCNew.body?.code === 404 && pCSearch.body?.data?.total === 0, `admin=${brief(pListNew.body?.data?.list?.[0])?.slice(0, 120)} cDetail=${pCNew.body?.code} cTotal=${pCSearch.body?.data?.total}`)
const pUpdNeg = await call('PUT', `/admin/products/${newProdId}`, { token: admin3, json: { price: -0.01 } })
const pUpdCross = await call('PUT', '/admin/products/1', { token: admin3, json: { price: 1 } })
const pUpdGhost = await call('PUT', '/admin/products/999999', { token: admin3, json: { price: 1 } })
check('CR04', '编辑商品异常：负价格 400、跨站商品 404、不存在商品 404', pUpdNeg.body?.code === 400 && pUpdCross.body?.code === 404 && pUpdGhost.body?.code === 404, `${pUpdNeg.body?.code}/${pUpdCross.body?.code}/${pUpdGhost.body?.code}`)
const pAdmin1 = await call('GET', '/admin/products?keyword=' + encodeURIComponent('QA全量新增商品'), { token: admin1 })
const pAdminList = await call('GET', '/admin/products?size=20', { token: admin3 })
check('CR05', '商品隔离与计数：admin1 搜不到 3 号站商品；admin3 商品总数 8→9', pAdmin1.body?.data?.total === 0 && pAdminList.body?.data?.total === 9, `admin1=${pAdmin1.body?.data?.total} admin3=${pAdminList.body?.data?.total}`)

// 后台宠物写操作
const petCreateBad1 = await call('POST', '/admin/pets', { token: admin3, json: {} })
const petCreateBad2 = await call('POST', '/admin/pets', { token: admin3, json: { name: '负年龄', species: '猫', ageMonth: -1 } })
check('CR06', '新增宠物校验：名称为空/月龄为负返回业务码 400', petCreateBad1.body?.code === 400 && petCreateBad2.body?.code === 400, `${petCreateBad1.body?.code}/${petCreateBad2.body?.code}`)
const petCreate = await call('POST', '/admin/pets', { token: admin3, json: { name: 'QA全量临时宠物', species: '猫', breed: '测试猫', gender: 1, ageMonth: 6, size: '小', vaccinated: 1, neutered: 0, dewormed: 1, health: '健康', personality: '活泼', story: 'QA 全量测试临时档案', cover: '/static/pet/orange.jpg', imagesJson: '["/static/pet/orange.jpg"]' } })
const newPetId = petCreate.body?.data?.id
check('CR07', '新增宠物成功：归属当前救助站(3)、默认待领养(status=0)', petCreate.body?.code === 200 && newPetId > 0 && petCreate.body?.data?.shelterId === 3 && petCreate.body?.data?.status === 0, brief(petCreate.body?.data)?.slice(0, 160))
const newPetDetail1 = await call('GET', `/api/pets/${newPetId}`)
const petUpd = await call('PUT', `/admin/pets/${newPetId}`, { token: admin3, json: { name: 'QA全量临时宠物(改)', ageMonth: 7, health: 'QA 更新健康说明' } })
const newPetDetail2 = await call('GET', `/api/pets/${newPetId}`)
check('CR08', '编辑宠物成功且 C 端详情缓存同步失效：名称/月龄/健康说明立即更新', newPetDetail1.body?.code === 200 && petUpd.body?.code === 200 && newPetDetail2.body?.data?.name === 'QA全量临时宠物(改)' && newPetDetail2.body?.data?.ageMonth === 7 && newPetDetail2.body?.data?.health === 'QA 更新健康说明', brief(newPetDetail2.body?.data)?.slice(0, 140))
const petUpdNeg = await call('PUT', `/admin/pets/${newPetId}`, { token: admin3, json: { ageMonth: -2 } })
const petUpdCross = await call('PUT', `/admin/pets/${newPetId}`, { token: admin1, json: { name: '越权修改' } })
const petUpdGhost = await call('PUT', '/admin/pets/999999', { token: admin3, json: { name: 'x' } })
check('CR09', '编辑宠物异常：负月龄 400、跨站修改 404、不存在宠物 404', petUpdNeg.body?.code === 400 && petUpdCross.body?.code === 404 && petUpdGhost.body?.code === 404, `${petUpdNeg.body?.code}/${petUpdCross.body?.code}/${petUpdGhost.body?.code}`)
const petOff = await call('POST', `/admin/pets/${newPetId}/status?status=3`, { token: admin3 })
const petOffC = await call('GET', `/api/pets/${newPetId}`)
const petOffAdmin = await call('GET', `/admin/pets/${newPetId}`, { token: admin3 })
const petOn = await call('POST', `/admin/pets/${newPetId}/status?status=0`, { token: admin3 })
const petOnC = await call('GET', `/api/pets/${newPetId}`)
const petStatusBad = await call('POST', `/admin/pets/${newPetId}/status?status=abc`, { token: admin3 })
const petStatusGhost = await call('POST', '/admin/pets/999999/status?status=0', { token: admin3 })
check('CR10', '宠物上下架：下架(status=3)后 C 端详情 404、后台仍可见；重新上架(status=0)后 C 端恢复 200', petOff.body?.code === 200 && petOffC.body?.code === 404 && petOffAdmin.body?.data?.status === 3 && petOn.body?.code === 200 && petOnC.body?.code === 200 && petOnC.body?.data?.status === 0, `off=${petOffC.body?.code}/${petOffAdmin.body?.data?.status} on=${petOnC.body?.code}/${petOnC.body?.data?.status}`)
check('CR11', '宠物状态变更参数异常：status=abc 返回 HTTP 400；不存在宠物返回业务码 404', petStatusBad.status === 400 && petStatusGhost.body?.code === 404, `${petStatusBad.status}/${petStatusGhost.body?.code}`)

// 救助站资料 / 认证
const shUpdate = await call('PUT', '/admin/shelter', { token: admin3, json: { name: '爪爪星球测试救助站', intro: 'QA 全量测试更新后的简介', address: '上海市静安区测试路 3 号', phone: '02160000003', businessHours: '08:30-18:30', logo: '/static/logo/logo-admin.png', certStatus: 0 } })
const shAfterUpdate = await call('GET', '/api/shelters/3')
check('CR12', '编辑救助站资料成功并对外生效；请求体中的 certStatus 被忽略（仍为 2）', shUpdate.body?.code === 200 && shUpdate.body?.data?.intro === 'QA 全量测试更新后的简介' && shUpdate.body?.data?.businessHours === '08:30-18:30' && shUpdate.body?.data?.certStatus === 2 && shAfterUpdate.body?.data?.intro === 'QA 全量测试更新后的简介', brief(shUpdate.body?.data)?.slice(0, 180))
const certBad = await call('POST', '/admin/shelter/cert', { token: admin3, json: { certImage: '' } })
const certEmpty = await call('POST', '/admin/shelter/cert', { token: admin3, json: {} })
check('CR13', '提交认证材料校验：空字符串/缺失字段返回业务码 400', certBad.body?.code === 400 && certEmpty.body?.code === 400, `${certBad.body?.code}/${certEmpty.body?.code}`)
const certOk = await call('POST', '/admin/shelter/cert', { token: admin3, json: { certImage: '/static/pet/orange.jpg' } })
const shAfterCert = await call('GET', '/admin/shelter', { token: admin3 })
check('CR14', '提交认证材料成功：certStatus 0/2→1（审核中）、certImage 更新', certOk.body?.code === 200 && shAfterCert.body?.data?.certStatus === 1 && shAfterCert.body?.data?.certImage === '/static/pet/orange.jpg', brief({ certStatus: shAfterCert.body?.data?.certStatus, certImage: shAfterCert.body?.data?.certImage }))

// 领养须知发布
const noticeEmpty = await call('POST', '/admin/notice/publish', { token: admin3, json: { content: '   ' } })
const noticeNoField = await call('POST', '/admin/notice/publish', { token: admin3, json: {} })
check('TN01', '发布领养须知校验：空白内容/缺少内容返回业务码 400', noticeEmpty.body?.code === 400 && noticeNoField.body?.code === 400, `${noticeEmpty.body?.code}/${noticeNoField.body?.code}`)
const noticePub = await call('POST', '/admin/notice/publish', { token: admin3, json: { content: 'QA 全量测试新版领养须知 v3：请文明领养、不离不弃。' } })
const noticeCAfter = await call('GET', '/api/shelters/3/notice')
const noticeHistAfter = await call('GET', '/admin/notice', { token: admin3 })
check('TN02', '发布新版须知成功：versionNo 2→3、status=1；C 端立即返回 v3（缓存已失效）；旧版转为历史(status=2)', noticePub.body?.code === 200 && noticePub.body?.data?.versionNo === 3 && noticePub.body?.data?.status === 1 && noticeCAfter.body?.data?.versionNo === 3 && String(noticeCAfter.body?.data?.content).includes('v3') && noticeHistAfter.body?.data?.length === 3 && noticeHistAfter.body.data[0].versionNo === 3 && noticeHistAfter.body.data.filter((n) => n.status === 1).length === 1 && noticeHistAfter.body.data.filter((n) => n.status === 2).length === 2, `pubV=${noticePub.body?.data?.versionNo} cV=${noticeCAfter.body?.data?.versionNo} hist=${j((noticeHistAfter.body?.data || []).map((n) => `${n.versionNo}:${n.status}`))}`)

// =========================================================================
// 10. 认证写操作：验证码 / 注册 / 登出 / 历史账号
// =========================================================================
section('10. 认证注册与登出流程')
const cap0 = await getCaptcha()
check('AU01', '获取图形验证码：返回 captchaId 与 Base64 图片，Redis 中保存 4 位答案', cap0.res.body?.code === 200 && !!cap0.id && String(cap0.res.body?.data?.imageBase64 || '').startsWith('data:image') && /^[a-z0-9]{4}$/i.test(cap0.code || ''), `id=${cap0.id?.slice(0, 8)} answer=${cap0.code}`)
const codeBad1 = await call('POST', '/api/auth/code?phone=12345')
const codeBad2 = await call('POST', '/api/auth/code?phone=12800000000')
const codeOk = await call('POST', '/api/auth/code?phone=13900000088')
const codeDup = await call('POST', '/api/auth/code?phone=13900000088')
check('AU02', '发送短信验证码：非法手机号(12345/128...) 返回 HTTP 400；合法手机号首次 200、60 秒内重复发送被拒(400)', codeBad1.status === 400 && codeBad2.status === 400 && codeOk.body?.code === 200 && codeDup.body?.code === 400, `${codeBad1.status}/${codeBad2.status}/${codeOk.body?.code}/${codeDup.body?.code}`)
const smsWrong = await call('POST', '/api/auth/login', { json: { phone: '13900000088', code: '111111' } })
const smsNew = await call('POST', '/api/auth/login', { json: { phone: '13900000088', code: '123456' } })
const smsNewData = smsNew.body?.data || {}
const smsReuse = await call('POST', '/api/auth/login', { json: { phone: '13900000088', code: '123456' } })
check('AU03', '验证码登录：错误验证码 400；正确验证码自动注册并登录（role=USER、昵称爪友0088、userId>206）；验证码一次性使用', smsWrong.body?.code === 400 && smsNew.body?.code === 200 && smsNewData.role === 'USER' && smsNewData.nickname === '爪友0088' && smsNewData.userId > 206 && smsReuse.body?.code === 400, `new=${brief(smsNewData)?.slice(0, 120)} reuse=${smsReuse.body?.code}`)
const smsMe = await call('GET', '/api/user/me', { token: smsNewData.token })
check('AU04', '验证码自动注册用户可访问 /api/user/me，手机号脱敏为 139****0088', smsMe.body?.code === 200 && smsMe.body?.data?.phone === '139****0088' && smsMe.body?.data?.id === smsNewData.userId, brief(smsMe.body?.data))

// 注册流程
const regPwd = 'QaPass123'
const regUser = 'qa_full_' + String(Date.now()).slice(-6)
const capA = await getCaptcha()
const regBadCap = await call('POST', '/api/auth/register', { json: { username: regUser, password: regPwd, confirmPassword: regPwd, nickname: '全量测试用户', captchaId: capA.id, captchaCode: '!!!!' } })
const regCapReuse = await call('POST', '/api/auth/register', { json: { username: regUser, password: regPwd, confirmPassword: regPwd, nickname: '全量测试用户', captchaId: capA.id, captchaCode: capA.code } })
check('AU05', '注册-错误图片验证码被拒(400)，且同一验证码提交失败后立即作废（不可复用，400）', regBadCap.body?.code === 400 && regCapReuse.body?.code === 400, `${regBadCap.body?.code}/${regCapReuse.body?.code}`)
const capB = await getCaptcha()
const regMismatch = await call('POST', '/api/auth/register', { json: { username: regUser, password: regPwd, confirmPassword: 'QaPass124', nickname: '全量测试用户', captchaId: capB.id, captchaCode: capB.code } })
check('AU06', '注册-两次密码不一致被拒绝（业务码 400）', regMismatch.body?.code === 400 && String(regMismatch.body?.message).includes('密码'), brief(regMismatch.body))
const capC = await getCaptcha()
const regBadUser = await call('POST', '/api/auth/register', { json: { username: 'ab', password: regPwd, confirmPassword: regPwd, captchaId: capC.id, captchaCode: capC.code } })
const capD = await getCaptcha()
const regShortPwd = await call('POST', '/api/auth/register', { json: { username: regUser, password: '123', confirmPassword: '123', captchaId: capD.id, captchaCode: capD.code } })
check('AU07', '注册-用户名格式非法(ab) / 密码少于 6 位 返回 HTTP 400', regBadUser.status === 400 && regBadUser.body?.code === 400 && regShortPwd.status === 400 && regShortPwd.body?.code === 400, `${regBadUser.status}/${regShortPwd.status}`)
const capE = await getCaptcha()
const regOk = await call('POST', '/api/auth/register', { json: { username: regUser, password: regPwd, confirmPassword: regPwd, nickname: '全量测试用户', captchaId: capE.id, captchaCode: capE.code } })
const regToken = regOk.body?.data?.token
check('AU08', '注册成功：返回 Token、role=USER、昵称正确、userId>206', regOk.body?.code === 200 && !!regToken && regOk.body?.data?.role === 'USER' && regOk.body?.data?.nickname === '全量测试用户' && regOk.body?.data?.userId > 206, brief(regOk.body?.data))
const capF = await getCaptcha()
const regDup = await call('POST', '/api/auth/register', { json: { username: regUser, password: regPwd, confirmPassword: regPwd, nickname: '重复用户', captchaId: capF.id, captchaCode: capF.code } })
check('AU09', '注册-重复用户名被拒绝（业务码 400）', regDup.body?.code === 400 && String(regDup.body?.message).includes('已被注册'), brief(regDup.body))
const regLogin = await call('POST', '/api/auth/login-password', { json: { username: regUser, password: regPwd } })
const regLoginBad = await call('POST', '/api/auth/login-password', { json: { username: regUser, password: 'WrongPass1' } })
check('AU10', '注册用户可用用户名+密码登录；错误密码 400', regLogin.body?.code === 200 && regLogin.body?.data?.userId === regOk.body?.data?.userId && regLoginBad.body?.code === 400, `${regLogin.body?.code}/${regLoginBad.body?.code}`)

// 登出
const logoutRes = await call('POST', '/api/auth/logout', { token: regToken })
const afterLogout = await call('GET', '/api/user/me', { token: regToken })
const logoutAgain = await call('POST', '/api/auth/logout', { token: regToken })
check('AU11', '登出后 Token 立即失效（业务 200 → me 返回 HTTP 401；再次登出 401）', logoutRes.body?.code === 200 && afterLogout.status === 401 && logoutAgain.status === 401, `${logoutRes.body?.code}/${afterLogout.status}/${logoutAgain.status}`)

// 历史演示账号默认密码首次登录自动补写哈希
const legacy1 = await call('POST', '/api/auth/login-password', { json: { username: 'ajie', password: '123456' } })
const legacy2 = await call('POST', '/api/auth/login-password', { json: { username: 'ajie', password: '123456' } })
const legacyBad = await call('POST', '/api/auth/login-password', { json: { username: 'ajie', password: '654321' } })
check('AU12', '演示历史账号(ajie)无密码哈希：默认密码 123456 可登录并自动补写哈希，之后错误密码被拒', legacy1.body?.code === 200 && legacy1.body?.data?.userId === 4 && legacy2.body?.code === 200 && legacyBad.body?.code === 400, `${legacy1.body?.code}/${legacy2.body?.code}/${legacyBad.body?.code}`)

// =========================================================================
// 11. 全局异常 / 边界 / 注入
// =========================================================================
section('11. 全局异常与边界')
const badJson = await call('POST', '/api/posts', { token: adopter, json: '{bad json', headers: { 'Content-Type': 'application/json' } })
check('ER01', '非法 JSON 请求体返回 HTTP 400 与规范错误体', badJson.status === 400 && badJson.body?.code === 400 && !!badJson.body?.message, `${badJson.status} ${badJson.text.slice(0, 100)}`)
const missingKw = await call('GET', '/api/search')
check('ER02', '缺少必填查询参数 /api/search 返回 HTTP 400（非 500）', missingKw.status === 400 && missingKw.body?.code === 400, `${missingKw.status} ${missingKw.text.slice(0, 100)}`)
const emptyKw = await call('GET', '/api/search?keyword=')
check('ER03', '空关键词 /api/search?keyword= 可正常返回（HTTP 200、结构完整）', emptyKw.status === 200 && emptyKw.body?.code === 200 && Array.isArray(emptyKw.body?.data?.pets) && Array.isArray(emptyKw.body?.data?.products), `http=${emptyKw.status}`)
const typeBad = [
  ['GET', '/api/pets/abc'], ['GET', '/api/posts/abc'], ['GET', '/api/shelters/abc'], ['GET', '/api/mall/products/abc'],
  ['GET', '/api/mall/activities/abc'], ['GET', '/api/adoptions/abc', adopter], ['GET', '/api/orders/abc', adopter],
  ['GET', '/api/orders/abc/status', adopter], ['GET', '/admin/pets/abc', admin3], ['GET', '/admin/adoptions/abc', admin3],
  ['GET', '/admin/orders/abc', admin3],
]
const typeBadRes = []
for (const [m, p, tk] of typeBad) { const r = await call(m, p, { token: tk }); if (r.status !== 400) typeBadRes.push(`${p}->${r.status}`) }
const trendBad = await call('GET', '/admin/stats/trend?days=abc', { token: admin3 })
check('ER04', '路径/查询参数类型错误统一返回 HTTP 400（11 个接口抽样，非 500）', typeBadRes.length === 0 && trendBad.status === 400, `bad=${typeBadRes.join(',')} trend=${trendBad.status}`)
const methodBad = await call('GET', '/api/auth/login')
const methodBad2 = await call('POST', '/api/auth/captcha')
check('ER05', '不支持的 HTTP 方法返回 HTTP 405（GET /api/auth/login、POST /api/auth/captcha）', methodBad.status === 405 && methodBad2.status === 405, `${methodBad.status}/${methodBad2.status}`)
const mediaBad = await call('POST', '/api/posts', { token: adopter, raw: 'hello', headers: { 'Content-Type': 'text/plain' } })
check('ER06', '不支持的 Content-Type 返回 HTTP 415 与规范错误体', mediaBad.status === 415 && mediaBad.body?.code === 400 && String(mediaBad.body?.message).includes('Content-Type'), `${mediaBad.status} ${mediaBad.text.slice(0, 100)}`)
const route404 = await call('GET', '/api/not-exist-route-qa')
check('ER07', '未知路由返回 HTTP 404，且响应体为统一 Result 结构（code=404/message，无 timestamp/status/error/path 字段）', route404.status === 404 && route404.body?.code === 404 && typeof route404.body?.message === 'string' && route404.body.message.length > 0 && route404.body.timestamp === undefined && route404.body.status === undefined && route404.body.error === undefined && route404.body.path === undefined, `http=${route404.status} ${route404.text.slice(0, 120)}`)
const injPets = await call('GET', '/api/pets?keyword=' + encodeURIComponent("' OR 1=1 --"))
const injCity = await call('GET', '/api/posts?tab=city&city=' + encodeURIComponent("' OR 1=1 --"))
const injSearch = await call('GET', '/api/search?keyword=' + encodeURIComponent("' OR 1=1 --"))
const injLogin = await loginPassword("' OR 1=1 --", 'Zz123456')
check('ER08', 'SQL 注入探测（宠物关键词/同城/搜索/登录）：参数化查询未生效，全部 0 结果或登录失败', injPets.body?.code === 200 && injPets.body?.data?.total === 0 && injCity.body?.data?.total === 0 && injSearch.body?.data?.pets?.length === 0 && injSearch.body?.data?.products?.length === 0 && injLogin.body?.code === 400, `pets=${injPets.body?.data?.total} city=${injCity.body?.data?.total} login=${injLogin.body?.code}`)
const postsHuge = await call('GET', '/api/posts?page=99999&size=1000')
check('ER09', '超大分页 /api/posts?page=99999&size=1000：HTTP 200、空列表、无 500（正常状态动态 14 条：15 条减 R02 下架 306）', postsHuge.status === 200 && postsHuge.body?.code === 200 && postsHuge.body?.data?.list?.length === 0 && postsHuge.body?.data?.total === 14, `http=${postsHuge.status} total=${postsHuge.body?.data?.total}`)
const petsNeg = await call('GET', '/api/pets?page=-1&pageSize=5')
check('ER10', '负数页码 /api/pets?page=-1&pageSize=5 不报 500', petsNeg.status === 200 && petsNeg.body?.code === 200, `http=${petsNeg.status} code=${petsNeg.body?.code}`)
const longTopic = await call('POST', '/api/posts', { token: adopter, json: { content: ' topic 超长测试', topic: '话'.repeat(40) } })
check('ER11', '发帖超长话题(40 字，超出 VARCHAR(32)) 应返回 4xx 校验错误而非 500', longTopic.status >= 400 && longTopic.status < 500, `http=${longTopic.status} body=${longTopic.text.slice(0, 120)}`)
const meNoBody = await call('PUT', '/api/user/me', { token: adopter, json: '{bad', headers: { 'Content-Type': 'application/json' } })
check('ER12', '编辑资料传非法 JSON 返回 HTTP 400', meNoBody.status === 400 && meNoBody.body?.code === 400, `http=${meNoBody.status}`)
const file404 = await fetch(BASE + '/files/not-exist-qa.png')
check('ER13', '不存在的静态上传文件 /files/not-exist-qa.png 返回 HTTP 404', file404.status === 404, `http=${file404.status}`)
const pendingReports = await call('GET', '/admin/reports?status=0&size=10', { token: admin3 })
check('ER14', '测试收尾状态：3 号站待处理举报已清零（701 已下架、702 已驳回）', pendingReports.body?.data?.total === 0, `pending=${pendingReports.body?.data?.total}`)

section('12. 宠物用品售卖（独立库存与订单）')
const spList = await call('GET', '/api/mall/supplies?page=1&size=50')
const spListData = spList.body?.data || {}
const spFirst = spListData.list?.[0]
check('SP01', '宠物用品在售列表（游客可访问）：11 个上架商品，按销量倒序，含库存/销量/城市/图片/救助站', spList.status === 200 && spList.body?.code === 200 && spListData.total === 11 && spListData.list?.length === 11 && spFirst?.stock === 100 && spFirst?.sales === 0 && !!spFirst?.city && !!spFirst?.shelterName && Array.isArray(spFirst?.images) && spListData.list.every((p) => p.status === undefined), `total=${spListData.total} first=${spFirst?.id}:${spFirst?.name}:${spFirst?.stock}`)
const spFood = await call('GET', '/api/mall/supplies?category=' + encodeURIComponent('宠物粮') + '&size=50')
check('SP02', '宠物用品分类筛选「宠物粮」：4 个且分类一致', spFood.body?.code === 200 && spFood.body?.data?.total === 4 && spFood.body.data.list.every((p) => p.category === '宠物粮'), `total=${spFood.body?.data?.total}`)
const spCity = await call('GET', '/api/mall/supplies?city=' + encodeURIComponent('上海') + '&size=50')
const spCityAgain = await call('GET', '/api/mall/supplies?city=' + encodeURIComponent('上海市') + '&size=50')
const spCityNone = await call('GET', '/api/mall/supplies?city=' + encodeURIComponent('北京') + '&size=50')
check('SP03', '宠物用品按城市筛选：上海（含「上海市」写法兼容）=11 个上架商品且均 city=上海（不含下架 206）；无救助站城市北京返回空', spCity.body?.code === 200 && spCity.body?.data?.total === 11 && spCityAgain.body?.data?.total === 11 && spCity.body.data.list.every((p) => p.city === '上海' && p.id !== 206 && p.status === undefined) && spCityNone.body?.code === 200 && spCityNone.body?.data?.total === 0, `上海=${spCity.body?.data?.total} 上海市=${spCityAgain.body?.data?.total} 北京=${spCityNone.body?.data?.total}`)
const spDetail = await call('GET', '/api/mall/supplies/201')
check('SP04', '宠物用品详情 201：价格 29.9、库存 100、销量 0、含图片数组与救助站；已下架 206 返回业务码 404', spDetail.body?.code === 200 && spDetail.body?.data?.name?.includes('公益猫粮') && Number(spDetail.body?.data?.price) === 29.9 && spDetail.body?.data?.stock === 100 && spDetail.body?.data?.sales === 0 && spDetail.body?.data?.images?.length === 1 && (await call('GET', '/api/mall/supplies/206')).body?.code === 404, brief(spDetail.body?.data)?.slice(0, 140))
const spBuyNoAuth = await call('POST', '/api/mall/supplies/201/orders', { json: { quantity: 1, receiver: '张三', receiverPhone: '13912345678', address: '北京市朝阳区测试路 1 号' } })
const spBuyQty0 = await call('POST', '/api/mall/supplies/201/orders', { token: adopter, json: { quantity: 0, receiver: '张三', receiverPhone: '13912345678', address: '北京市朝阳区测试路 1 号' } })
const spBuyBadPhone = await call('POST', '/api/mall/supplies/201/orders', { token: adopter, json: { quantity: 1, receiver: '张三', receiverPhone: '12345', address: '北京市朝阳区测试路 1 号' } })
const spBuyOver = await call('POST', '/api/mall/supplies/201/orders', { token: adopter, json: { quantity: 100, receiver: '张三', receiverPhone: '13912345678', address: '北京市朝阳区测试路 1 号' } })
const sp201AfterOver = await call('GET', '/api/mall/supplies/201')
check('SP05', '下单参数校验：未登录 401；数量 0 / 超过单次上限 100 / 手机号错误均返回 HTTP 400 且不改库存', spBuyNoAuth.status === 401 && spBuyNoAuth.body?.code === 401 && spBuyQty0.status === 400 && spBuyBadPhone.status === 400 && spBuyOver.status === 400 && sp201AfterOver.body?.data?.stock === 100 && sp201AfterOver.body?.data?.sales === 0, `noauth=${spBuyNoAuth.status} qty0=${spBuyQty0.status} phone=${spBuyBadPhone.status} over=${spBuyOver.status} stock=${sp201AfterOver.body?.data?.stock}`)
const spBuyOk = await call('POST', '/api/mall/supplies/201/orders', { token: adopter, json: { quantity: 2, receiver: '张三', receiverPhone: '13912345678', address: '北京市朝阳区测试路 1 号' } })
const spOrderNo = spBuyOk.body?.data?.orderNo
const spOrderId = spBuyOk.body?.data?.id
const sp201AfterBuy = await call('GET', '/api/mall/supplies/201')
check('SP06', '购买成功：数量 2、单价 29.9、金额 59.8、待发货；库存 100→98、销量 0→2；手机号脱敏', spBuyOk.body?.code === 200 && !!spOrderNo && spBuyOk.body?.data?.quantity === 2 && Number(spBuyOk.body?.data?.amount) === 59.8 && spBuyOk.body?.data?.status === 1 && spBuyOk.body?.data?.statusName === '待发货' && spBuyOk.body?.data?.receiverPhone === '139****5678' && sp201AfterBuy.body?.data?.stock === 98 && sp201AfterBuy.body?.data?.sales === 2, `order=${spOrderNo} stock=${sp201AfterBuy.body?.data?.stock} sales=${sp201AfterBuy.body?.data?.sales}`)
const spMine = await call('GET', '/api/mall/supplies/orders/mine', { token: adopter })
const spOrder = await call('GET', '/api/mall/supplies/orders/' + spOrderNo, { token: adopter })
const spCross = await call('GET', '/api/mall/supplies/orders/' + spOrderNo, { token: poster })
const spGhostOrder = await call('GET', '/api/mall/supplies/orders/999999999999999999', { token: adopter })
check('SP07', '我的订单列表/详情可见；其他用户查看返回业务码 404；不存在订单 404', spMine.body?.code === 200 && spMine.body?.data?.total === 1 && spMine.body?.data?.list?.[0]?.orderNo === spOrderNo && spOrder.body?.code === 200 && spOrder.body?.data?.productName?.includes('公益猫粮') && spCross.body?.code === 404 && spGhostOrder.body?.code === 404, `mine=${spMine.body?.data?.total} cross=${spCross.body?.code}`)
const spAdminList = await call('GET', '/admin/supply-orders', { token: admin3 })
const spAdminOther = await call('GET', '/admin/supply-orders', { token: admin1 })
const spAdminDetail = await call('GET', '/admin/supply-orders/' + spOrderId, { token: admin3 })
check('SP08', '后台订单（admin3）：本站在用品订单 1 条，含商品/买家昵称/金额；admin1 租户隔离为 0；详情可读', spAdminList.body?.code === 200 && spAdminList.body?.data?.total === 1 && spAdminList.body?.data?.list?.[0]?.orderNo === spOrderNo && spAdminList.body?.data?.list?.[0]?.productName?.includes('公益猫粮') && !!spAdminList.body?.data?.list?.[0]?.buyerNickname && spAdminOther.body?.data?.total === 0 && spAdminDetail.body?.code === 200 && spAdminDetail.body?.data?.id === spOrderId, `admin3=${spAdminList.body?.data?.total} admin1=${spAdminOther.body?.data?.total}`)
const spShip = await call('POST', '/admin/supply-orders/' + spOrderId + '/ship', { token: admin3, json: { company: '顺丰速运', logisticsNo: 'SF1234567890' } })
const spShipAgain = await call('POST', '/admin/supply-orders/' + spOrderId + '/ship', { token: admin3, json: { company: '顺丰速运', logisticsNo: 'SF1234567890' } })
const spShipCross = await call('POST', '/admin/supply-orders/' + spOrderId + '/ship', { token: admin1, json: { company: '顺丰速运', logisticsNo: 'SF1234567890' } })
const spAfterShip = await call('GET', '/api/mall/supplies/orders/' + spOrderNo, { token: adopter })
check('SP09', '发货：admin3 发货成功（状态 2 已发货 + 物流信息）；重复发货 409；跨站 admin1 发货 404', spShip.body?.code === 200 && spShipAgain.body?.code === 409 && spShipCross.body?.code === 404 && spAfterShip.body?.data?.status === 2 && spAfterShip.body?.data?.statusName === '已发货' && spAfterShip.body?.data?.logisticsCompany === '顺丰速运' && spAfterShip.body?.data?.logisticsNo === 'SF1234567890', `ship=${spShip.body?.code} again=${spShipAgain.body?.code} cross=${spShipCross.body?.code}`)
const spConfirm = await call('POST', '/api/mall/supplies/orders/' + spOrderNo + '/confirm', { token: adopter })
const spConfirmAgain = await call('POST', '/api/mall/supplies/orders/' + spOrderNo + '/confirm', { token: adopter })
const spAfterDone = await call('GET', '/api/mall/supplies/orders/' + spOrderNo, { token: adopter })
const spAdminDone = await call('GET', '/admin/supply-orders?status=3', { token: admin3 })
check('SP10', '确认收货：已发货→已完成（状态 3）；重复确认 409；后台按状态 3 可查到该单', spConfirm.body?.code === 200 && spConfirmAgain.body?.code === 409 && spAfterDone.body?.data?.status === 3 && spAfterDone.body?.data?.statusName === '已完成' && spAdminDone.body?.data?.total === 1, `confirm=${spConfirm.body?.code} again=${spConfirmAgain.body?.code} done=${spAdminDone.body?.data?.total}`)
const spLow = await call('PUT', '/admin/products/201', { token: admin3, json: { stock: 1 } })
const spBuyShort = await call('POST', '/api/mall/supplies/201/orders', { token: adopter, json: { quantity: 2, receiver: '张三', receiverPhone: '13912345678', address: '北京市朝阳区测试路 1 号' } })
const spAfterShort = await call('GET', '/api/mall/supplies/201')
await call('PUT', '/admin/products/201', { token: admin3, json: { stock: 100 } })
check('SP11', '库存不足分支：后台把 201 库存改为 1 后购买 2 件返回业务码 409 且库存保持 1（不超卖），随后恢复库存', spLow.body?.code === 200 && spBuyShort.body?.code === 409 && String(spBuyShort.body?.message).includes('库存不足') && spAfterShort.body?.data?.stock === 1, `buy=${spBuyShort.body?.code}/${spBuyShort.body?.message} stock=${spAfterShort.body?.data?.stock}`)

section('13. 宠物送养发布与审核')

// PS01 公开救助站列表
const psShelters = await call('GET', '/api/shelters')
const psShelter1 = await call('GET', '/api/shelters/1')
check('PS01', '公开救助站列表 /api/shelters（游客可访问）：返回全部站点且含 1 号站；原 /api/shelters/{id} 不受影响',
  psShelters.status === 200 && psShelters.body?.code === 200 && Array.isArray(psShelters.body?.data) && psShelters.body.data.length >= 3 && psShelters.body.data.some((s) => s.id === 1) && psShelter1.body?.code === 200 && psShelter1.body?.data?.id === 1,
  `total=${psShelters.body?.data?.length}`)

// PS02 提交校验
const psBase = { city: '上海', name: '送养测试猫', species: '猫', breed: '中华田园猫', gender: 2, ageMonth: 6, size: '小', vaccinated: 1, neutered: 0, dewormed: 1, health: '健康', personality: '亲人', story: '送养测试故事', images: ['/static/pet/naitang.jpg'], cover: '/static/pet/naitang.jpg' }
const psNoAuth = await call('POST', '/api/pet-submissions', { json: psBase })
const psBadName = await call('POST', '/api/pet-submissions', { token: adopter, json: { ...psBase, name: '   ' } })
const psLongName = await call('POST', '/api/pet-submissions', { token: adopter, json: { ...psBase, name: '猫'.repeat(33) } })
const psBadSpecies = await call('POST', '/api/pet-submissions', { token: adopter, json: { ...psBase, species: '兔子' } })
const psBadAge = await call('POST', '/api/pet-submissions', { token: adopter, json: { ...psBase, ageMonth: 361 } })
const psTooManyImgs = await call('POST', '/api/pet-submissions', { token: adopter, json: { ...psBase, images: Array.from({ length: 7 }, (_, i) => `/static/pet/${i}.jpg`) } })
const psLongStory = await call('POST', '/api/pet-submissions', { token: adopter, json: { ...psBase, story: '字'.repeat(2001) } })
check('PS02', '提交校验：未登录 HTTP 401；空名称/超长名称/非法物种/月龄超界/图片超过 6 张/故事超过 2000 字均返回业务码 400',
  psNoAuth.status === 401 && psNoAuth.body?.code === 401 && [psBadName, psLongName, psBadSpecies, psBadAge, psTooManyImgs, psLongStory].every((r) => r.body?.code === 400),
  `noauth=${psNoAuth.status} bad=${[psBadName, psLongName, psBadSpecies, psBadAge, psTooManyImgs, psLongStory].map((r) => r.body?.code).join('/')}`)

// PS03 提交成功（待审核）
const psSubmit = await call('POST', '/api/pet-submissions', { token: adopter, json: psBase })
const psId = psSubmit.body?.data
const psMine = await call('GET', '/api/pet-submissions/mine', { token: adopter })
const psMineOne = psMine.body?.data?.list?.find((s) => s.id === psId)
check('PS03', '提交送养成功：状态待审核、返回申请 ID；我的发布列表可见且含图片数组/发布人昵称/待审核文案',
  psSubmit.body?.code === 200 && psId > 0 && psMineOne?.status === 0 && psMineOne?.statusText === '待审核' && psMineOne?.name === '送养测试猫' && Array.isArray(psMineOne?.images) && psMineOne.images.length === 1 && psMineOne?.publisherNickname === '领养测试员' && !psMineOne?.petId,
  `id=${psId} mine=${psMine.body?.data?.total}`)

// PS04 站内信通知
const psMsgs = await call('GET', '/api/messages?page=1&size=20', { token: adopter })
check('PS04', '站内信通知：发布人收到「送养申请已提交」', (psMsgs.body?.data?.list || []).some((m) => m.title === '送养申请已提交' && String(m.content).includes('送养测试猫')), `msgs=${psMsgs.body?.data?.total}`)

// PS05 待审核期间 C 端不可见
const psPublicList = await call('GET', '/api/pets?keyword=' + encodeURIComponent('送养测试猫'))
const psPublicHome = await call('GET', '/api/home')
const psPublicSearch = await call('GET', '/api/search?keyword=' + encodeURIComponent('送养测试猫'))
check('PS05', '待审核期间用户端不可见：宠物列表/搜索/首页均查不到；未生成宠物档案',
  psPublicList.body?.data?.total === 0 && !(psPublicHome.body?.data?.pets || []).some((p) => p.name === '送养测试猫') && psPublicSearch.body?.data?.pets?.length === 0,
  `list=${psPublicList.body?.data?.total} search=${psPublicSearch.body?.data?.pets?.length}`)

// PS06 权限边界
const psOtherDetail = await call('GET', '/api/pet-submissions/' + psId, { token: poster })
const psOtherPut = await call('PUT', '/api/pet-submissions/' + psId, { token: poster, json: { ...psBase, name: '被他人修改' } })
const psOtherWithdraw = await call('POST', '/api/pet-submissions/' + psId + '/withdraw', { token: poster })
const psUserAdmin = await call('GET', '/admin/pet-submissions', { token: adopter })
const psUserApprove = await call('POST', '/admin/pet-submissions/' + psId + '/approve', { token: adopter, json: { shelterId: 1 } })
const psGhost = await call('GET', '/api/pet-submissions/999999999999', { token: adopter })
check('PS06', '权限边界：他人查看/修改/撤回返回业务码 404；普通用户访问审核列表/审核接口 HTTP 403；不存在申请 404',
  psOtherDetail.body?.code === 404 && psOtherPut.body?.code === 404 && psOtherWithdraw.body?.code === 404 && psUserAdmin.status === 403 && psUserApprove.status === 403 && psGhost.body?.code === 404,
  `other=${psOtherDetail.body?.code}/${psOtherPut.body?.code}/${psOtherWithdraw.body?.code} userAdmin=${psUserAdmin.status}/${psUserApprove.status} ghost=${psGhost.body?.code}`)

// PS07 管理端列表与详情
const psAdminList = await call('GET', '/admin/pet-submissions?status=0', { token: admin3 })
const psPending = await call('GET', '/admin/pet-submissions/pending-count', { token: admin3 })
const psAdminDetail = await call('GET', '/admin/pet-submissions/' + psId, { token: admin3 })
const psAdminRow = psAdminList.body?.data?.list?.find((s) => s.id === psId)
check('PS07', '管理端审核列表（admin3）：待审核 1 条，含发布人/城市/图片；按发布人城市上海推荐归属 1 号站；待审核数量为 1',
  psAdminList.body?.code === 200 && psAdminList.body?.data?.total === 1 && psAdminRow?.publisherNickname === '领养测试员' && psAdminRow?.city === '上海' && psAdminRow?.images?.length === 1 && psAdminRow?.suggestedShelterId === 1 && psPending.body?.data === 1 && psAdminDetail.body?.data?.id === psId,
  `total=${psAdminList.body?.data?.total} suggested=${psAdminRow?.suggestedShelterId} pending=${psPending.body?.data}`)

// PS08 驳回校验
const psRejectBlank = await call('POST', '/admin/pet-submissions/' + psId + '/reject', { token: admin3, json: { reason: '   ' } })
const psRejectLong = await call('POST', '/admin/pet-submissions/' + psId + '/reject', { token: admin3, json: { reason: '字'.repeat(201) } })
const psStillPending = await call('GET', '/api/pet-submissions/' + psId, { token: adopter })
check('PS08', '驳回校验：原因为空或超过 200 字返回业务码 400，申请仍为待审核', psRejectBlank.body?.code === 400 && psRejectLong.body?.code === 400 && psStillPending.body?.data?.status === 0, `${psRejectBlank.body?.code}/${psRejectLong.body?.code}`)

// PS09 驳回成功 + 通知
const psReject = await call('POST', '/admin/pet-submissions/' + psId + '/reject', { token: admin3, json: { reason: '照片不够清晰，请补充正面照' } })
const psAfterReject = await call('GET', '/api/pet-submissions/' + psId, { token: adopter })
const psRejectMsgs = await call('GET', '/api/messages?page=1&size=20', { token: adopter })
check('PS09', '驳回成功：状态已驳回并记录原因/审核人/时间；发布人收到带原因的站内信；用户端仍不可见',
  psReject.body?.code === 200 && psAfterReject.body?.data?.status === 2 && psAfterReject.body?.data?.statusText === '已驳回' && psAfterReject.body?.data?.rejectReason === '照片不够清晰，请补充正面照' && psAfterReject.body?.data?.reviewerName === '测试站管理员' && !!psAfterReject.body?.data?.reviewTime && (psRejectMsgs.body?.data?.list || []).some((m) => m.title === '送养申请未通过审核' && String(m.content).includes('照片不够清晰')) && (await call('GET', '/api/pets?keyword=' + encodeURIComponent('送养测试猫'))).body?.data?.total === 0,
  `status=${psAfterReject.body?.data?.status} reason=${psAfterReject.body?.data?.rejectReason}`)

// PS10 驳回后修改重提
const psUpdate = await call('PUT', '/api/pet-submissions/' + psId, { token: adopter, json: { ...psBase, name: '送养测试猫（已补充照片）', story: '已补充清晰照片', images: ['/static/pet/naitang.jpg', '/static/pet/orange.jpg'], cover: '/static/pet/naitang.jpg' } })
const psAfterUpdate = await call('GET', '/api/pet-submissions/' + psId, { token: adopter })
check('PS10', '驳回后修改重提：状态自动回到待审核、驳回原因清空、内容与图片已更新',
  psUpdate.body?.code === 200 && psAfterUpdate.body?.data?.status === 0 && psAfterUpdate.body?.data?.rejectReason == null && psAfterUpdate.body?.data?.name === '送养测试猫（已补充照片）' && psAfterUpdate.body?.data?.images?.length === 2 && psAfterUpdate.body?.data?.story === '已补充清晰照片',
  `status=${psAfterUpdate.body?.data?.status} name=${psAfterUpdate.body?.data?.name}`)

// PS11 通过校验 + 通过
const psApproveNoShelter = await call('POST', '/admin/pet-submissions/' + psId + '/approve', { token: admin3, json: {} })
const psApproveGhostShelter = await call('POST', '/admin/pet-submissions/' + psId + '/approve', { token: admin3, json: { shelterId: 99999 } })
const psApprove = await call('POST', '/admin/pet-submissions/' + psId + '/approve', { token: admin3, json: { shelterId: 1 } })
const psPetId = psApprove.body?.data
const psApproveAgain = await call('POST', '/admin/pet-submissions/' + psId + '/approve', { token: admin3, json: { shelterId: 1 } })
const psRejectAfter = await call('POST', '/admin/pet-submissions/' + psId + '/reject', { token: admin3, json: { reason: '重复审核' } })
check('PS11', '审核通过：未选救助站/救助站不存在返回业务码 400/404；通过成功返回新宠物 ID；重复通过/通过后再驳回返回业务码 409',
  psApproveNoShelter.body?.code === 400 && psApproveGhostShelter.body?.code === 404 && psApprove.body?.code === 200 && psPetId > 0 && psApproveAgain.body?.code === 409 && psRejectAfter.body?.code === 409,
  `noShelter=${psApproveNoShelter.body?.code} ghost=${psApproveGhostShelter.body?.code} petId=${psPetId} again=${psApproveAgain.body?.code}/${psRejectAfter.body?.code}`)

// PS12 通过后 C 端发布
const psPetDetail = await call('GET', '/api/pets/' + psPetId)
const psPublicAfter = await call('GET', '/api/pets?keyword=' + encodeURIComponent('送养测试猫'))
const psHomeAfter = await call('GET', '/api/home')
const psMineAfter = await call('GET', '/api/pet-submissions/mine', { token: adopter })
const psApprovedRow = psMineAfter.body?.data?.list?.find((s) => s.id === psId)
check('PS12', '通过后发布：生成宠物档案（source=1 个人送养、ownerUserId=202、发布人昵称、归属所选 1 号站、状态待领养）；宠物列表/首页可查；我的发布显示已通过并关联 petId',
  psPetDetail.body?.code === 200 && psPetDetail.body?.data?.name === '送养测试猫（已补充照片）' && psPetDetail.body?.data?.source === 1 && psPetDetail.body?.data?.ownerUserId === 202 && psPetDetail.body?.data?.publisherName === '领养测试员' && psPetDetail.body?.data?.shelterId === 1 && psPetDetail.body?.data?.status === 0 && psPublicAfter.body?.data?.total === 1 && psPublicAfter.body?.data?.list?.[0]?.id === psPetId && (psHomeAfter.body?.data?.pets || []).some((p) => p.id === psPetId) && psApprovedRow?.status === 1 && psApprovedRow?.statusText === '已通过' && psApprovedRow?.petId === psPetId && psApprovedRow?.shelterName === '阳光流浪动物救助站',
  `pet=${psPetId} public=${psPublicAfter.body?.data?.total} home=${(psHomeAfter.body?.data?.pets || []).some((p) => p.id === psPetId)}`)

// PS13 归属救助站与租户隔离
const psAdmin1Pets = await call('GET', '/admin/pets/page?keyword=' + encodeURIComponent('送养测试猫'), { token: admin1 })
const psAdmin3Pets = await call('GET', '/admin/pets/page?keyword=' + encodeURIComponent('送养测试猫'), { token: admin3 })
check('PS13', '通过后归属管理员所选救助站（跨站分配生效）：1 号站后台宠物列表可见该宠物，3 号站不可见',
  psAdmin1Pets.body?.code === 200 && psAdmin1Pets.body?.data?.total === 1 && psAdmin1Pets.body?.data?.list?.[0]?.id === psPetId && psAdmin3Pets.body?.data?.total === 0,
  `admin1=${psAdmin1Pets.body?.data?.total} admin3=${psAdmin3Pets.body?.data?.total}`)

// PS14 已通过不可修改/撤回/删除
const psPutApproved = await call('PUT', '/api/pet-submissions/' + psId, { token: adopter, json: psBase })
const psWithdrawApproved = await call('POST', '/api/pet-submissions/' + psId + '/withdraw', { token: adopter })
const psDeleteApproved = await call('DELETE', '/api/pet-submissions/' + psId, { token: adopter })
check('PS14', '已通过的申请不可修改/撤回/删除（均返回业务码 409）', psPutApproved.body?.code === 409 && psWithdrawApproved.body?.code === 409 && psDeleteApproved.body?.code === 409, `${psPutApproved.body?.code}/${psWithdrawApproved.body?.code}/${psDeleteApproved.body?.code}`)

// PS15 撤回与删除
const psSecond = await call('POST', '/api/pet-submissions', { token: adopter, json: { ...psBase, name: '送养撤回测试' } })
const psSecondId = psSecond.body?.data
const psDeletePending = await call('DELETE', '/api/pet-submissions/' + psSecondId, { token: adopter })
const psWithdraw = await call('POST', '/api/pet-submissions/' + psSecondId + '/withdraw', { token: adopter })
const psWithdrawAgain = await call('POST', '/api/pet-submissions/' + psSecondId + '/withdraw', { token: adopter })
const psPutWithdrawn = await call('PUT', '/api/pet-submissions/' + psSecondId, { token: adopter, json: psBase })
const psAfterWithdraw = await call('GET', '/api/pet-submissions/' + psSecondId, { token: adopter })
const psDeleteWithdrawn = await call('DELETE', '/api/pet-submissions/' + psSecondId, { token: adopter })
const psAfterDelete = await call('GET', '/api/pet-submissions/' + psSecondId, { token: adopter })
const psPendingAfter = await call('GET', '/admin/pet-submissions/pending-count', { token: admin3 })
check('PS15', '撤回与删除：待审核不可删除（409）；撤回成功状态已撤回且不可再撤回/修改（409）；已撤回可删除，删除后详情 404；待审核数量回到 0',
  psDeletePending.body?.code === 409 && psWithdraw.body?.code === 200 && psWithdrawAgain.body?.code === 409 && psPutWithdrawn.body?.code === 409 && psAfterWithdraw.body?.data?.status === 3 && psAfterWithdraw.body?.data?.statusText === '已撤回' && psDeleteWithdrawn.body?.code === 200 && psAfterDelete.body?.code === 404 && psPendingAfter.body?.data === 0,
  `delPending=${psDeletePending.body?.code} withdraw=${psWithdraw.body?.code} status=${psAfterWithdraw.body?.data?.status} del=${psDeleteWithdrawn.body?.code} pending=${psPendingAfter.body?.data}`)

// PS16 列表筛选与关键词
const psAdminAll = await call('GET', '/admin/pet-submissions', { token: admin3 })
const psAdminApproved = await call('GET', '/admin/pet-submissions?status=1', { token: admin3 })
const psAdminKw = await call('GET', '/admin/pet-submissions?keyword=' + encodeURIComponent('撤回测试'), { token: admin3 })
const psMineApproved = await call('GET', '/api/pet-submissions/mine?status=1', { token: adopter })
check('PS16', '列表筛选：管理端全部 1 条（已通过）、status=1 命中 1 条、按已删除关键词查询 0 条；我的发布按状态筛选已通过 1 条',
  psAdminAll.body?.data?.total === 1 && psAdminApproved.body?.data?.total === 1 && psAdminKw.body?.data?.total === 0 && psMineApproved.body?.data?.total === 1 && psMineApproved.body?.data?.list?.[0]?.id === psId,
  `all=${psAdminAll.body?.data?.total} approved=${psAdminApproved.body?.data?.total} kw=${psAdminKw.body?.data?.total} mineApproved=${psMineApproved.body?.data?.total}`)

// =========================================================================
// 覆盖率与汇总
// =========================================================================
const uncovered = ROUTES.map(([m, p]) => `${m} ${p}`).filter((k) => !routeHits.has(k))
check('COV01', `全部接口覆盖：${ROUTES.length} 个 Controller 接口均被实际调用`, uncovered.length === 0, `covered=${routeHits.size}/${ROUTES.length}, uncovered=${uncovered.join(', ')}`)

const passed = results.filter((r) => r.pass && !r.info).length
const failed = results.filter((r) => !r.pass).length
const infos = results.filter((r) => r.info).length
console.log(`\n========== SUMMARY: PASS=${passed} FAIL=${failed} INFO=${infos} | ROUTES ${routeHits.size}/${ROUTES.length} ==========`)
for (const r of results.filter((x) => !x.pass)) console.log(`FAIL [${r.section}] ${r.id} ${r.name} | ${r.detail}`)
const out = {
  runAt: new Date().toISOString(),
  base: BASE,
  summary: { passed, failed, infos, routesCovered: routeHits.size, routesTotal: ROUTES.length },
  routeHits: Object.fromEntries(routeHits),
  uncovered,
  results,
}
fs.writeFileSync(new URL('./api_full_results.json', import.meta.url), JSON.stringify(out, null, 2))
console.log('结果已写入 qa/api_full_results.json')
