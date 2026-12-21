/**
 * 给演示库造几笔真实的宠物用品订单（下单 → 发货 → 确认收货），让三端「宠物用品 / 用品订单」页面有内容。
 * 幂等：若某用户已有用品订单则跳过其下单块。
 * 运行：node qa/demo_supply_orders.mjs
 */
const BASE = 'http://127.0.0.1:8081'

async function api(method, path, token, body, params) {
  const url = new URL(BASE + path)
  if (params) for (const [k, v] of Object.entries(params)) if (v !== undefined && v !== null) url.searchParams.set(k, v)
  const res = await fetch(url, {
    method,
    headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: token } : {}) },
    body: body ? JSON.stringify(body) : undefined,
  })
  const json = await res.json().catch(() => ({}))
  if (json.code !== 200) throw new Error(`${method} ${path} -> ${json.code} ${json.message || ''}`)
  return json.data
}

async function login(username) {
  const d = await api('POST', '/api/auth/login-password', null, { username, password: '123456' })
  return d.token
}

const ADDR = {
  xiaonuan: { receiver: '爪爪小暖', phone: '13800000003', address: '湖北省武汉市武昌区暖阳路 18 号 2 栋 502' },
  buding_mama: { receiver: '布丁妈妈', phone: '13900000021', address: '上海市徐汇区田林东路 66 弄 8 号 302' },
  juzuo_daren: { receiver: '橘座大人', phone: '13900000023', address: '北京市朝阳区望京西园三区 312 号楼 1201' },
  rongcheng_maojie: { receiver: '蓉城猫姐', phone: '13900000029', address: '四川省成都市武侯区玉林南路 7 号 1 单元 601' },
}

const ORDERS = [
  // 待发货：小暖买了 2 袋公益宠物粮
  { user: 'xiaonuan', productId: 1, qty: 2, shipBy: null, confirm: false },
  // 已发货：布丁妈妈买了保暖窝，上海站已发货
  { user: 'buding_mama', productId: 3, qty: 1, shipBy: { username: 'admin1', logistics: { company: '顺丰速运', logisticsNo: 'SF1390000002101' } }, confirm: false },
  // 已完成：橘座大人买了北京站犬粮，已发货并确认收货
  { user: 'juzuo_daren', productId: 13, qty: 1, shipBy: { username: 'nuanzhua_bj', logistics: { company: '京东物流', logisticsNo: 'JDV0002319887' } }, confirm: true },
  // 已完成：蓉城猫姐买了驱虫药，已发货并确认收货
  { user: 'rongcheng_maojie', productId: 2, qty: 2, shipBy: { username: 'admin1', logistics: { company: '中通快递', logisticsNo: 'ZT752188400912' } }, confirm: true },
  // 待发货：布丁妈妈又加购 1 袋猫粮
  { user: 'buding_mama', productId: 11, qty: 1, shipBy: null, confirm: false },
]

const tokens = {}
async function tokenOf(username) {
  if (!tokens[username]) tokens[username] = await login(username)
  return tokens[username]
}

let created = 0
const existing = {}
for (const o of ORDERS) {
  const tk = await tokenOf(o.user)
  if (existing[o.user] === undefined) {
    const pg = await api('GET', '/api/mall/supplies/orders/mine', tk, null, { page: 1, size: 1 })
    existing[o.user] = pg.total || 0
  }
  if (existing[o.user] > 0) {
    console.log(`跳过 ${o.user}：已有 ${existing[o.user]} 笔用品订单`)
    continue
  }
  const a = ADDR[o.user]
  const order = await api('POST', `/api/mall/supplies/${o.productId}/orders`, tk, {
    quantity: o.qty, receiver: a.receiver, receiverPhone: a.phone, address: a.address,
  })
  let line = `下单 ${o.user} ${order.productName} ×${o.qty} ¥${order.amount} 单号=${order.orderNo}`
  if (o.shipBy) {
    const atk = await tokenOf(o.shipBy.username)
    await api('POST', `/admin/supply-orders/${order.id}/ship`, atk, o.shipBy.logistics)
    line += ` → 已发货(${o.shipBy.logistics.company} ${o.shipBy.logistics.logisticsNo})`
  }
  if (o.confirm) {
    await api('POST', `/api/mall/supplies/orders/${order.orderNo}/confirm`, tk)
    line += ' → 已确认收货'
  }
  console.log(line)
  existing[o.user] += 1
  created += 1
}
console.log(`完成：新建 ${created} 笔宠物用品订单`)
