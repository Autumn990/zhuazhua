/**
 * 给演示库造 4 条真实的送养申请：待审核 / 已通过（生成宠物档案）/ 已驳回 / 已撤回。
 * 全部走真实接口，顺便验证审核流程；重复运行会跳过已存在的同名申请。
 * 运行：node qa/demo_pet_submissions.mjs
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

const tokens = {}
async function tokenOf(username) {
  if (!tokens[username]) tokens[username] = await login(username)
  return tokens[username]
}

async function exists(username, name) {
  const list = await api('GET', '/api/pet-submissions/mine', await tokenOf(username), null, { page: 1, size: 50 })
  return (list.list || []).find((s) => s.name === name)
}

const SUBMISSIONS = [
  {
    user: 'xiaonuan', name: '奶糖', city: '武汉', species: '猫', breed: '布偶猫', gender: 2, ageMonth: 8, size: '中',
    vaccinated: 1, neutered: 0, dewormed: 1,
    health: '已驱虫、已完成两针疫苗，轻微应激但很快能适应新环境',
    personality: '温柔粘人、爱被摸头',
    story: '小区楼下捡到的布偶串串，原主人搬走后再没回来。在我家寄养了两周，和猫相处很好，因为家里已经有三只猫实在照顾不过来，希望给它找一个有耐心的新家。',
    images: ['/static/pet/naitang.jpg', '/static/pet/orange.jpg'],
    review: null, // 保持待审核
  },
  {
    user: 'buding_mama', name: '豆包', city: '上海', species: '狗', breed: '柯基', gender: 1, ageMonth: 14, size: '中',
    vaccinated: 1, neutered: 1, dewormed: 1,
    health: '体检查过一切正常，已绝育，性格稳定',
    personality: '活泼亲人、会握手',
    story: '朋友出国托付给我照顾，但家里老人对狗毛过敏，实在没办法长期养。豆包很聪明，会定点上厕所，希望能遇到真正爱它的家庭。',
    images: ['/static/pet/doubao.jpg'],
    review: { action: 'approve', admin: 'admin1' }, // 通过并归属 1 号站（上海阳光站）
  },
  {
    user: 'juzuo_daren', name: '芝麻', city: '北京', species: '猫', breed: '中华田园猫', gender: 2, ageMonth: 5, size: '小',
    vaccinated: 0, neutered: 0, dewormed: 1,
    health: '精神很好，已驱虫，疫苗待打',
    personality: '好奇活泼、爱玩逗猫棒',
    story: '公司楼下流浪猫生的小猫，已经断奶会用猫砂，想帮它找一个负责任的主人。',
    images: ['/static/pet/zhima.jpg'],
    review: { action: 'reject', admin: 'admin1', reason: '照片较模糊，请补充一张宠物正面清晰全身照，并说明是否已接种疫苗后再提交。' },
  },
  {
    user: 'rongcheng_maojie', name: '可乐', city: '成都', species: '狗', breed: '泰迪', gender: 1, ageMonth: 24, size: '小',
    vaccinated: 1, neutered: 0, dewormed: 1,
    health: '健康，已免疫',
    personality: '安静乖巧、不拆家',
    story: '邻居搬家无法带走，暂时寄养在我家，想先发个送养看看有没有合适的人。',
    images: ['/static/pet/kele.jpg'],
    review: { action: 'withdraw' },
  },
]

for (const s of SUBMISSIONS) {
  const token = await tokenOf(s.user)
  const old = await exists(s.user, s.name)
  if (old) {
    console.log(`skip ${s.user} / ${s.name}（已存在，状态 ${old.statusText}）`)
    continue
  }
  const payload = {
    city: s.city, name: s.name, species: s.species, breed: s.breed, gender: s.gender, ageMonth: s.ageMonth,
    size: s.size, vaccinated: s.vaccinated, neutered: s.neutered, dewormed: s.dewormed,
    health: s.health, personality: s.personality, story: s.story,
    images: s.images, cover: s.images[0] || '',
  }
  const id = await api('POST', '/api/pet-submissions', token, payload)
  let result = '待审核'
  if (s.review?.action === 'approve') {
    const adminToken = await tokenOf(s.review.admin)
    const shelters = await api('GET', '/api/shelters', null)
    const matched = shelters.find((sh) => (sh.address || '').includes(s.city.replace(/市$/, '')))
    const shelterId = matched?.id || shelters[0].id
    const petId = await api('POST', `/admin/pet-submissions/${id}/approve`, adminToken, { shelterId })
    result = `已通过 → 宠物 #${petId}（归属 ${matched?.name || shelterId}）`
  } else if (s.review?.action === 'reject') {
    const adminToken = await tokenOf(s.review.admin)
    await api('POST', `/admin/pet-submissions/${id}/reject`, adminToken, { reason: s.review.reason })
    result = '已驳回'
  } else if (s.review?.action === 'withdraw') {
    await api('POST', `/api/pet-submissions/${id}/withdraw`, token)
    result = '已撤回'
  }
  console.log(`created #${id} ${s.user} / ${s.name} -> ${result}`)
}

const adminToken = await tokenOf('admin1')
const pending = await api('GET', '/admin/pet-submissions/pending-count', adminToken)
const all = await api('GET', '/admin/pet-submissions', adminToken, null, { page: 1, size: 50 })
console.log(`done. 待审核 ${pending} 条；管理端列表共 ${all.total} 条：`, (all.list || []).map((x) => `${x.name}/${x.statusText}`).join(', '))
