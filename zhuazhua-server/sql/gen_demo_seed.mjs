// 生成「丰富演示数据」SQL：zhuazhua-server/sql/demo_seed.sql
// 使用方式（在 schema.sql + data.sql 之后执行）：
//   node zhuazhua-server/sql/gen_demo_seed.mjs
//   node zhuazhua-server/sql/apply_demo_seed.mjs   （导入 + 预热抢购活动 + 写 Redis 已购集合）
// 注意：demo_seed.sql 与 test_data.sql 的 ID 空间互不兼容，不要混用。
import fs from 'node:fs'

// ---------- 确定性随机 ----------
function mulberry32(a) {
  return function () {
    a |= 0; a = (a + 0x6D2B79F5) | 0
    let t = Math.imul(a ^ (a >>> 15), 1 | a)
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296
  }
}
const rnd = mulberry32(20261220)
const ri = (min, max) => min + Math.floor(rnd() * (max - min + 1))
const pick = (arr) => arr[Math.floor(rnd() * arr.length)]
const q = (s) => (s === null || s === undefined ? 'NULL' : "'" + String(s).replace(/\\/g, '\\\\').replace(/'/g, "''") + "'")
const num = (x) => (x === null || x === undefined ? 'NULL' : String(x))
const minsAgo = (m) => `DATE_SUB(NOW(), INTERVAL ${Math.max(1, Math.round(m))} MINUTE)`
const daysAgo = (d) => `DATE_SUB(NOW(), INTERVAL ${d} DAY)`
const daysAhead = (d) => `DATE_ADD(NOW(), INTERVAL ${d} DAY)`
const out = []
const w = (s) => out.push(s)

// ---------- 基础常量 ----------
const CITY_DISTRICTS = {
  上海: ['静安区江宁路', '徐汇区漕溪北路', '浦东新区张杨路', '长宁区中山公园附近'],
  北京: ['朝阳区望京街', '海淀区中关村大街', '东城区南锣鼓巷附近'],
  广州: ['天河区体育西路', '海珠区江南大道', '越秀区北京路附近'],
  深圳: ['南山区科技园路', '福田区福华路', '宝安区新安街道'],
  成都: ['武侯区人民南路', '锦江区春熙路', '成华区建设路'],
  杭州: ['西湖区文三路', '拱墅区莫干山路', '滨江区江南大道'],
  南京: ['鼓楼区中山北路', '玄武区珠江路'],
  苏州: ['姑苏区观前街', '工业园区星湖街'],
  武汉: ['洪山区珞喻路', '江汉区解放大道'],
  长沙: ['岳麓区麓山南路', '开福区芙蓉中路'],
  厦门: ['思明区中山路', '湖里区枋湖路'],
  青岛: ['市南区香港中路', '崂山区海尔路'],
  西安: ['雁塔区小寨东路', '碑林区南大街'],
  天津: ['和平区南京路', '南开区鞍山西道'],
  合肥: ['蜀山区长江西路', '包河区芜湖路'],
  重庆: ['渝中区解放碑', '江北区观音桥'],
}
const PET_IMGS = ['/static/pet/orange.jpg', '/static/pet/naitang.jpg', '/static/pet/doubao.jpg', '/static/pet/kele.jpg', '/static/pet/zhima.jpg', '/static/pet/xiaohei.jpg']
const PROD_IMGS = { 宠物粮: '/static/prod/food.jpg', 驱虫药: '/static/prod/deworm.jpg', 保暖窝: '/static/prod/bed.jpg', 其他: '/static/prod/litter.jpg' }
const AVATARS = ['/static/avatar/u3.png', '/static/avatar/u4.png', '/static/avatar/u5.png']

// ============================================================
// 1. 救助站（新增 5 个城市站）
// ============================================================
const shelters = [
  [3, '暖爪流浪动物救助中心', '北京', '北京市朝阳区望京街 18 号', '010-88886666', '09:00-18:00', '扎根北京十二年的民间救助团队，专注流浪猫狗绝育、医疗与领养，累计帮助 2000 多只毛孩子找到家。'],
  [4, '珠江伴侣动物救助站', '广州', '广州市海珠区江南大道中 66 号', '020-82223333', '09:30-18:30', '由一群广州本地宠物医生和志愿者发起，提供流浪动物医疗救助、行为评估与领养回访服务。'],
  [5, '蓉城小动物之家', '成都', '成都市武侯区人民南路四段 21 号', '028-85557777', '09:00-18:00', '成都本地公益救助站，倡导科学养宠与领养代替购买，每周举办公众开放日。'],
  [6, '西湖毛孩子救助站', '杭州', '杭州市西湖区文三路 108 号', '0571-87776666', '09:00-17:30', '西子湖畔的温暖驿站，主要收容流浪猫和老年犬，提供术后康复与长期照护。'],
  [7, '江城流浪动物救助中心', '武汉', '武汉市洪山区珞喻路 152 号', '027-87775555', '08:30-18:00', '武汉高校志愿者共同运营的救助站，持续开展校园流浪动物绝育与领养宣传。'],
]
w('-- ============================================================')
w('-- 爪爪星球 · 丰富演示数据（demo_seed.sql）')
w('-- 由 gen_demo_seed.mjs 生成，用于让系统呈现「正在真实使用」的内容生态')
w('-- 前置：schema.sql + data.sql；勿与 test_data.sql 混用')
w('-- ============================================================')
w('USE zhuazhua;')
w('SET NAMES utf8mb4;')
w('')

w('-- ---------- 1. 救助站（新增 5 个城市站，共 7 个；原有 1 阳光站 / 2 暖心站） ----------')
w('INSERT INTO shelter (id,name,logo,intro,address,phone,business_hours,cert_status,create_time) VALUES')
shelters.forEach(([id, name, city, addr, phone, hours, intro], i) => {
  w(`(${id}, ${q(name)}, '/static/logo/logo-web.png', ${q(intro)}, ${q(addr)}, ${q(phone)}, ${q(hours)}, 2, ${daysAgo(300 - i * 20)}),`)
})
w('(1, \'阳光流浪动物救助站\', \'/static/logo/logo-web.png\', \'专注流浪猫狗救助、医疗、康复与领养的公益救助站。\', \'上海市浦东新区阳光路88号\', \'02112345678\', \'09:00-18:00\', 2, DATE_SUB(NOW(), INTERVAL 420 DAY)),')
w('(2, \'暖心宠物之家\', \'/static/logo/logo-web.png\', \'上海市徐汇区的社区型救助站，接收周边社区流浪猫狗的临时安置与领养。\', \'上海市徐汇区暖心路6号\', \'02187654321\', \'10:00-17:00\', 2, DATE_SUB(NOW(), INTERVAL 260 DAY))\nON DUPLICATE KEY UPDATE logo=VALUES(logo), intro=VALUES(intro), cert_status=2;\n')

// ============================================================
// 2. 用户：5 个新站管理员 + 36 个普通用户
// ============================================================
const admins = [
  [6, 'nuanzhua_bj', '13800000006', '暖爪管理员', '/static/avatar/admin1.png', 0, '北京', '暖爪流浪动物救助中心', 3],
  [7, 'zhujiang_gz', '13800000007', '珠江站管理员', '/static/avatar/admin2.png', 2, '广州', '珠江伴侣动物救助站', 4],
  [8, 'rongcheng_cd', '13800000008', '蓉城站管理员', '/static/avatar/admin1.png', 0, '成都', '蓉城小动物之家', 5],
  [9, 'xihu_hz', '13800000009', '西湖站管理员', '/static/avatar/admin2.png', 2, '杭州', '西湖毛孩子救助站', 6],
  [10, 'jiangcheng_wh', '13800000010', '江城站管理员', '/static/avatar/admin1.png', 0, '武汉', '江城流浪动物救助中心', 7],
]
const regularUsers = [
  ['布丁妈妈', 'buding_mama', '上海', 2, '家有两只猫，周末常去救助站做义工'],
  ['阿柴不吃鱼', 'chai_not_fish', '上海', 1, '柴犬新手铲屎官，正在学习正向训练'],
  ['橘座大人', 'juzuo_daren', '北京', 1, '被一只橘猫收编的人类'],
  ['小鹿乱撞', 'xiaolu_luanzhuang', '北京', 2, '猫狗双全，业余喜欢给毛孩子拍照'],
  ['喵星观察员', 'meow_observer', '广州', 2, '记录小区流浪猫的日常'],
  ['早茶配猫', 'yumcha_cat', '广州', 2, '广州本地猫奴，周末在救助站做义工'],
  ['铲屎官小陈', 'chen_shovel', '深圳', 1, '程序员，家里有一只边境牧羊犬'],
  ['荔枝味的猫', 'lychee_cat', '深圳', 2, '喜欢给猫拍照，也喜欢研究猫饭'],
  ['蓉城猫姐', 'rongcheng_maojie', '成都', 2, '成都流浪猫 TNR 志愿者'],
  ['火锅底料', 'hotpot_dog', '成都', 1, '两只狗一只猫的大家庭'],
  ['西湖边遛狗', 'xihu_dogwalk', '杭州', 2, '每天傍晚在西湖边遛狗'],
  ['龙井加奶', 'longjing_milk', '杭州', 2, '养了三只猫的茶艺师'],
  ['金陵猫奴', 'jinling_cat', '南京', 2, '南京猫友会成员，热心公益'],
  ['鸭血粉丝喵', 'yaxue_meow', '南京', 1, '爱猫也爱美食'],
  ['江城铲屎官', 'jiangcheng_shovel', '武汉', 1, '武汉人，养狗六年'],
  ['热干面不加葱', 'reganmian_cat', '武汉', 2, '家里有一只美短和一只布偶'],
  ['苏州小笼包', 'suzhou_xiaolong', '苏州', 2, '苏州领养日志愿者'],
  ['梧桐雨', 'wutong_yu', '南京', 1, '刚领养了一只狸花猫'],
  ['长沙臭豆腐', 'cs_choudoufu', '长沙', 2, '长沙的猫狗双全家庭'],
  ['厦门海风', 'xiamen_haifeng', '厦门', 1, '海边遛狗爱好者'],
  ['青岛啤酒花', 'qd_pijiu', '青岛', 1, '养了一只金毛和一只比熊'],
  ['西安肉夹馍', 'xa_roujiamo', '西安', 2, '救助站常驻志愿者'],
  ['天津煎饼果子', 'tj_jianbing', '天津', 1, '新手猫爸，持续学习中'],
  ['合肥小核桃', 'hefei_walnut', '合肥', 2, '家里三只猫，都是领养的'],
  ['重庆小面', 'cq_xiaomian', '重庆', 2, '重庆妹子，爱猫也爱火锅'],
  ['深圳湾的猫', 'sz_baycat', '深圳', 2, '每天喂流浪猫的打工人'],
  ['杭州小笼少女', 'hz_xiaolong', '杭州', 2, '喜欢一切小动物'],
  ['北京胡同串子', 'bj_hutong', '北京', 1, '胡同里长大的养狗人'],
  ['雨花石', 'yuhua_stone', '南京', 1, '两只柯基的爸爸'],
  ['苏州评弹猫', 'suzhou_pingtan', '苏州', 2, '爱听评弹也爱撸猫'],
  ['江滩夜跑客', 'wh_jiangtan', '武汉', 1, '江滩夜跑顺便喂猫'],
  ['广州凉茶铺', 'gz_liangcha', '广州', 2, '用领养代替购买的践行者'],
  ['成都盖碗茶', 'cd_gaiwancha', '成都', 2, '盖碗茶配猫，巴适得很'],
  ['断桥残雪', 'hz_duanqiao', '杭州', 1, '雪天捡到过一只小猫'],
  ['北京烤鸭卷', 'bj_kaoya', '北京', 2, '家里有只话痨橘猫'],
  ['上海弄堂猫', 'sh_nongtang', '上海', 2, '弄堂里的猫都认识我'],
]
const users = []
admins.forEach((a) => users.push({ id: a[0], username: a[1], phone: a[2], nickname: a[3], avatar: a[4], gender: a[5], city: a[6], bio: a[7], role: 'SHELTER_ADMIN', shelterId: a[8], points: 0, createdDaysAgo: 200 }))
regularUsers.forEach((u, i) => {
  users.push({ id: 21 + i, username: u[1], phone: '139000000' + String(21 + i), nickname: u[0], avatar: AVATARS[i % 3], gender: u[3], city: u[2], bio: u[4], role: 'USER', shelterId: null, points: 10 + ((21 + i) * 7) % 190, createdDaysAgo: 40 + ((21 + i) * 13) % 420 })
})
const userById = new Map(users.map((u) => [u.id, u]))
// data.sql 中的 3 位基础演示用户（评论/点赞/消息昵称需要）
;[[3, '爪爪小暖', '上海', '13800000003'], [4, '铲屎官阿杰', '上海', '13800000004'], [5, '小米粒', '北京', '13800000005']].forEach(([id, nickname, city, phone]) => userById.set(id, { id, nickname, city, phone, role: 'USER' }))

w('-- ---------- 2. 用户：新增 5 个救助站管理员（6-10）+ 36 个普通用户（21-56） ----------')
w('-- 历史演示账号未存密码哈希，首次登录时默认密码 123456 会自动补写哈希')
w('INSERT INTO `user` (id,username,phone,nickname,avatar,gender,city,bio,role,shelter_id,points,status,create_time) VALUES')
users.forEach((u, idx) => {
  w(`(${u.id}, ${q(u.username)}, ${q(u.phone)}, ${q(u.nickname)}, ${q(u.avatar)}, ${u.gender}, ${q(u.city)}, ${q(u.bio)}, ${q(u.role)}, ${num(u.shelterId)}, ${u.points}, 1, ${daysAgo(u.createdDaysAgo)}),`)
})
// 修正末尾逗号
out[out.length - 1] = out[out.length - 1].replace(/,$/, '')
w('ON DUPLICATE KEY UPDATE nickname=VALUES(nickname);\n')

// ============================================================
// 3. 领养须知（阳光站升级 v2，新站各 v1）
// ============================================================
const noticeV2 = `1. 领养人需年满 20 周岁，有稳定收入与固定住所，租房需取得房东或同住人同意。
2. 承诺不遗弃、不转赠、不买卖，对动物终身负责。
3. 按时免疫、驱虫、绝育，定期回访（领养后 1 个月、3 个月、半年）。
4. 提交申请后 3 个工作日内完成初审，审核通过后需到站办理交接。
5. 如因特殊原因无法继续饲养，请联系救助站送回，不得自行处理。`
const noticeTpl = (name) => `欢迎申请领养「${name}」的毛孩子：
1. 申请人需年满 20 周岁，具备稳定收入和固定居住环境。
2. 全家人需知情并同意领养，租房需获得房东许可。
3. 承诺科学喂养、按时免疫驱虫、适龄绝育，接受救助站回访。
4. 审核通过后请于 3 日内到站办理领养手续，签署领养协议。
5. 领养不是一时兴起，而是十几年的陪伴与责任，请慎重考虑。`
w('-- ---------- 3. 领养须知：阳光站发布 v2（v1 转为历史），新站各发布 v1 ----------')
w(`UPDATE adoption_notice SET status=2 WHERE shelter_id=1 AND version_no=1;`)
w('INSERT INTO adoption_notice (id,shelter_id,version_no,content,status,publish_time,create_time) VALUES')
w(`(3, 1, 2, ${q(noticeV2)}, 1, ${daysAgo(6)}, ${daysAgo(6)}),`)
shelters.forEach(([id, name], i) => {
  w(`(${4 + i}, ${id}, 1, ${q(noticeTpl(name))}, 1, ${daysAgo(30 - i * 3)}, ${daysAgo(30 - i * 3)}),`)
})
out[out.length - 1] = out[out.length - 1].replace(/,$/, '')
w(';\n')

// ============================================================
// 4. 宠物（11-48，共 38 只）；状态由领养申请联动
// ============================================================
const petNames = ['奶盖', '年糕', '煤球', '花卷', '元宝', '汤圆', '雪球', '豆奶', '布丁', '泡芙', '糯米', '白桃', '乌龙', '芝士', '芒果', '七喜', '旺仔', '栗子', '核桃', '小满', '阿黄', '灰灰', '团团', '球球', '可可', '绿豆', '芋圆', '麻薯', '大福', '小咪', '山药', '柿子', '柚子', '山楂', '小葵', '阿福', '豆芽', '麦芽']
const petTypes = [
  ['猫', '中华田园猫'], ['猫', '英短蓝猫'], ['猫', '奶牛猫'], ['猫', '狸花猫'], ['猫', '三花猫'], ['狗', '柯基'], ['猫', '布偶猫'], ['狗', '比熊'],
  ['猫', '美国短毛猫'], ['猫', '金吉拉'], ['狗', '泰迪'], ['猫', '橘猫'], ['狗', '边境牧羊犬'], ['猫', '暹罗猫'], ['狗', '金毛寻回犬'], ['猫', '中华田园猫'],
  ['狗', '柴犬'], ['猫', '英短银渐层'], ['狗', '哈士奇'], ['猫', '狸花猫'], ['狗', '中华田园犬'], ['猫', '蓝白英短'], ['狗', '博美'], ['猫', '奶牛猫'],
  ['猫', '布偶猫'], ['猫', '中华田园猫'], ['猫', '三花猫'], ['猫', '美短加白'], ['狗', '拉布拉多'], ['狗', '腊肠'], ['其他', '垂耳兔'], ['猫', '狸花猫'],
  ['猫', '金吉拉'], ['猫', '中华田园猫'], ['狗', '萨摩耶'], ['猫', '英短蓝猫'], ['猫', '布偶猫'], ['其他', '龙猫'],
]
const petAges = [8, 14, 6, 20, 10, 18, 16, 7, 12, 24, 9, 15, 22, 11, 36, 5, 13, 8, 28, 4, 30, 10, 18, 14, 9, 6, 20, 16, 26, 9, 10, 7, 12, 15, 8, 18, 20, 14]
const petGenders = [1, 2, 1, 2, 2, 1, 2, 1, 1, 2, 2, 1, 1, 2, 1, 2, 1, 1, 2, 1, 2, 2, 1, 1, 2, 1, 2, 2, 1, 1, 2, 1, 2, 2, 1, 2, 1, 2]
const healthPool = ['健康状况良好，已完成基础免疫', '体检各项指标正常，精神食欲都很好', '已绝育，术后恢复良好', '轻微猫鼻支，已治疗，恢复良好', '轻微皮肤病，正在恢复中，已按时用药', '有点挑食，需要耐心喂养']
const personalityPool = ['亲人粘人，喜欢被摸头', '安静慢热，熟了之后很黏人', '活泼好动，精力旺盛', '温顺听话，生活习惯很好', '胆子小但好奇心重', '聪明机灵，学东西很快', '喜欢晒太阳，脾气很好', '爱撒娇，会主动求摸摸']
const shelterPetRanges = [[1, 11, 14], [2, 15, 16], [3, 17, 23], [4, 24, 29], [5, 30, 36], [6, 37, 42], [7, 43, 48]]
const petShelter = (id) => shelterPetRanges.find(([, a, b]) => id >= a && id <= b)[0]
const petStatusOverride = { 12: 2, 13: 2, 19: 2, 25: 2, 31: 2, 14: 1, 38: 1, 44: 1, 11: 1, 15: 1, 18: 1, 26: 1, 33: 1, 48: 3 }
const rescueSpots = ['浦东新区的一个小区车棚', '徐汇区的一处老弄堂', '朝阳区望京附近的公园', '海珠区江边的一座天桥下', '武侯区某小区的地下室', '西湖区的小区绿化带', '洪山区一所高校的围墙边']
const pets = []
for (let i = 0; i < 38; i++) {
  const id = 11 + i
  const [species, breed] = petTypes[i]
  const age = petAges[i]
  const size = species === '其他' ? '小' : species === '猫' ? (age <= 12 ? '小' : '中') : (age <= 12 ? '中' : '大')
  const vaccinated = age >= 8 ? 1 : 0
  const neutered = age >= 12 && i % 4 !== 3 ? 1 : 0
  const cover = PET_IMGS[(i * 5) % 6]
  let imgs = [cover]
  if (i % 5 === 0) imgs = [cover, PET_IMGS[(i + 2) % 6], PET_IMGS[(i + 4) % 6]]
  else if (i % 3 === 0) imgs = [cover, PET_IMGS[(i + 1) % 6]]
  const shelterId = petShelter(id)
  const city = shelterId === 1 || shelterId === 2 ? '上海' : shelters.find((s) => s[0] === shelterId)[2]
  const spot = rescueSpots[shelterId === 2 ? 0 : shelterId - 1]
  const story = `${petNames[i]}是大约 ${Math.max(1, Math.round(age / 2))} 个月前在${city}${spot.replace(/^.*?(区|附近).*$/, (m) => m)}被志愿者发现的。刚来时它又瘦又怕生，在救助站经过细心照料和${vaccinated ? '疫苗接种、' : ''}${neutered ? '绝育手术，' : ''}身体已经恢复得很好。现在的它${pick(personalityPool.slice(0, 4))}，期待一个愿意陪它走完十几年的家。`
  pets.push({ id, shelterId, name: petNames[i], species, breed, gender: petGenders[i], age, size, vaccinated, neutered, dewormed: 1, health: healthPool[i % healthPool.length], personality: personalityPool[(i * 3) % personalityPool.length], story, cover, imgs, status: petStatusOverride[id] ?? 0, createdDays: 2 + Math.round((i * 1.7) % 55) })
}
w('-- ---------- 4. 宠物档案：新增 38 只（11-48），分布于 7 个救助站；含待领养/审核中/已领养/已下架 ----------')
w('INSERT INTO pet (id,shelter_id,name,species,breed,gender,age_month,size,vaccinated,neutered,dewormed,health,personality,story,cover,images_json,status,create_time) VALUES')
pets.forEach((p, i) => {
  w(`(${p.id}, ${p.shelterId}, ${q(p.name)}, ${q(p.species)}, ${q(p.breed)}, ${p.gender}, ${p.age}, ${q(p.size)}, ${p.vaccinated}, ${p.neutered}, ${p.dewormed}, ${q(p.health)}, ${q(p.personality)}, ${q(p.story)}, ${q(p.cover)}, ${q(JSON.stringify(p.imgs))}, ${p.status}, ${daysAgo(p.createdDays)}),`)
})
out[out.length - 1] = out[out.length - 1].replace(/,$/, '')
w(';\n')

// ============================================================
// 5. 领养申请（1-12）+ 时间线
// ============================================================
const shelterAdmin = { 1: 1, 2: 2, 3: 6, 4: 7, 5: 8, 6: 9, 7: 10 }
const applications = [
  { id: 1, petId: 13, userId: 21, status: 1, daysAgo: 12, realName: '张若溪', job: '设计师', housing: '整租一居室', exp: 1, reason: '家里已经有一只领养的英短，希望再给年糕一个伴，猫砂盆和独立房间都已经准备好。' },
  { id: 2, petId: 19, userId: 22, status: 1, daysAgo: 10, realName: '陈嘉树', job: '产品经理', housing: '自有住房', exp: 1, reason: '有稳定住所和收入，全家人一致同意领养，愿意配合救助站定期回访。' },
  { id: 3, petId: 31, userId: 25, status: 1, daysAgo: 9, realName: '周雨桐', job: '宠物美容师', housing: '整租两居室', exp: 1, reason: '从事宠物行业，有丰富的护理经验，想给球球一个长期稳定的家。' },
  { id: 4, petId: 14, userId: 24, status: 0, daysAgo: 3, realName: '林知夏', job: '插画师', housing: '整租一居室', exp: 1, reason: '在家办公时间自由，可以随时陪伴，家里已经封窗并准备好猫爬架。' },
  { id: 5, petId: 38, userId: 28, status: 0, daysAgo: 1, realName: '苏念', job: '运营专员', housing: '合租两居室', exp: 0, reason: '一直想领养一只猫，室友也非常喜欢小动物并且支持我领养。' },
  { id: 6, petId: 44, userId: 30, status: 0, daysAgo: 1, realName: '何川', job: '工程师', housing: '自有住房', exp: 1, reason: '家里有多年养狗经验，院子宽敞，希望能领养麦芽陪家里的老狗作伴。' },
  { id: 7, petId: 16, userId: 31, status: 2, daysAgo: 15, realName: '顾清和', job: '教师', housing: '合租两居室', exp: 0, reason: '很喜欢小狗，希望给它一个温暖的家。', reject: '目前合租环境暂不适合养宠，建议更换稳定住所后再申请。' },
  { id: 8, petId: 27, userId: 32, status: 2, daysAgo: 12, realName: '宋知微', job: '医生', housing: '自有住房', exp: 1, reason: '工作稳定，家里人都喜欢猫，想领养一只性格温顺的猫咪。', reject: '家中已有三只猫，经评估领养承载力有限，感谢理解。' },
  { id: 9, petId: 34, userId: 33, status: 3, daysAgo: 8, realName: '唐可', job: '自由职业', housing: '与父母同住', exp: 1, reason: '看到柚子觉得很投缘，想申请领养。' },
  { id: 10, petId: 46, userId: 34, status: 3, daysAgo: 6, realName: '许愿', job: '行政专员', housing: '整租一居室', exp: 0, reason: '一直想养一只狗狗，觉得它很乖。' },
  { id: 11, petId: 12, userId: 27, status: 1, daysAgo: 11, realName: '沈亦凡', job: '摄影师', housing: '整租两居室', exp: 1, reason: '家里有一只边牧，作息规律，希望能再领养一只猫咪一起长大。' },
  { id: 12, petId: 25, userId: 29, status: 1, daysAgo: 8, realName: '赵欣然', job: '会计', housing: '自有住房', exp: 1, reason: '从小和猫一起长大，现在有独立住房，想把这份陪伴延续下去。' },
  { id: 13, petId: 11, userId: 3, status: 0, daysAgo: 2, realName: '苏小暖', job: '新媒体编辑', housing: '整租一居室', exp: 0, reason: '关注奶盖很久了，家里已经封窗并准备好猫砂盆，希望能接它回家。' },
  { id: 14, petId: 15, userId: 40, status: 0, daysAgo: 2, realName: '林海风', job: '外贸业务员', housing: '整租两居室', exp: 1, reason: '有养猫经验，工作时间灵活，想给雪球一个安静稳定的家。' },
  { id: 15, petId: 18, userId: 35, status: 0, daysAgo: 3, realName: '周江城', job: '建筑设计师', housing: '自有住房', exp: 1, reason: '家里养过一只金毛，了解科学养宠，希望领养栗子作伴。' },
  { id: 16, petId: 26, userId: 38, status: 0, daysAgo: 1, realName: '吴桐', job: '小学老师', housing: '与父母同住', exp: 0, reason: '全家都很喜欢小动物，父母也愿意帮忙照顾，居住环境有封窗。' },
  { id: 17, petId: 33, userId: 39, status: 0, daysAgo: 1, realName: '唐小柚', job: '护士', housing: '整租一居室', exp: 1, reason: '作息规律，有养猫经验，很希望能给柚子一个温暖的家。' },
]
const appPet = (petId) => pets.find((p) => p.id === petId)
w('-- ---------- 5. 领养申请与时间线：通过 5 / 待审核 3 / 驳回 2 / 已取消 2 ----------')
w('INSERT INTO adoption_application (id,app_no,pet_id,shelter_id,user_id,real_name,phone,city,occupation,housing,has_experience,family_agree,reason,status,reject_reason,reviewer_id,review_time,create_time,update_time) VALUES')
const timelines = []
const appCreatedMins = new Map()
applications.forEach((a) => {
  const pet = appPet(a.petId)
  const shelterId = pet.shelterId
  const u = userById.get(a.userId)
  const createdM = a.daysAgo * 1440 + 180
  appCreatedMins.set(a.id, createdM)
  const appNo = 'LY' + String(new Date(Date.now() - createdM * 60000).toISOString().slice(0, 10)).replace(/-/g, '') + String(a.id).padStart(3, '0')
  a.appNo = appNo
  a.shelterId = shelterId
  let reviewM = 'NULL'
  let reviewer = 'NULL'
  let rejectReason = 'NULL'
  let updateM = createdM - 20
  if (a.status === 1) {
    reviewer = shelterAdmin[shelterId]
    reviewM = minsAgo(createdM - 1440 * 1.5)
    updateM = createdM - 1440 * 1.5
  } else if (a.status === 2) {
    reviewer = shelterAdmin[shelterId]
    rejectReason = q(a.reject)
    reviewM = minsAgo(createdM - 1000)
    updateM = createdM - 1000
  } else if (a.status === 3) {
    updateM = createdM - 600
  }
  w(`(${a.id}, ${q(appNo)}, ${a.petId}, ${shelterId}, ${a.userId}, ${q(a.realName)}, ${q(u.phone)}, ${q(u.city)}, ${q(a.job)}, ${q(a.housing)}, ${a.exp}, 1, ${q(a.reason)}, ${a.status}, ${rejectReason}, ${reviewer}, ${reviewM === 'NULL' ? 'NULL' : minsAgo(createdM - (a.status === 1 ? 1440 * 1.5 : 1000))}, ${minsAgo(createdM)}, ${minsAgo(updateM)}),`)
  // timeline
  timelines.push([a.id, '提交申请', '申请已提交，等待救助站初审', createdM, a])
  timelines.push([a.id, '救助站审核中', '救助站已收到申请，正在进行条件评估', createdM - 15, a])
  if (a.status === 1) timelines.push([a.id, '审核通过', '审核通过，请按约定时间到站办理领养手续', createdM - 1440 * 1.5, a])
  else if (a.status === 2) timelines.push([a.id, '审核驳回', a.reject, createdM - 1000, a])
  else if (a.status === 3) timelines.push([a.id, '用户取消申请', '用户主动撤回领养申请', createdM - 600, a])
})
out[out.length - 1] = out[out.length - 1].replace(/,$/, '')
w(';\n')
timelines.sort((x, y) => y[3] - x[3]) // minuteAgo 越大越早：按时间正序，id 自然递增
w('INSERT INTO application_timeline (application_id,node,remark,create_time) VALUES')
timelines.forEach((t, idx) => {
  w(`(${t[0]}, ${q(t[1])}, ${q(t[2])}, ${minsAgo(t[3])})${idx === timelines.length - 1 ? ';' : ','}`)
})
w('')

// ============================================================
// 6. 公益商品（11-28）
// ============================================================
const products = [
  [11, 1, '公益猫粮 5kg', '宠物粮', 39.9, '精选鸡肉配方成猫粮，5kg 家庭装。每售出一袋，将向救助站捐赠 2 天的口粮。'],
  [12, 1, '加厚保暖猫窝', '保暖窝', 49.9, '半封闭式加厚长毛绒猫窝，可拆洗，适合秋冬季节使用。'],
  [13, 3, '暖爪公益犬粮 5kg', '宠物粮', 45.0, '中大型犬全价成犬粮，添加鱼油与卵磷脂，呵护毛发与关节。'],
  [14, 3, '体外驱虫滴剂（3 支装）', '驱虫药', 25.0, '适用于 8 周龄以上猫咪与狗狗的体外驱虫，滴于颈后皮肤。'],
  [15, 3, '秋冬加厚狗窝', '保暖窝', 59.0, '加厚羊羔绒内胆，底部防潮防滑，可整窝机洗，适合 20 斤以内犬只。'],
  [16, 4, '珠江公益猫粮 2kg', '宠物粮', 32.0, '低敏鸭肉配方，添加益生元，适合肠胃敏感的猫咪。'],
  [17, 4, '幼猫羊奶粉 300g', '其他', 28.0, '接近母乳配方的幼猫羊奶粉，含 DHA 与牛磺酸，适合 0-3 月龄幼猫。'],
  [18, 4, '半封闭猫砂盆', '其他', 19.9, '加高围边防带砂，附赠猫砂铲，适合 5kg 以内猫咪。'],
  [19, 5, '蓉城公益犬粮 3kg', '宠物粮', 35.0, '鲜肉无谷犬粮，小颗粒设计，适合中小型犬及老年犬。'],
  [20, 5, '体内驱虫片（4 片装）', '驱虫药', 22.0, '广谱体内驱虫，按体重给药，请遵医嘱使用。'],
  [21, 5, '宠物加绒保暖毯', '保暖窝', 26.0, '双面加绒，柔软亲肤，可机洗，猫狗通用。'],
  [22, 6, '西湖公益猫粮 2kg', '宠物粮', 30.0, '三文鱼配方全期猫粮，富含 Omega-3，亮毛护肤。'],
  [23, 6, '宠物洁耳液 120ml', '其他', 18.0, '温和清洁耳道，抑制细菌滋生，适合日常护理。'],
  [24, 6, '加厚棉垫（L 码）', '保暖窝', 36.0, '高密度回弹棉，防潮隔凉，可作窝垫也可铺在笼底。'],
  [25, 7, '江城公益犬粮 5kg', '宠物粮', 42.0, '鸡肉牛肉双拼全价犬粮，适合中大型犬日常喂养。'],
  [26, 7, '宠物驱虫喷雾 200ml', '驱虫药', 24.0, '植物精油配方，外出前后喷洒于毛发，避免直接喷脸。'],
  [27, 7, '冬季防风宠物窝', '保暖窝', 68.0, '防风帐式设计，加厚保暖内垫，户外与阳台均可使用。'],
  [28, 2, '暖心猫条（30 支装）', '其他', 15.0, '金枪鱼味猫条，补充水分与营养，适合作为互动奖励。'],
]
w('-- ---------- 6. 公益商品：新增 18 个（11-28，含 1 个已下架商品 18） ----------')
w('INSERT INTO mall_product (id,shelter_id,name,category,price,cover,detail,status,create_time) VALUES')
products.forEach((p, idx) => {
  const [id, s, name, cat, price, detail] = p
  const status = id === 18 ? 0 : 1
  w(`(${id}, ${s}, ${q(name)}, ${q(cat)}, ${price.toFixed(2)}, ${q(PROD_IMGS[cat])}, ${q(detail)}, ${status}, ${daysAgo(20 + idx * 2)}),`)
})
out[out.length - 1] = out[out.length - 1].replace(/,$/, '')
w(';\n')

// ============================================================
// 7. 抢购活动（11-24）：7 个进行中 + 4 个即将开始 + 2 个已结束 + 1 个未发布
// ============================================================
const activities = [
  { id: 11, s: 1, p: 11, title: '公益猫粮 5kg 限时 0 元抢', price: 0, total: 120, stock: 86, start: -3, end: 12, status: 1 },
  { id: 12, s: 3, p: 13, title: '暖爪犬粮公益补贴', price: 9.9, total: 80, stock: 52, start: -3, end: 10, status: 1 },
  { id: 13, s: 4, p: 16, title: '珠江猫粮 0 元公益场', price: 0, total: 60, stock: 41, start: -3, end: 9, status: 1 },
  { id: 14, s: 5, p: 19, title: '蓉城犬粮公益抢购', price: 0, total: 100, stock: 73, start: -3, end: 15, status: 1 },
  { id: 15, s: 6, p: 22, title: '西湖猫粮补贴专场', price: 5.0, total: 50, stock: 29, start: -3, end: 8, status: 1 },
  { id: 16, s: 7, p: 25, title: '江城犬粮限时公益抢', price: 0, total: 90, stock: 64, start: -3, end: 11, status: 1 },
  { id: 17, s: 2, p: 28, title: '暖心猫条福利场', price: 0, total: 40, stock: 40, start: -3, end: 6, status: 1 },
  { id: 18, s: 1, p: 12, title: '加厚保暖猫窝暖冬抢', price: 19.9, total: 30, stock: 30, start: 1, end: 8, status: 1 },
  { id: 19, s: 3, p: 15, title: '秋冬加厚狗窝限量抢', price: 29.9, total: 25, stock: 25, start: 2, end: 9, status: 1 },
  { id: 20, s: 4, p: 17, title: '幼猫羊奶粉公益补贴', price: 9.9, total: 45, stock: 45, start: 1, end: 7, status: 1 },
  { id: 21, s: 5, p: 21, title: '宠物加绒保暖毯限时抢', price: 9.9, total: 60, stock: 60, start: 3, end: 10, status: 1 },
  { id: 22, s: 1, p: 11, title: '公益猫粮春季专场（已结束）', price: 0, total: 100, stock: 0, start: -40, end: -20, status: 2 },
  { id: 23, s: 3, p: 14, title: '体外驱虫公益专场（已结束）', price: 0, total: 50, stock: 2, start: -30, end: -15, status: 2 },
  { id: 24, s: 6, p: 24, title: '加厚棉垫活动（筹备中）', price: 0, total: 30, stock: 30, start: 5, end: 12, status: 0 },
]
w('-- ---------- 7. 抢购活动：新增 14 个（11-24），7 个进行中、4 个即将开始、2 个已结束、1 个未发布（草稿） ----------')
w('INSERT INTO flash_activity (id,shelter_id,product_id,title,flash_price,total_stock,stock,limit_per_user,start_time,end_time,status,warmed_up,create_time) VALUES')
activities.forEach((a, idx) => {
  const start = a.start < 0 ? daysAgo(-a.start) : daysAhead(a.start)
  const end = a.end < 0 ? daysAgo(-a.end) : daysAhead(a.end)
  w(`(${a.id}, ${a.s}, ${a.p}, ${q(a.title)}, ${a.price.toFixed(2)}, ${a.total}, ${a.stock}, 1, ${start}, ${end}, ${a.status}, 0, ${daysAgo(35 - idx)}),`)
})
out[out.length - 1] = out[out.length - 1].replace(/,$/, '')
w(';\n')

// ============================================================
// 8. 订单（21 单：待发货 / 已发货 / 已完成 / 失败）
// ============================================================
const realNames = ['林小满', '周阿哲', '陈果果', '王思远', '李雨桐', '张一鸣', '刘子涵', '赵欣然', '孙浩然', '吴梦琪', '郑博文', '冯诗雨', '陈嘉豪', '褚晓彤', '卫子轩', '蒋雅静', '沈亦凡', '韩雨薇', '杨启明', '朱可欣', '秦朗', '尤佳', '许愿', '何苗', '吕程', '施雨', '张帆', '孔明', '曹颖', '严冬']
const orderSpecs = [
  [11, 21, 1, 0.4], [11, 23, 2, 1.2], [11, 24, 3, 1.5],
  [12, 22, 1, 0.6], [12, 26, 2, 1.1],
  [13, 25, 2, 2.0], [13, 27, 3, 2.4],
  [14, 28, 1, 0.8], [14, 29, 3, 1.3],
  [15, 30, 1, 1.0], [15, 31, 2, 1.6],
  [16, 32, 1, 0.5], [16, 33, 3, 1.9],
  [17, 34, 2, 0.9], [17, 35, 1, 0.3],
  [22, 36, 3, 22.0], [22, 37, 3, 21.0],
  [23, 38, 3, 17.0], [23, 39, 4, 16.0], [23, 40, 3, 15.5], [11, 42, 3, 1.8],
]
const companies = ['顺丰速运', '中通快递', '圆通速递', '京东物流']
const orders = []
orderSpecs.forEach((spec, idx) => {
  const [actId, userId, status, dAgo] = spec
  const act = activities.find((a) => a.id === actId)
  const u = userById.get(userId)
  const createM = Math.round(dAgo * 1440)
  const dt = new Date(Date.now() - createM * 60000)
  const ymd = `${dt.getFullYear()}${String(dt.getMonth() + 1).padStart(2, '0')}${String(dt.getDate()).padStart(2, '0')}`
  const orderNo = ymd + '0000000' + String(1001 + idx)
  const receiver = realNames[(userId + idx) % realNames.length]
  const phone = u.phone
  const districts = CITY_DISTRICTS[u.city] || ['中心城区']
  const address = `${u.city}市${districts[(idx + userId) % districts.length]}${10 + (idx % 80)}号${idx % 3 === 0 ? '2单元' : ''}${3 + (idx % 12)}0${1 + (idx % 8)}室`
  const logisticsCompany = status === 2 || status === 3 ? companies[idx % 4] : null
  const logisticsNo = logisticsCompany ? logisticsCompany.slice(0, 2) + String(202612200000 + idx * 137) : null
  const shipM = status === 2 || status === 3 ? createM - Math.min(240, Math.round(createM * 0.3)) : null
  const updateM = status === 3 ? Math.max(5, createM - 1440) : status === 2 ? Math.max(5, createM - 360) : createM
  orders.push({ orderNo, actId, productId: act.p, shelterId: act.s, userId, amount: act.price, status, failReason: status === 4 ? '库存不足，已自动回滚并退款' : null, receiver, phone, address, logisticsCompany, logisticsNo, createM, shipM, updateM })
})
w('-- ---------- 8. 公益订单：21 单（待发货 6 / 已发货 5 / 已完成 9 / 失败 1），时间分布近 22 天 ----------')
w('INSERT INTO mall_order (order_no,activity_id,product_id,shelter_id,user_id,amount,status,fail_reason,receiver,receiver_phone,address,logistics_company,logistics_no,ship_time,create_time,update_time) VALUES')
orders.forEach((o, idx) => {
  w(`(${o.orderNo}, ${o.actId}, ${o.productId}, ${o.shelterId}, ${o.userId}, ${o.amount.toFixed(2)}, ${o.status}, ${q(o.failReason)}, ${q(o.receiver)}, ${q(o.phone)}, ${q(o.address)}, ${q(o.logisticsCompany)}, ${q(o.logisticsNo)}, ${o.shipM === null ? 'NULL' : minsAgo(o.shipM)}, ${minsAgo(o.createM)}, ${minsAgo(o.updateM)})${idx === orders.length - 1 ? ';' : ','}`)
})
w('')

// ============================================================
// 9. 社区动态（11-63：50 条正常 + 2 条已下架 + 1 条被举报但保留）
// ============================================================
const postContents = [
  '今天去阳光救助站做义工，给几只猫咪换了新垫子，顺便拍了些照片，它们状态都很好。',
  '领养团子满一个月啦，从最开始躲在沙发底下，到现在每天蹲在门口等我下班，真的很治愈。',
  '新手养猫必看：猫砂盆最好放在安静通风的角落，远离食盆和水碗，清理频率至少一天一次。',
  '周末带橘子去体检，医生说各项指标都很正常，就是有点偏胖，要开始控制零食了。',
  '公司楼下那只橘猫今天终于肯让我摸头了，坚持投喂三个月，值了！',
  '求助：小区里有只怀孕的流浪猫，看着快生了，有没有附近的朋友能一起帮忙安置？',
  '这周末在人民公园有领养宣传日活动，现场可以了解领养流程，欢迎附近的朋友来玩。',
  '分享一下自制猫饭的心得：鸡胸肉加南瓜蒸熟打碎，少量多餐，记得不要放盐和葱。',
  '家里的边牧今天学会了新的握手动作，奖励了一块冻干，开心得原地转圈。',
  '刚给奶盖洗完澡，吹干之后蓬松得像一颗大棉花糖，忍不住拍了好多张。',
  '救助站最近收到一批公益狗粮，已经在商城上架，大家可以在活动里参与公益抢购。',
  '养狗第三年，最大的感受是：规律遛狗比什么训练都重要，狗狗的情绪会稳定很多。',
  '奶糖今天第一次主动跳上我的腿睡觉，感觉被完全信任了，好感动。',
  '记录一下给毛孩子换粮的过程：七天渐进换粮法真的有用，没有出现软便。',
  '北京降温了，给楼下的流浪猫做了两个防风猫窝，希望它们能暖暖地过冬。',
  '今天带可乐去江边散步，遇到好多同样遛狗的朋友，大家交流了不少经验。',
  '提醒大家：冬天开车前先敲敲引擎盖，小动物可能会躲在里面取暖。',
  '社区里的流浪猫都做过绝育了，最近明显感觉数量稳定了，TNR 真的有意义。',
  '家里的三花今天特别黏人，一直在我键盘上踩来踩去，工作完全进行不下去哈哈。',
  '求助：狗狗最近掉毛特别严重，换了粮也没什么改善，有经验的朋友可以支支招吗？',
  '洗护小技巧：给猫咪剪指甲前先让它闻一闻指甲剪，情绪会稳定很多。',
  '今天收到领养回访电话，救助站的老师还仔细问了团子的饮食情况，很负责任。',
  '成都的猫友们看过来，周末在救助站有志愿者招募，主要帮忙打扫和拍照记录。',
  '我家狗子第一次见到雪，兴奋得在院子里跑了十几圈，像个两百斤的孩子。',
  '领养代替购买，这句话真的只有自己养了才知道有多对。',
  '给大家看看我家新成员——一只从救助站领养的小橘猫，取名年糕。',
  '猫咪应激怎么办？我的经验是先给它一个安静的小空间，不要强行抱，让它自己适应。',
  '周末和朋友们去海边捡垃圾，顺便给附近的流浪狗送了些食物和水。',
  '今天在小区喂猫时发现一只小猫眼睛发炎，已经联系救助站，明天带它去看看。',
  '分享一个省钱又好用的猫玩具：纸箱挖几个洞，能玩一下午。',
  '狗狗驱虫和疫苗的时间表整理了一下，有需要的可以收藏参考：幼犬每月一次，成年后每季度一次。',
  '从救助站领养的小黑越来越开朗了，今天竟然主动和邻居家的狗玩在了一起。',
  '杭州的雨终于停了，带家里的两只猫去阳台晒太阳，画面太治愈。',
  '刚刚完成第一次线上领养回访，原来领养不是结束，而是另一种牵挂的开始。',
  '第一次给猫咪刷牙成功！虽然过程有点狼狈，但总算迈出了第一步。',
  '今天帮邻居家的狗找到了走失的主人，看它们重逢真的差点哭出来。',
  '猫咪每天几点喂比较合适？我家这只凌晨四点就开始叫，有点顶不住。',
  '周末参加了流浪动物领养日，现场有好几只待领养的狗狗，都很乖很亲人。',
  '晒一晒我家狗子的新造型，理发师说它今天特别配合。',
  '分享一个遛狗小习惯：出门前先让它安静坐下，情绪稳定再开门，能减少爆冲。',
  '今天小区有人给流浪猫搭了新的窝，还留了猫粮，感觉这个世界真温暖。',
  '养猫之后才知道，原来自己也可以每天准时起床，只因为要给它添饭。',
  '给狗狗买了新的嗅闻垫，玩了一会儿就累得趴下了，消耗精力太有用了。',
  '求助：有南京的朋友知道哪家宠物医院做绝育比较好吗？想带家里猫咪去做。',
  '今天翻到刚领养时的照片，瘦瘦小小的，现在已经是圆滚滚的小胖猫了。',
  '公益活动反馈：上周募集的旧毛毯已经全部送到了救助站，感谢大家的爱心。',
  '第一次尝试给猫咪拍证件照，结果拍到的是各种歪头杀。',
  '养宠家庭出门旅行前要准备什么？列了一份清单，欢迎大家补充。',
  '傍晚在江滩跑步，又遇到了那只熟悉的小黄狗，它今天一路送了我好远。',
  '领养了一只小兔子，取名垂垂，性格超好，爱吃干草和胡萝卜叶。',
]
const topicOf = (text, fallback) => {
  if (/求助/.test(text)) return '萌宠求助'
  if (/义工|公益|救助站|志愿者|募集|募捐|领养宣传|领养日/.test(text)) return '公益活动'
  if (/领养/.test(text)) return '领养日记'
  if (/周末在|猫友们|附近的|同城/.test(text)) return '同城活动'
  if (/经验|分享|技巧|必看|提醒|时间表|清单|心得|方法|怎么办|合适/.test(text)) return '养宠经验'
  return fallback
}
const fallbackTopics = ['毛孩子日常', '晒宠日常', '养宠经验', '领养日记']
const posts = []
for (let i = 0; i < 50; i++) {
  const id = 11 + i
  const authorId = 21 + ((i * 11) % 36)
  const u = userById.get(authorId)
  const text = postContents[i]
  const minuteAgo = Math.round((0.25 + ((i * 0.577) % 29.5)) * 1440)
  const imgIdx = (i * 3) % 6
  let imgs = null
  if (i % 5 === 0) imgs = [PET_IMGS[imgIdx], PET_IMGS[(imgIdx + 2) % 6], PET_IMGS[(imgIdx + 4) % 6]]
  else if (i % 3 === 0) imgs = [PET_IMGS[imgIdx], PET_IMGS[(imgIdx + 1) % 6]]
  else if (i % 2 === 0) imgs = [PET_IMGS[imgIdx]]
  posts.push({ id, userId: authorId, content: text, images: imgs, city: u.city, topic: topicOf(text, fallbackTopics[i % 4]), status: 1, minuteAgo })
}
posts.push({ id: 61, userId: 48, content: '低价出售品种猫，疫苗齐全，可议价，需要的加 V 详聊。', images: null, city: '北京', topic: '毛孩子日常', status: 0, minuteAgo: Math.round(6.2 * 1440) })
posts.push({ id: 62, userId: 52, content: '代购进口宠物粮，价格美丽，量大从优，私信联系。', images: null, city: '广州', topic: '毛孩子日常', status: 0, minuteAgo: Math.round(4.8 * 1440) })
posts.push({ id: 63, userId: 33, content: '这个周末我们在成都人民公园做流浪猫领养宣传，现场有小礼品，欢迎来玩！', images: ['/static/pet/zhima.jpg', '/static/pet/orange.jpg'], city: '成都', topic: '公益活动', status: 1, minuteAgo: Math.round(2.1 * 1440) })
w('-- ---------- 9. 社区动态：新增 53 条（11-63），其中 61/62 为已下架、63 为被举报但保留 ----------')
w('INSERT INTO post (id,user_id,content,images_json,city,topic,like_count,comment_count,status,create_time) VALUES')
posts.forEach((p, idx) => {
  w(`(${p.id}, ${p.userId}, ${q(p.content)}, ${p.images ? q(JSON.stringify(p.images)) : 'NULL'}, ${q(p.city)}, ${q(p.topic)}, 0, 0, ${p.status}, ${minsAgo(p.minuteAgo)})${idx === posts.length - 1 ? ';' : ','}`)
})
w('')

// ---------- 点赞 ----------
const likePool = [3, 4, 5, ...Array.from({ length: 36 }, (_, i) => 21 + i)]
const likes = []
const likePostSpec = (p) => {
  const hot = (p.id * 7) % 5 === 0
  return hot ? ri(16, 28) : ri(3, 14)
}
for (const p of posts) {
  const n = Math.min(likePostSpec(p), likePool.length - 1)
  const cand = likePool.filter((u) => u !== p.userId)
  // 洗牌取前 n 个
  const arr = cand.slice()
  for (let i = arr.length - 1; i > 0; i--) {
    const jdx = Math.floor(rnd() * (i + 1));[arr[i], arr[jdx]] = [arr[jdx], arr[i]]
  }
  arr.slice(0, n).forEach((uid) => {
    const maxBack = Math.max(5, p.minuteAgo - 5)
    const minuteAgo = p.minuteAgo - ri(1, Math.min(maxBack, p.minuteAgo - 1))
    likes.push([p.id, uid, minuteAgo])
  })
}
// 给原有 demo 动态 1-3 补充一些新用户的点赞（counts 会统一重算）
for (const pid of [1, 2, 3]) {
  const author = { 1: 3, 2: 4, 3: 5 }[pid]
  const arr = likePool.filter((u) => u !== author).slice(0, pid === 1 ? 18 : pid === 2 ? 12 : 9)
  arr.forEach((uid, k) => likes.push([pid, uid, 120 + k * 37]))
}
w('-- ---------- 10. 点赞（自动重算 post.like_count） ----------')
w('INSERT IGNORE INTO post_like (post_id,user_id,create_time) VALUES')
likes.forEach((l, idx) => {
  w(`(${l[0]}, ${l[1]}, ${minsAgo(l[2])})${idx === likes.length - 1 ? ';' : ','}`)
})
w('')

// ---------- 评论与回复（id 从 101 开始，便于 parent_id 引用） ----------
const commentTexts = ['太可爱了吧！', '祝早日找到好人家～', '已转发给朋友，希望更多人看到', '看着好治愈', '请问是哪个救助站呀？', '周末也想去看看', '写得真好，学到了', '毛孩子都好乖', '支持公益！', '已关注，期待后续更新', '好想领养啊', '我家也有同款花色', '感谢分享，很有帮助', '这个经验很实用，收藏了', '看着状态很好，救助站辛苦了', '太暖心了', '小家伙眼神好干净', '已经推荐给身边想养宠的朋友了', '同城的朋友可以去看看', '坚持就是胜利，加油！']
const replyTexts = ['同问～', '在文里提到的那个救助站，导航能搜到', '谢谢喜欢呀', '欢迎周末一起来～', '哈哈是的，特别乖', '可以的，记得提前联系救助站', '谢谢支持！', '已经私信你啦', '对，就在附近', '一起为毛孩子加油']
const comments = []
let cid = 101
const activePosts = posts.filter((p) => p.status === 1)
for (const p of activePosts) {
  if (rnd() > 0.72) continue // 约七成帖子有评论
  const n = ri(1, 5)
  const cand = likePool.filter((u) => u !== p.userId)
  const firstUid = pick(cand)
  const firstMinute = p.minuteAgo - ri(1, Math.min(Math.max(10, p.minuteAgo - 5), 1800))
  const firstId = cid
  comments.push({ id: cid++, postId: p.id, userId: firstUid, parentId: 0, content: pick(commentTexts), minuteAgo: firstMinute })
  for (let k = 1; k < n; k++) {
    const uid = pick(cand)
    const isReply = rnd() < 0.45
    const minute = Math.min(firstMinute - 2, p.minuteAgo - ri(1, Math.max(10, p.minuteAgo - 5)))
    comments.push({ id: cid++, postId: p.id, userId: isReply && rnd() < 0.5 ? p.userId : uid, parentId: isReply ? firstId : 0, content: isReply ? pick(replyTexts) : pick(commentTexts), minuteAgo: Math.max(1, Math.min(minute, p.minuteAgo - 1)) })
  }
}
// 补充 demo 动态 1-3 的评论，让首页热门更真实
const demoComments = [
  [1, 21, 0, '橘猫真的好亲人，上次去它一直蹭我裤腿'], [1, 26, 0, '请问阳光站周末开放吗？想去看看它'], [1, 3, 1, '周六上午都开放的，可以提前打个电话'],
  [2, 22, 0, '写得太好了，规律作息真的很重要'], [2, 35, 0, '收藏了，新手正需要这个'], [2, 4, 2, '谢谢支持～'],
  [3, 24, 0, '周末有空的话我也来帮忙'], [3, 42, 0, '已报名！'],
]
demoComments.forEach(([postId, uid, parentId, content]) => {
  comments.push({ id: cid++, postId, userId: uid, parentId, content, minuteAgo: ri(5, 600) })
})
w('-- ---------- 11. 评论与回复（自动重算 post.comment_count） ----------')
w('INSERT INTO post_comment (id,post_id,user_id,parent_id,content,status,create_time) VALUES')
comments.forEach((c, idx) => {
  w(`(${c.id}, ${c.postId}, ${c.userId}, ${c.parentId}, ${q(c.content)}, 1, ${minsAgo(c.minuteAgo)})${idx === comments.length - 1 ? ';' : ','}`)
})
w('')
w('-- 按实际点赞/评论行重算计数，保证列表数字与明细一致')
w('UPDATE post p SET like_count = (SELECT COUNT(*) FROM post_like l WHERE l.post_id = p.id), comment_count = (SELECT COUNT(*) FROM post_comment c WHERE c.post_id = p.id AND c.status = 1);')
w('')

// ============================================================
// 12. 关注 / 收藏 / 签到
// ============================================================
const followPairs = new Map()
const addFollow = (a, b) => { if (a !== b) followPairs.set(a + '-' + b, [a, b]) }
// 让 demo 账号 3/4/5 有丰富的关注流
;[21, 23, 26, 30, 34, 38, 42, 46].forEach((b) => addFollow(3, b))
;[22, 25, 29, 32, 40, 44, 48].forEach((b) => addFollow(4, b))
;[23, 27, 31, 35, 42, 50, 54].forEach((b) => addFollow(5, b))
;[3, 4, 5].forEach((b) => addFollow(21, b))
// 普通用户互相关注
for (const u of likePool) {
  const n = ri(3, 6)
  for (let k = 0; k < n; k++) addFollow(u, pick(likePool))
}
w('-- ---------- 12. 关注关系（约 200 条，含 3/4/5 与普通用户互关） ----------')
w('INSERT IGNORE INTO follow (user_id,follow_user_id,create_time) VALUES')
const followRows = [...followPairs.values()]
followRows.forEach((f, idx) => {
  w(`(${f[0]}, ${f[1]}, ${daysAgo(5 + (idx % 60))})${idx === followRows.length - 1 ? ';' : ','}`)
})
w('')

const favSet = new Set()
const favRows = []
const favPetIds = pets.filter((p) => p.status !== 3).map((p) => p.id).concat([1, 2, 3, 4, 5])
for (const u of [3, 4, 5, ...likePool]) {
  const n = ri(1, 4)
  for (let k = 0; k < n; k++) {
    const pid = pick(favPetIds)
    const key = u + '-' + pid
    if (!favSet.has(key)) { favSet.add(key); favRows.push([u, pid, daysAgo(ri(1, 25))]) }
  }
}
w('-- ---------- 13. 宠物收藏 ----------')
w('INSERT IGNORE INTO pet_favorite (user_id,pet_id,create_time) VALUES')
favRows.forEach((f, idx) => {
  w(`(${f[0]}, ${f[1]}, ${f[2]})${idx === favRows.length - 1 ? ';' : ','}`)
})
w('')

const signRows = []
for (const u of [3, 4, 5, ...likePool]) {
  const len = 1 + ((u * 7) % 6)
  const endOffset = u % 3 === 0 ? 0 : 1
  for (let k = 0; k < len; k++) {
    const dateOffset = endOffset + k
    const continuous = len - k
    const gain = 5 + Math.min(continuous - 1, 5)
    signRows.push([u, dateOffset, continuous, gain])
  }
}
w('-- ---------- 14. 每日签到记录（近 6 天连续签到） ----------')
w('INSERT IGNORE INTO sign_in (user_id,sign_date,continuous_days,points_gain) VALUES')
signRows.forEach((s, idx) => {
  w(`(${s[0]}, DATE_SUB(CURDATE(), INTERVAL ${s[1]} DAY), ${s[2]}, ${s[3]})${idx === signRows.length - 1 ? ';' : ','}`)
})
w('')

// ============================================================
// 13. 消息中心
// ============================================================
const msgs = []
const addMsg = (userId, type, title, content, refId, isRead, minuteAgo) => msgs.push({ userId, type, title, content: content.length > 480 ? content.slice(0, 479) + '…' : content, refId, isRead, minuteAgo })
// 注册欢迎
for (const u of users.filter((x) => x.role === 'USER')) {
  const recent = u.createdDaysAgo < 60
  addMsg(u.id, 'SYSTEM', '欢迎来到爪爪星球', '让每一份相遇，都成为温暖的开始。完成每日签到还可以领取积分，快去看看吧～', null, recent ? 0 : 1, u.createdDaysAgo * 1440)
}
// 领养申请通知
for (const a of applications) {
  const pet = appPet(a.petId)
  const createdM = appCreatedMins.get(a.id)
  addMsg(a.userId, 'ADOPTION', '领养申请已提交', `您对「${pet.name}」的领养申请已提交，请等待审核`, a.id, 1, createdM)
  if (a.status === 1) {
    addMsg(a.userId, 'ADOPTION', '领养申请已通过', `您的领养申请 ${a.appNo} 已通过审核，请按约定时间到站办理领养手续`, a.id, 1, createdM - 1440 * 1.5)
    addMsg(a.userId, 'SYSTEM', '领养后回访提醒', `感谢您领养「${pet.name}」，救助站将在领养后 1 个月进行回访，有任何养宠问题都可以随时联系。`, a.id, 1, Math.max(5, createdM - 1440 * 3))
  } else if (a.status === 2) {
    addMsg(a.userId, 'ADOPTION', '领养申请未通过', `您的领养申请 ${a.appNo} 未通过：${a.reject}`, a.id, 1, createdM - 1000)
  } else if (a.status === 3) {
    addMsg(a.userId, 'ADOPTION', '领养申请已取消', `您已主动取消对「${pet.name}」的领养申请，期待下次再遇见合适的它`, a.id, 1, createdM - 600)
  } else {
    // 待审核：给一个未读提醒
    addMsg(a.userId, 'ADOPTION', '申请已进入审核', `救助站正在审核您对「${pet.name}」的领养申请，预计 3 个工作日内完成`, a.id, 0, Math.max(5, createdM - 60))
  }
}
// 订单发货通知
for (const o of orders) {
  if ((o.status === 2 || o.status === 3) && o.logisticsNo) {
    addMsg(o.userId, 'ORDER', '您的公益物资已发货', `您参与的公益抢购已发货，物流单号：${o.logisticsNo}`, Number(o.orderNo), 1, Math.max(5, o.shipM ?? o.createM))
  } else if (o.status === 4) {
    addMsg(o.userId, 'ORDER', '抢购订单未成交', `很抱歉，您参与的抢购因库存不足未能成交，名额与款项已自动回滚。`, Number(o.orderNo), 1, o.createM)
  }
}
// 互动通知（点赞/评论/关注）
const interactPosts = activePosts.filter((_, i) => i % 4 === 0).slice(0, 10)
interactPosts.forEach((p, i) => {
  const actor = pick(likePool.filter((u) => u !== p.userId))
  const actorName = userById.get(actor).nickname
  addMsg(p.userId, 'INTERACT', '有人赞了你的动态', `${actorName} 赞了你的动态`, p.id, i % 3 === 0 ? 0 : 1, Math.max(3, Math.round(p.minuteAgo * 0.4)))
  if (i % 2 === 0) {
    const cmt = comments.find((c) => c.postId === p.id)
    if (cmt) addMsg(p.userId, 'INTERACT', '有人评论了你的动态', `${userById.get(cmt.userId).nickname}：${cmt.content}`, p.id, i % 4 === 0 ? 0 : 1, Math.max(2, cmt.minuteAgo))
  }
})
// 新粉丝通知（demo 账号 3/4/5 各来几条未读）
;[[3, 21], [3, 33], [4, 22], [4, 40], [5, 25], [5, 47]].forEach(([target, fan], i) => {
  addMsg(target, 'INTERACT', '你有新的粉丝', `${userById.get(fan).nickname} 关注了你`, fan, i % 2 === 0 ? 0 : 1, ri(60, 2000))
})
// 违规下架通知
addMsg(48, 'SYSTEM', '您的动态因违规已被下架', '原因：疑似违规售卖宠物，平台禁止任何形式的宠物买卖信息。', 61, 0, 3 * 1440)
addMsg(52, 'SYSTEM', '您的动态因违规已被下架', '原因：疑似广告营销，请勿发布代购与引流内容。', 62, 1, 2 * 1440)
// 公益抢购上新提醒（给一批用户）
for (const u of [3, 4, 5, 21, 24, 27, 30, 33, 36, 39, 42, 45, 48, 51, 54]) {
  addMsg(u, 'SYSTEM', '本周公益抢购上新', '公益猫粮、驱虫药、保暖窝等物资已上架，0 元抢购名额有限，先到先得～', null, u % 2 === 0 ? 0 : 1, ri(120, 5000))
}
msgs.sort((a, b) => b.minuteAgo - a.minuteAgo) // 从旧到新自然递增 ID
w('-- ---------- 15. 消息中心（欢迎/领养/订单/互动/系统，含未读） ----------')
w('INSERT INTO message (user_id,type,title,content,ref_id,is_read,create_time) VALUES')
msgs.forEach((m, idx) => {
  w(`(${m.userId}, ${q(m.type)}, ${q(m.title)}, ${q(m.content)}, ${num(m.refId)}, ${m.isRead}, ${minsAgo(m.minuteAgo)})${idx === msgs.length - 1 ? ';' : ','}`)
})
w('')

// ============================================================
// 14. 举报
// ============================================================
const reports = [
  { postId: 61, reporterId: 23, reason: '疑似违规售卖宠物', status: 1, remark: '已核实为违规售卖信息，动态已下架', createDays: 5, handleDays: 4 },
  { postId: 62, reporterId: 29, reason: '疑似广告营销', status: 1, remark: '广告引流，已下架处理', createDays: 4, handleDays: 3 },
  { postId: 63, reporterId: 31, reason: '内容疑似广告', status: 2, remark: '经核查为正常公益活动宣传，予以驳回', createDays: 2, handleDays: 1 },
  { postId: 59, reporterId: 41, reason: '言语不当', status: 0, remark: null, createDays: 1, handleDays: null },
  { postId: 57, reporterId: 45, reason: '与领养无关的营销内容', status: 0, remark: null, createDays: 0.8, handleDays: null },
  { postId: 55, reporterId: 47, reason: '疑似虚假信息', status: 0, remark: null, createDays: 0.5, handleDays: null },
]
w('-- ---------- 16. 举报与处理记录（3 条待处理 + 2 条已下架 + 1 条已驳回，归属 1 号站治理） ----------')
w('INSERT INTO post_report (post_id,reporter_id,shelter_id,reason,status,handle_remark,handler_id,handle_time,create_time) VALUES')
reports.forEach((r, idx) => {
  w(`(${r.postId}, ${r.reporterId}, 1, ${q(r.reason)}, ${r.status}, ${q(r.remark)}, ${r.status === 0 ? 'NULL' : 1}, ${r.handleDays === null ? 'NULL' : daysAgo(r.handleDays)}, ${daysAgo(r.createDays)})${idx === reports.length - 1 ? ';' : ','}`)
})
w('')

// ============================================================
// 15. 日统计（7 个站近 30 天）
// ============================================================
w('-- ---------- 17. 日统计：7 个救助站近 30 天运营数据（覆盖原有基础数据） ----------')
w('INSERT INTO daily_stat (shelter_id,stat_date,new_pets,new_applications,adopted,new_orders,page_views) VALUES')
const statRows = []
const shelterScale = { 1: 1.15, 2: 0.55, 3: 1.0, 4: 0.92, 5: 1.08, 6: 0.86, 7: 0.78 }
for (let s = 1; s <= 7; s++) {
  for (let d = 29; d >= 0; d--) {
    const scale = shelterScale[s]
    const trend = 1 + (29 - d) / 40
    const views = Math.round((150 + ri(0, 140) + (29 - d) * 3) * scale * trend)
    statRows.push([s, d, ri(0, 2), Math.max(1, Math.round(ri(1, 5) * scale)), Math.max(0, Math.round(ri(0, 2) * scale)), Math.max(0, Math.round(ri(1, 7) * scale)), views])
  }
}
statRows.forEach((r, idx) => {
  w(`(${r[0]}, DATE_SUB(CURDATE(), INTERVAL ${r[1]} DAY), ${r[2]}, ${r[3]}, ${r[4]}, ${r[5]}, ${r[6]})${idx === statRows.length - 1 ? '' : ','}`)
})
w('ON DUPLICATE KEY UPDATE new_pets=VALUES(new_pets), new_applications=VALUES(new_applications), adopted=VALUES(adopted), new_orders=VALUES(new_orders), page_views=VALUES(page_views);')
w('')

// ---------- 输出 ----------
const target = new URL('./demo_seed.sql', import.meta.url)
fs.writeFileSync(target, out.join('\n'), 'utf8')
console.log('generated', target.pathname || target, 'lines', out.length, 'bytes', fs.statSync(target).size)
console.log('stats:', {
  shelters: 5, admins: admins.length, users: regularUsers.length, pets: pets.length, applications: applications.length,
  products: products.length, activities: activities.length, orders: orders.length, posts: posts.length,
  likes: likes.length, comments: comments.length, follows: followRows.length, favorites: favRows.length,
  signIns: signRows.length, messages: msgs.length, reports: reports.length, dailyStats: statRows.length,
})
