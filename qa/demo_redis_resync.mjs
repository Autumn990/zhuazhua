// 从演示库备份恢复后，重建 Redis 中的抢购预热数据（活动库存/时间窗/已购用户集合）。
// 用法：先 mysql zhuazhua < 备份.sql，再 node qa/demo_redis_resync.mjs
import { spawnSync } from 'node:child_process'

const MYSQL = process.env.MYSQL_BIN || 'mysql'
const MYSQL_USER = process.env.MYSQL_USER || 'root'
const MYSQL_PWD = process.env.MYSQL_PASSWORD || ''
const REDIS = process.env.REDIS_CLI || 'redis-cli'
const REDIS_PWD = process.env.REDIS_PASSWORD || ''
const API = process.env.API_BASE || 'http://127.0.0.1:8081'

function mysqlQuery(sql) {
  const r = spawnSync(MYSQL, [`-u${MYSQL_USER}`, `-p${MYSQL_PWD}`, '-N', '-B', '-e', sql], { encoding: 'utf8' })
  if (r.status !== 0) { console.error('mysql query failed:', r.stderr?.slice(0, 300)); process.exit(1) }
  return r.stdout.trim().split(/\r?\n/).filter(Boolean)
}
function redis(...args) {
  const full = REDIS_PWD ? ['-a', REDIS_PWD, ...args] : args
  const r = spawnSync(REDIS, full, { encoding: 'utf8' })
  return (r.stdout || '').trim()
}

redis('FLUSHDB')
console.log('Redis FLUSHDB')

const adminByShelter = { 1: 'admin1', 2: 'admin2', 3: 'nuanzhua_bj', 4: 'zhujiang_gz', 5: 'rongcheng_cd', 6: 'xihu_hz', 7: 'jiangcheng_wh' }
const tokens = {}
async function login(username) {
  const r = await fetch(API + '/api/auth/login-password', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ username, password: '123456' }) })
  const j = await r.json()
  if (j.code !== 200) throw new Error(`login ${username} failed: ${JSON.stringify(j)}`)
  return j.data.token
}

const ongoing = mysqlQuery('SELECT a.id, a.shelter_id FROM zhuazhua.flash_activity a WHERE a.status=1 AND a.start_time<=NOW() AND a.end_time>=NOW() ORDER BY a.id')
for (const line of ongoing) {
  const [id, shelterId] = line.split('\t')
  const uname = adminByShelter[shelterId]
  if (!tokens[uname]) tokens[uname] = await login(uname)
  const r = await fetch(`${API}/admin/activities/${id}/warmup`, { method: 'POST', headers: { Authorization: tokens[uname] } })
  const j = await r.json()
  if (j.code !== 200) throw new Error(`warmup ${id} failed: ${JSON.stringify(j)}`)
  console.log(`activity ${id} (shelter ${shelterId}) warmed up`)
}

const orderPairs = mysqlQuery('SELECT o.activity_id, o.user_id FROM zhuazhua.mall_order o JOIN zhuazhua.flash_activity a ON a.id=o.activity_id WHERE a.status=1 AND a.start_time<=NOW() AND a.end_time>=NOW()')
for (const line of orderPairs) {
  const [actId, userId] = line.split('\t')
  redis('SADD', `flash:users:${actId}`, userId)
}
console.log(`synced ${orderPairs.length} bought users`)
