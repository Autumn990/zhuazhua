import fs from 'node:fs'
import { fileURLToPath } from 'node:url'

export const admins = ['', 'admin1', 'admin2', 'nuanzhua_bj', 'zhujiang_gz', 'rongcheng_cd', 'xihu_hz', 'jiangcheng_wh']
export const tables = ['shelter','user','sign_in','message','pet','pet_submission','adoption_notice','adoption_application','application_timeline','mall_product','flash_activity','mall_order','supply_order','mq_consume_log','post','post_like','post_comment','follow','post_report','daily_stat','pet_favorite']
export const quote = s => s == null ? 'NULL' : `'${String(s).replaceAll('\\','\\\\').replaceAll("'","''")}'`
export const image = (name, kind = 'pet') => {
  const p = `/static/${kind}/${name}.jpg`
  if (!fs.existsSync(new URL(`../src/main/resources${p}`, import.meta.url))) throw Error(`Missing asset ${p}`)
  return p
}
export const sqlPath = fileURLToPath(new URL('realistic_seed.sql', import.meta.url))
export const newUsers = [
  ['real_lane_sh','弄堂窗台','上海','弄堂老房，窗台先封好再说；平时只看不申请。'],
  ['real_river_wh','江滩下班路','武汉','晚班后绕江滩走一圈，签到有时会漏。'],
  ['real_look_hz','桥西路过','杭州','先看看，不着急把小动物带回家。'],
]
const pet = (name, city, species, breed, ageMonth, cover, health, personality, story) => ({name,city,species,breed,ageMonth,cover,images:[cover],health,personality,story,gender:species==='猫'?2:1,size:'小',vaccinated:1,neutered:0,dewormed:1})
export const submissions = [
  [23,3,0,pet('望京坡坡','北京','猫','狸花猫',7,image('zhima'),'体重 2.4kg，首针预约在周三，尚未免疫。','吸尘器一开就钻鞋柜。','望京西园车库坡道下捡到，物业帮忙找了三天失主；现在租房月底到期，想找愿意慢慢熟悉它的家庭。'),3],
  [21,1,1,pet('田林小满','上海','猫','中华田园猫',4,image('naitang'),'首针妙三多已打，第二针预约在下周三。','先躲在洗衣机后面，听到逗猫棒才出来。','徐汇田林路废纸箱里找到，邻居帮忙照看十天，已经能自己喝水和用砂。回访时可带上体检单。'),24],
  [29,5,2,pet('玉林卷卷','成都','狗','柯基串串',16,image('doubao'),'绝育伤口已拆线；疫苗本被雨打湿，狂犬批号看不清。','听见滑板声会往墙边躲，散步不宜松绳。','玉林南路早餐店雨棚下捡到，曾临时寄养在店主阁楼。小孩一跑它就躲，暂未与其他狗同住。'),9,'请补一张能看清狂犬批号的门诊盖章记录；儿童接触请先由志愿者观察，不建议家庭自行试。'],
  [51,7,3,pet('珞喻阿福','武汉','狗','中华田园犬',30,image('xiaohei'),'去年已绝育，体重 17.8kg。','听见电梯就叫两声，熟人敲门会叼来牵引绳。','珞喻路菜场收摊时跟着志愿者回家；邻居后来同意寄养到月底，我先把送养撤掉。'),5],
]
export const adoptions = [
  [56,1,0,38,pet('金桥栗子','上海','猫','英短串串',11,image('orange'),'绝育复诊已拆线，疫苗本可核对两针。','熟悉书房后会爬到窗边看车灯。','在金桥小区地下二层靠消防门被发现，寄养两周已习惯进航空箱。'),'沈予安','整租一居','书房预留了单独隔离区，纱窗刚换了金属网。工作日晚七点到家；周五可陪站里上门核对。'],
  [48,3,1,17,pet('朝阳煤球','北京','狗','中华田园犬',22,image('xiaohei'),'已做年度免疫，左前爪旧伤结痂。','车喇叭响时会停下，不拉它就能缓过来。','朝阳小关北里保安给它留过水，寄养期间每天早晚各走半小时。'),'顾闻溪','自有住房','老人有养过田园犬，准备循两周旧路线训练，周末能全家来签字并在满月回访时拍一段牵引视频。'],
  [52,4,2,10,pet('海珠荔枝','广州','猫','奶牛猫',9,image('zhima'),'鼻支治疗已结束三周，复诊不流泪。','听罐头开盖会从书架底下探头。','江南西地铁口的夜班店员托我们接走，现住在志愿者家且习惯隔门与小狗相处。'),'梁嘉','合租','室友最近对猫毛有过敏反应，我想先用客房隔离，但客房平日也要给房东进出。','合租客房不能作为长期隔离空间；请先确认室友的过敏评估和房东许可，暂由志愿者继续照顾。'],
  [29,5,3,4,pet('玉林年糕','成都','狗','泰迪',31,image('kele'),'已洗牙，半年后复查后槽牙。','会坐着等电梯，但不喜欢被突然抱起。','玉林菜市豆花铺临时照顾了三周，随身带原来的牵引绳和疫苗本。'),'周可','整租两居','原计划我上夜班时家人轮流遛；父亲临时手术，要等复查后才能确定照护安排。'],
]
export const products = [
  [880001,1,'田林寄养家庭猫粮包','宠物粮',38.5,'food'],
  [880002,2,'暖心站窗边绒窝','保暖窝',42,'bed'],
  [880003,3,'朝阳巡护犬粮小样','宠物粮',28,'food'],
  [880004,5,'玉林旧包装驱虫套装','驱虫药',19,'deworm',0],
  [880005,6,'桥西社区猫砂补给','其他',17.5,'litter'],
  [880006,7,'江滩临时寄养过冬窝','保暖窝',45,'bed'],
]
export const supply = [
  [56,880001,2,1,2,'沈予安','上海市徐汇区田林东路示例收件点 A'],
  [22,880002,1,2,6,'林阿柴','上海市徐汇区漕溪路示例收件点 B'],
  [48,880003,2,3,11,'顾闻溪','北京市朝阳区小关北里示例收件点 C'],
  [47,880005,1,1,0,'小笼','杭州市拱墅区桥西示例收件点 D'],
  [51,880006,1,3,19,'江滩','武汉市武昌区江滩示例收件点 E'],
]
export const posts = [
  [56,21,'上海','领养日记',1,20,'田林路今晚八点给小满送了体检单。它没出来迎客，但我们走后寄养人发来视频：水碗见底，半个罐头也吃完了。','奶糕分两顿会不会更容易适应？我家之前一次给多了反而剩。','先用原来的碟子分两次试，第二针之前就不换粮了。','naitang'],
  [23,24,'北京','救助求助',2,21,'望京西园车库坡道那只狸花暂时搬到一楼了。别往坡道撒粮，晚高峰过车急，物业同意在绿化带边放个水碗。','昨天十点我绕过去没看见，是不是又跑地下了？','在一楼水表房旁，别开闪光灯，它一照就钻管道。','zhima'],
  [25,26,'广州','养宠经验',3,19,'江南西收摊后捡回来的奶牛猫今天复诊没流泪。医生说先别洗澡，脖子有一块刚长毛；之前的照片还吓人，先不发。','下周还要验鼻支吗？我周六能帮忙带航空箱。','先看这两天有没有打喷嚏；箱子借我就好，我们可以走过去。','zhima'],
  [29,30,'成都','养宠经验',5,18,'玉林菜市散场后带卷卷走了半圈。巷口有小孩踩滑板，它耳朵一下贴住了；停了会儿让它自己回头，比抱走有用。','我周五在早餐铺，能先把那边两把滑板收进后屋。','要得，等它过了秤铺再拿出来，不然今天走不完。','doubao'],
  [31,32,'杭州','公益活动',8,9,'桥西直街雨停了才开仓，猫砂装了三个纸箱。最右边那箱受潮别往外发，纸皮摸着有点软。','我骑车能捎一个小箱，下午两点前到。','拿门口贴蓝纸的那箱，志愿者会先称重。','orange'],
  [51,35,'武汉','养宠经验',0,8,'江滩昨天水汽重，小黑的牵引扣大清早还是湿的。备用绳挂在站里后门第二格，不用跑去菜市场找。','我七点一刻经过，需不需要顺手换下来？','可以，拿旧毛巾擦一下，我下夜班再洗。','xiaohei'],
  [3,4,'上海','领养日记',0,21,'浦东阳光路今天下班后接小满去复查，耳螨的红印淡多了；医生让第二针后两天再洗澡。','我上次给猫洗完耳朵它躲三小时，纱布别用带香味的。','记下了，报告拍给站里，周末回访我会把护理单也带上。','naitang'],
  [21,22,'上海','公益活动',1,7,'田林路早班把猫砂箱放上车前又摸了一遍纸箱，昨晚那批有一箱潮了，蓝胶带那两包才是干的。','我中午路过可以先搬两包到值班室。','辛苦啦，先别把过道堵住，留消防门开合的位置。','orange'],
  [23,24,'北京','救助求助',4,18,'望京西园门口昨晚风大，水碗被吹到坡道边。今天把碗挪进保安亭外的绿地，晚高峰就不让它蹲车库口了。','我周末能带个重底碗过去，原来那个裂了。','好，最好放绿地里侧，别贴着电动车充电棚。','zhima'],
  [51,35,'武汉','公益活动',5,9,'武汉这周第一次降温，洪山那边收来的旧毯子先晒到中午再封袋，压在下面的两条还有点潮。','我家阳台能晒，下午五点前拿回来可以吗？','可以呀，带走四条，湿的那两条我贴了黄色纸条。','xiaohei'],
  [56,22,'上海','公益活动',46,20,'田林路北门旧猫窝回收，志愿群后来提醒有人在评论留了门禁号，我已经删了楼号；纸箱麻烦不要夜里堆在消防通道。','有人又把门牌号发到群里了，能不能请站里核实一下？','我补了举报说明，只写了是哪个帖子，不转发截图。','naitang'],
]
export const flash = [
  [840001,1,880001,'田林夜间寄养口粮补给',8,1,-3,6],
  [840002,3,880003,'朝阳社区口粮一份试领',1,1,-6,4],
  [840003,5,880004,'玉林下批驱虫套装 · 待确认',12,0,3,10],
  [840004,7,880006,'江滩入冬寄养物资 · 已结束',2,2,-27,-17],
]

export function generate() {
  const out = ['-- 增量历史夹具；仅通过 apply_realistic_seed.mjs 运行（先核对 demo 基线）。','-- 实时流程/密码注册/MQ 真建单由 HTTP 驱动，不在这里伪造。', 'USE zhuazhua;', 'START TRANSACTION;']
  const insert = (table, cols, vals, key = 'id', update = `${key}=${table}.${key}`) => out.push(`INSERT INTO ${table} (${cols}) VALUES ${vals.map(v=>`(${v.join(',')})`).join(',\n')} ON DUPLICATE KEY UPDATE ${update};`)
  // Existing demo accounts have NULL hashes. Migrate only those baseline rows, never replace a stored password.
  out.push("UPDATE user SET password_hash='$2a$10$j67DNALUmqQh1qFaDsoKn.dK/EJ4RcD3mrd8oyDD/0GIQxZCuFsiu' WHERE id IN (1,2,3,4,5,6,7,8,9,10) OR id BETWEEN 21 AND 56;".replace('WHERE ', 'WHERE password_hash IS NULL AND (').replace(';',');'))
  insert('mall_product','id,shelter_id,name,category,price,cover,detail,stock,status,create_time',products.map(([id,s,name,category,price,img,status=1])=>[id,s,quote(name),quote(category),price,quote(image(img,'prod')),quote('站内自提也可；下单后由当班志愿者登记出库，旧包装批次暂停发放。'),24,status,'NOW()']))
  out.push('SET @seed_day = (SELECT DATE(create_time) FROM mall_product WHERE id=880001);')
  insert('flash_activity','id,shelter_id,product_id,title,total_stock,stock,status,start_time,end_time,create_time',flash.map(([id,s,p,name,stock,status,start,end])=>[id,s,p,quote(name),stock,stock,status,`@seed_day + INTERVAL (${start*24+8}) HOUR`,`@seed_day + INTERVAL (${end*24+22}) HOUR`,`@seed_day - INTERVAL 30 DAY`]))
  out.push('-- Historical failed flash order: API only exposes transient failure markers, not persisted status=4.')
  insert('mall_order','order_no,activity_id,product_id,shelter_id,user_id,amount,status,fail_reason,create_time,update_time',[[920000840004,840004,880006,7,35,0,4,quote('接单时库存批次被锁定，资格已退回；未出库，未扣减库存。'),'@seed_day - INTERVAL 20 DAY','@seed_day - INTERVAL 20 DAY']], 'order_no')
  out.push('-- Historical consumption records absent in demo_seed. message_id matches OrderProducer; live orders create these atomically via RabbitMQ.')
  out.push(`INSERT INTO mq_consume_log (message_id,status,create_time) SELECT CAST(o.order_no AS CHAR),IF(o.status=4,2,1),o.create_time FROM mall_order o WHERE (o.activity_id BETWEEN 11 AND 24 OR o.activity_id=840004) AND o.status IN (1,2,3,4) AND NOT EXISTS (SELECT 1 FROM mq_consume_log l WHERE l.message_id=CAST(o.order_no AS CHAR));`)
  insert('adoption_notice','shelter_id,version_no,content,status,create_time',[[1,900,quote('草稿（未公开）：田林辖区先核实纱窗及室友意见。送养转领养的疫苗记录随协议移交，第一次电话回访定在交接后七天。'),0,'@seed_day - INTERVAL 3 DAY']], 'version_no')
  out.push('-- Legacy terminal timelines have no separate review node. Re-append only the existing terminal event, unchanged, after inserting review (API sorts by id).')
  out.push(`CREATE TEMPORARY TABLE real_seed_tail AS SELECT t.* FROM application_timeline t JOIN adoption_application a ON a.id=t.application_id WHERE a.id BETWEEN 1 AND 17 AND a.status IN (1,2) AND t.node IN ('审核通过','审核驳回') AND NOT EXISTS (SELECT 1 FROM application_timeline r WHERE r.application_id=a.id AND r.node='复核');`,
    `DELETE t FROM application_timeline t JOIN real_seed_tail r ON r.id=t.id;`,
    `INSERT INTO application_timeline (application_id,node,remark,create_time) SELECT application_id,'复核','复核申请材料及救助站登记的家庭照护条件。',create_time FROM real_seed_tail ORDER BY id;`,
    `INSERT INTO application_timeline (application_id,node,remark,create_time) SELECT application_id,node,remark,create_time FROM real_seed_tail ORDER BY id;`, `INSERT INTO application_timeline(application_id,node,remark,create_time) SELECT a.id,'复核中','申请仍在队列中，等待救助站核实家庭条件和后续照护安排。',a.update_time FROM adoption_application a WHERE a.status=0 AND NOT EXISTS(SELECT 1 FROM application_timeline t WHERE t.application_id=a.id AND t.node='复核中');`, 'DROP TEMPORARY TABLE real_seed_tail;')
  out.push('-- Analytics replace synthetic page views only, shaping weekday/weekend peaks, a busy recent week and a decaying 60-day tail.')
  const stat = []
  for (let shelter=1; shelter<=7; shelter++) for (let day=0; day<=60; day++) {
    const date = `(@seed_day - INTERVAL ${day} DAY)`
    const weekday = `IF(WEEKDAY(${date})>=5,32,0)`
    const seed = (shelter*37 + day*19)%47
    const views = day<=7 ? `(190+${seed}+${weekday})` : day<=30 ? `(130+${seed}+${weekday})` : `ROUND((80+${seed}+${weekday})*EXP(-${day-31}/25))`
    stat.push([shelter,date,views])
  }
  insert('daily_stat','shelter_id,stat_date,page_views',stat,'id','page_views=VALUES(page_views)')
  out.push('COMMIT;', '')
  return out.join('\n')
}
if (process.argv[1] && fs.realpathSync(process.argv[1]) === fs.realpathSync(fileURLToPath(import.meta.url))) {
  fs.writeFileSync(sqlPath, generate(), 'utf8')
  console.log(`Generated ${sqlPath}`)
}
