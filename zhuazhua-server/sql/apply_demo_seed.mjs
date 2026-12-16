// 一键应用「丰富演示数据」：schema.sql + data.sql + demo_seed.sql → FLUSHDB → 预热进行中的抢购活动 → 同步已购用户到 Redis
// 用法：node zhuazhua-server/sql/apply_demo_seed.mjs
// 可用环境变量：MYSQL_BIN / MYSQL_USER / MYSQL_PASSWORD / REDIS_CLI / REDIS_PASSWORD / API_BASE
import { spawnSync } from 'node:child_process'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const here = path.dirname(fileURLToPath(import.meta.url))
const MYSQL = process.env.MYSQL_BIN || 'mysql'
const MYSQL_USER = process.env.MYSQL_USER || 'root'
const MYSQL_PWD = process.env.MYSQL_PASSWORD || ''
const REDIS = process.env.REDIS_CLI || 'redis-cli'
const REDIS_PWD = process.env.REDIS_PASSWORD || ''
const API = process.env.API_BASE || 'http://127.0.0.1:8081'
const DEMO_PASSWORD = process.env.DEMO_PASSWORD || '123456'

function mysqlArgs(extra = []) {
  const auth = MYSQL_PWD ? [`-p${MYSQL_PWD}`] : []
  return [`-u${MYSQL_USER}`, ...auth, ...extra]
}
function runMysqlFile(file) {
  const full = path.join(here, file)
  const r = spawnSync(MYSQL, mysqlArgs(['--default-character-set=utf8mb4']), { input: fs.readFileSync(full), encoding: 'utf8' })
  if (r.status !== 0) { console.error(`mysql < ${file} failed:`, r.stderr?.slice(0, 500)); process.exit(1) }
  console.log('applied', file)
}
function mysqlQuery(sql) {
  const r = spawnSync(MYSQL, mysqlArgs(['-N', '-B', '-e', sql]), { encoding: 'utf8' })
  if (r.status !== 0) { console.error('mysql query failed:', r.stderr?.slice(0, 300)); process.exit(1) }
  return r.stdout.trim().split(/\r?\n/).filter(Boolean)
}
function redis(...args) {
  const full = REDIS_PWD ? ['-a', REDIS_PWD, ...args] : args
  const r = spawnSync(REDIS, full, { encoding: 'utf8' })
  return (r.stdout || '').trim()
}

console.log('1) 重置数据库并导入基础 + 演示数据 …')
runMysqlFile('schema.sql')
runMysqlFile('data.sql')
runMysqlFile('demo_seed.sql')
redis('FLUSHDB')
console.log('   Redis FLUSHDB')

// 各救助站管理员登录用户名（密码均为默认 123456，首次登录自动补写哈希）
const adminByShelter = { 1: 'admin1', 2: 'admin2', 3: 'nuanzhua_bj', 4: 'zhujiang_gz', 5: 'rongcheng_cd', 6: 'xihu_hz', 7: 'jiangcheng_wh' }
const tokens = {}
async function login(username) {
  const r = await fetch(API + '/api/auth/login-password', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ username, password: DEMO_PASSWORD }) })
  const j = await r.json()
  if (j.code !== 200) throw new Error(`login ${username} failed: ${JSON.stringify(j)}`)
  return j.data.token
}

console.log('2) 预热进行中的抢购活动 …')
const ongoing = mysqlQuery("SELECT a.id, a.shelter_id FROM zhuazhua.flash_activity a WHERE a.status=1 AND a.start_time<=NOW() AND a.end_time>=NOW() ORDER BY a.id")
for (const line of ongoing) {
  const [id, shelterId] = line.split('\t')
  const uname = adminByShelter[shelterId]
  if (!tokens[uname]) tokens[uname] = await login(uname)
  const r = await fetch(`${API}/admin/activities/${id}/warmup`, { method: 'POST', headers: { Authorization: tokens[uname] } })
  const j = await r.json()
  if (j.code !== 200) throw new Error(`warmup ${id} failed: ${JSON.stringify(j)}`)
  console.log(`   activity ${id} (shelter ${shelterId}) warmed up`)
}

console.log('3) 同步已下单用户到 Redis 已购集合（防止演示账号重复抢购同一活动）…')
const orderPairs = mysqlQuery(`SELECT o.activity_id, o.user_id FROM zhuazhua.mall_order o JOIN zhuazhua.flash_activity a ON a.id=o.activity_id WHERE a.status=1 AND a.start_time<=NOW() AND a.end_time>=NOW()`)
for (const line of orderPairs) {
  const [actId, userId] = line.split('\t')
  redis('SADD', `flash:users:${actId}`, userId)
}
console.log(`   synced ${orderPairs.length} bought users`)

console.log('4) 校验数据量 …')
const tables = ['shelter', '`user`', 'pet', 'adoption_application', 'application_timeline', 'adoption_notice', 'mall_product', 'flash_activity', 'mall_order', 'post', 'post_comment', 'post_like', 'follow', 'pet_favorite', 'sign_in', 'message', 'post_report', 'daily_stat']
const rows = mysqlQuery('SELECT ' + tables.map((t) => `(SELECT COUNT(*) FROM zhuazhua.${t})`).join(', '))[0].split('\t')
tables.forEach((t, i) => console.log(`   ${t.replace(/`/g, '').padEnd(22)} ${rows[i]}`))

const home = await (await fetch(API + '/api/home')).json()
console.log('5) 首页抽样：', {
  code: home.code,
  pets: home.data?.pets?.length,
  activities: home.data?.activities?.length,
  posts: home.data?.posts?.length,
  topPost: home.data?.posts?.[0]?.content?.slice(0, 24),
})
console.log('完成。演示管理员：admin1 / admin2 / nuanzhua_bj / zhujiang_gz / rongcheng_cd / xihu_hz / jiangcheng_wh，密码均为 123456')
