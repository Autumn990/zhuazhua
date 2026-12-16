-- =====================================================================
-- 爪爪星球（ZhuaZhua Planet）QA 全业务状态测试数据脚本
-- 文件：zhuazhua-server/sql/test_data.sql
-- 特性：幂等、可重复执行；不修改既有表结构；测试数据集中在 3 号救助站
--       （shelter_id=3），不改变 1/2 号站既有演示数据与既有单测断言。
-- 依赖：先执行 sql/schema.sql 与 sql/data.sql。
-- 账号密码：所有 QA 账号明文密码统一为 Zz123456（BCrypt 加密存储）。
-- 执行：mysql -uroot -p1234 --default-character-set=utf8mb4 < sql/test_data.sql
-- 说明：脚本先清理 QA 归属的动态数据（shelter 3 / QA 账号 / QA 内容），
--       再按固定主键 UPSERT，保证多次执行后行数与状态完全一致。
-- =====================================================================
USE zhuazhua;
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
-- 0. 清理 QA 动态数据（仅限 QA 救助站与 QA 账号，不影响既有 1/2 号站数据）
-- ---------------------------------------------------------------------
DELETE FROM application_timeline WHERE application_id BETWEEN 101 AND 199;
DELETE FROM adoption_application WHERE id BETWEEN 101 AND 199 OR app_no LIKE 'ADQA%' OR user_id BETWEEN 201 AND 206;
DELETE FROM mall_order WHERE id BETWEEN 601 AND 699 OR activity_id BETWEEN 201 AND 208;
DELETE FROM post_like WHERE post_id BETWEEN 301 AND 399 OR user_id BETWEEN 201 AND 206;
DELETE FROM post_comment WHERE post_id BETWEEN 301 AND 399 OR user_id BETWEEN 201 AND 206;
DELETE FROM post_report WHERE post_id BETWEEN 301 AND 399 OR shelter_id = 3;
DELETE FROM post WHERE id BETWEEN 301 AND 399 OR user_id BETWEEN 201 AND 206;
DELETE FROM follow WHERE user_id BETWEEN 201 AND 206 OR follow_user_id BETWEEN 201 AND 206;
DELETE FROM pet_favorite WHERE user_id BETWEEN 201 AND 206 OR pet_id BETWEEN 101 AND 199;
DELETE FROM message WHERE user_id BETWEEN 201 AND 206 OR id BETWEEN 901 AND 999;
DELETE FROM sign_in WHERE user_id BETWEEN 201 AND 206;
DELETE FROM pet WHERE id BETWEEN 101 AND 199 OR shelter_id = 3;
DELETE FROM adoption_notice WHERE id BETWEEN 101 AND 199 OR shelter_id = 3;
DELETE FROM flash_activity WHERE id BETWEEN 201 AND 299 OR shelter_id = 3;
DELETE FROM mall_product WHERE id BETWEEN 201 AND 299 OR shelter_id = 3;
DELETE FROM daily_stat WHERE shelter_id = 3;

-- ---------------------------------------------------------------------
-- 1. 救助站（3 号站：QA 专用，验证跨站隔离 & 大数据量展示）
-- ---------------------------------------------------------------------
INSERT INTO shelter (id,name,logo,intro,address,phone,business_hours,cert_status,cert_image) VALUES
(3,'爪爪星球测试救助站','/static/logo/logo-admin.png','QA 全业务状态测试专用救助站，覆盖宠物、领养、公益物资与社区全部状态。','上海市静安区测试路 3 号','02160000003','09:00-18:00',2,'/static/pet/orange.jpg')
ON DUPLICATE KEY UPDATE name=VALUES(name),logo=VALUES(logo),intro=VALUES(intro),address=VALUES(address),
  phone=VALUES(phone),business_hours=VALUES(business_hours),cert_status=VALUES(cert_status),cert_image=VALUES(cert_image);

-- ---------------------------------------------------------------------
-- 2. 多角色账号（1 Admin + 5 普通用户，密码均为 Zz123456 / BCrypt）
-- ---------------------------------------------------------------------
INSERT INTO `user` (id,username,phone,password_hash,nickname,avatar,gender,city,bio,role,shelter_id,points,status) VALUES
(201,'test_admin','13900002001','$2a$10$dqr430yVN5ZVkyCp8qefmOemw5eLkAZHyhtV7D1LZuDm/ykQoMJ12','测试站管理员','/static/logo/logo-admin.png',0,'上海','QA 测试救助站管理员（shelter_id=3）','SHELTER_ADMIN',3,0,1),
(202,'test_adopter','13900002002','$2a$10$dqr430yVN5ZVkyCp8qefmOemw5eLkAZHyhtV7D1LZuDm/ykQoMJ12','领养测试员','/static/logo/logo-web.png',2,'上海','主要提交/撤回领养申请，参与公益抢购与社区互动','USER',NULL,120,1),
(203,'test_poster','13900002003','$2a$10$dqr430yVN5ZVkyCp8qefmOemw5eLkAZHyhtV7D1LZuDm/ykQoMJ12','社区发帖员','/static/logo/logo-web.png',1,'北京','高频发帖、评论、点赞，用于社区与消息测试','USER',NULL,85,1),
(204,'test_donor','13900002004','$2a$10$dqr430yVN5ZVkyCp8qefmOemw5eLkAZHyhtV7D1LZuDm/ykQoMJ12','公益捐赠人','/static/logo/logo-mp.png',2,'广州','热心公益物资支持，拥有多笔历史订单','USER',NULL,260,1),
(205,'test_volunteer','13900002005','$2a$10$dqr430yVN5ZVkyCp8qefmOemw5eLkAZHyhtV7D1LZuDm/ykQoMJ12','救助志愿者','/static/logo/logo-mp.png',1,'上海','参与救助求助与领养反馈分享','USER',NULL,45,1),
(206,'test_boundary','13900002006','$2a$10$dqr430yVN5ZVkyCp8qefmOemw5eLkAZHyhtV7D1LZuDm/ykQoMJ12','边界测试员','/static/logo/logo-web.png',0,'深圳','用于空状态、超长文本、并发冲突等边界验证','USER',NULL,0,1)
ON DUPLICATE KEY UPDATE username=VALUES(username),phone=VALUES(phone),password_hash=VALUES(password_hash),
  nickname=VALUES(nickname),avatar=VALUES(avatar),gender=VALUES(gender),city=VALUES(city),bio=VALUES(bio),
  role=VALUES(role),shelter_id=VALUES(shelter_id),points=VALUES(points),status=VALUES(status);

-- ---------------------------------------------------------------------
-- 3. 宠物档案 18 条（猫/狗/其他；覆盖待领养0/审核中1/已领养2/已下架3；
--    含 9 图、超长简介、0 免疫/未绝育、幼年/老年等边界）
--    图片全部复用前端已存在的 /static/pet/*.jpg，保证可访问不裂图
-- ---------------------------------------------------------------------
INSERT INTO pet (id,shelter_id,name,species,breed,gender,age_month,size,vaccinated,neutered,dewormed,health,personality,story,cover,images_json,status,create_time) VALUES
(101,3,'团子','猫','中华田园猫（橘猫）',1,12,'中',1,1,1,'健康，已驱虫','亲人、贪吃、爱蹭腿','团子是在小区车库被发现的流浪橘猫，经过救助站调理后体重从 2.1kg 恢复到 4.3kg，性格非常粘人。','/static/pet/orange.jpg','["/static/pet/orange.jpg","/static/pet/naitang.jpg"]',1,DATE_SUB(NOW(), INTERVAL 12 DAY)),
(102,3,'布丁','猫','英短蓝白',2,8,'小',1,1,1,'健康，术后恢复良好','安静、慢热','布丁因原主人搬家被遗弃，刚来时躲在角落不吃不喝，现在已能主动靠近志愿者。','/static/pet/naitang.jpg','["/static/pet/naitang.jpg","/static/pet/zhima.jpg"]',2,DATE_SUB(NOW(), INTERVAL 11 DAY)),
(103,3,'旺财','狗','中华田园犬',1,36,'大',1,1,1,'健康，体格健壮','忠诚、护主、精力旺盛','旺财在工地附近流浪了半年，被志愿者用食物慢慢取得信任后带回救助站。','/static/pet/xiaohei.jpg','["/static/pet/xiaohei.jpg","/static/pet/kele.jpg"]',0,DATE_SUB(NOW(), INTERVAL 10 DAY)),
(104,3,'雪球','猫','山东狮子猫',2,4,'小',0,0,0,'轻微耳螨，治疗中','好奇、活泼、爱叫','雪球是雨天在纸箱里被发现的三只幼猫中最小的一只，需要细心喂养与定期驱虫。','/static/pet/zhima.jpg','["/static/pet/zhima.jpg"]',0,DATE_SUB(NOW(), INTERVAL 9 DAY)),
(105,3,'阿黄','狗','金毛寻回犬',1,48,'大',1,1,1,'健康，关节需适度运动','温顺、亲人、适合家庭','阿黄曾是有主人的狗狗，因家庭变故被送到救助站，依然非常信任人类。','/static/pet/kele.jpg','["/static/pet/kele.jpg","/static/pet/doubao.jpg"]',0,DATE_SUB(NOW(), INTERVAL 9 DAY)),
(106,3,'咪咪','猫','美短加白',2,18,'中',1,0,1,'健康，未绝育','独立、爱干净、偶尔傲娇','咪咪在写字楼地下车库流浪，被保安和志愿者联手救助，已完成为期两周的社会化训练。','/static/pet/naitang.jpg','["/static/pet/naitang.jpg","/static/pet/orange.jpg"]',1,DATE_SUB(NOW(), INTERVAL 8 DAY)),
(107,3,'黑豆','狗','拉布拉多串串',1,24,'中',1,1,1,'健康','聪明、服从性好、爱游泳','黑豆是救助站里最守规矩的狗狗，会坐下、握手、等待，适合第一次养狗的家庭。','/static/pet/kele.jpg','["/static/pet/kele.jpg"]',1,DATE_SUB(NOW(), INTERVAL 7 DAY)),
(108,3,'花卷','猫','玳瑁猫',2,2,'小',0,0,0,'猫鼻支恢复期，急需帮助','胆小、需要耐心','花卷是刚满两个月的奶猫，救助时伴有猫鼻支症状，目前在救助站隔离观察，急需有经验的领养人。','/static/pet/zhima.jpg','["/static/pet/zhima.jpg","/static/pet/naitang.jpg"]',0,DATE_SUB(NOW(), INTERVAL 7 DAY)),
(109,3,'小七','狗','柯基',1,15,'中',1,1,1,'健康','活泼、爱玩球、亲人','小七因后腿轻微外八被繁殖者遗弃，经康复训练后奔跑已无大碍。','/static/pet/doubao.jpg','["/static/pet/doubao.jpg","/static/pet/kele.jpg"]',2,DATE_SUB(NOW(), INTERVAL 6 DAY)),
(110,3,'汤圆','猫','布偶猫',2,10,'中',1,1,1,'健康，已绝育','温柔、黏人、话痨','汤圆被前主人寄养后失联，救助站依法完成交接并绝育，希望找到真正负责的家庭。','/static/pet/naitang.jpg','["/static/pet/naitang.jpg"]',2,DATE_SUB(NOW(), INTERVAL 6 DAY)),
(111,3,'闪电','狗','边境牧羊犬',1,20,'大',1,1,1,'健康','高智商、精力极旺盛','闪电需要每天大量运动与智力游戏，不适合长时间无人陪伴的家庭。','/static/pet/xiaohei.jpg','["/static/pet/xiaohei.jpg"]',0,DATE_SUB(NOW(), INTERVAL 5 DAY)),
(112,3,'奶茶','猫','暹罗猫',2,14,'中',1,0,1,'健康','爱说话、粘人','奶茶在高校校园流浪，被学生社团救助，已完成疫苗与驱虫。','/static/pet/zhima.jpg','["/static/pet/zhima.jpg","/static/pet/naitang.jpg"]',0,DATE_SUB(NOW(), INTERVAL 5 DAY)),
(113,3,'土豆','狗','巴哥犬',1,28,'小',1,1,1,'健康，注意呼吸道护理','憨厚、爱睡觉','土豆因原主人过敏被送养，目前已下架档案，等待重新评估。','/static/pet/doubao.jpg','["/static/pet/doubao.jpg"]',3,DATE_SUB(NOW(), INTERVAL 4 DAY)),
(114,3,'芝麻糊','猫','狸花猫',2,60,'中',1,1,1,'健康，老年猫需定期体检','沉稳、不拆家','芝麻糊是五岁半的老年猫，原主人出国无法带走，希望有安静家庭陪它度过后半生。','/static/pet/zhima.jpg','["/static/pet/zhima.jpg"]',0,DATE_SUB(NOW(), INTERVAL 4 DAY)),
(115,3,'奥利奥','狗','哈士奇',1,22,'大',1,1,1,'健康','拆家预警、热情、话多','奥利奥被前主人拴在楼道里，救助后精力得到释放，需要围栏和有经验的主人。','/static/pet/xiaohei.jpg','["/static/pet/xiaohei.jpg","/static/pet/kele.jpg","/static/pet/doubao.jpg"]',0,DATE_SUB(NOW(), INTERVAL 3 DAY)),
(116,3,'糯米','其他','荷兰侏儒兔',2,6,'小',0,0,0,'健康，需科学喂养','安静、胆小、爱啃草','糯米是花鸟市场弃养的幼兔，救助站提醒：兔子需要恒温环境、提摩西草与充足活动空间。','/static/pet/naitang.jpg','["/static/pet/naitang.jpg"]',0,DATE_SUB(NOW(), INTERVAL 3 DAY)),
(117,3,'元宝','其他','安哥拉豚鼠',1,9,'小',1,0,1,'健康','温顺、爱吃蔬菜','元宝因小朋友过敏被家长送到救助站，性格温顺，适合有耐心的家庭。','/static/pet/doubao.jpg','["/static/pet/doubao.jpg"]',0,DATE_SUB(NOW(), INTERVAL 2 DAY)),
(118,3,'小满','猫','中华田园猫',2,3,'小',1,0,1,'健康，已完成首针疫苗','黏人、爱呼噜、喜欢晒太阳',
 CONCAT('小满是本批救助中年龄最小的幼猫之一，性格非常亲人。', REPEAT('它喜欢在志愿者膝盖上打呼噜，也会主动和来访的孩子打招呼；救助站记录显示它每天进食四次、体重稳定增长，已完成首针疫苗与体内外驱虫。我们希望领养人年满 20 周岁、有稳定住所与收入，承诺不离不弃、按时免疫绝育并接受回访。', 13)),
 '/static/pet/orange.jpg','["/static/pet/orange.jpg","/static/pet/naitang.jpg","/static/pet/zhima.jpg","/static/pet/doubao.jpg","/static/pet/kele.jpg","/static/pet/xiaohei.jpg","/static/pet/orange.jpg","/static/pet/naitang.jpg","/static/pet/zhima.jpg"]',0,DATE_SUB(NOW(), INTERVAL 1 DAY))
ON DUPLICATE KEY UPDATE shelter_id=VALUES(shelter_id),name=VALUES(name),species=VALUES(species),breed=VALUES(breed),
  gender=VALUES(gender),age_month=VALUES(age_month),size=VALUES(size),vaccinated=VALUES(vaccinated),
  neutered=VALUES(neutered),dewormed=VALUES(dewormed),health=VALUES(health),personality=VALUES(personality),
  story=VALUES(story),cover=VALUES(cover),images_json=VALUES(images_json),status=VALUES(status),create_time=VALUES(create_time);

-- ---------------------------------------------------------------------
-- 4. 领养须知（3 号站：历史版 + 当前发布版）
-- ---------------------------------------------------------------------
INSERT INTO adoption_notice (id,shelter_id,version_no,content,status,publish_time) VALUES
(103,3,1,'【历史版本】领养需年满 20 周岁，有稳定住所与收入，接受救助站回访。',2,DATE_SUB(NOW(), INTERVAL 30 DAY)),
(104,3,2,'1. 领养人需年满 20 周岁，有稳定收入与固定住所。\n2. 承诺不遗弃、不转赠、不买卖，终身负责。\n3. 按期免疫、绝育，接受救助站回访。\n4. 提交申请后将在 3 个工作日内审核。\n5. 咨询电话：021-60000003。',1,DATE_SUB(NOW(), INTERVAL 5 DAY))
ON DUPLICATE KEY UPDATE shelter_id=VALUES(shelter_id),version_no=VALUES(version_no),content=VALUES(content),
  status=VALUES(status),publish_time=VALUES(publish_time);

-- ---------------------------------------------------------------------
-- 5. 领养申请 10 条（待审核0 x3 / 已通过1 x3 / 已驳回2 x2 / 已取消3 x2）
--    与宠物状态联动：0待审/已取消 -> 宠物0待领养；已通过 -> 宠物2已领养；已驳回 -> 宠物0待领养
-- ---------------------------------------------------------------------
INSERT INTO adoption_application (id,app_no,pet_id,shelter_id,user_id,real_name,phone,city,occupation,housing,has_experience,family_agree,reason,status,reject_reason,reviewer_id,review_time,create_time) VALUES
(101,'ADQA202612200101',101,3,202,'林小满','13900002002','上海','产品经理','整租一居室',1,1,'家中无其他宠物，作息规律，愿意安装纱窗并定期回访。',0,NULL,NULL,NULL,DATE_SUB(NOW(), INTERVAL 20 HOUR)),
(102,'ADQA202612200102',102,3,202,'林小满','13900002002','上海','产品经理','整租一居室',1,1,'已有养猫经验三年，了解英短肠胃护理。',1,NULL,201,DATE_SUB(NOW(), INTERVAL 6 DAY),DATE_SUB(NOW(), INTERVAL 7 DAY)),
(103,'ADQA202612200103',103,3,203,'周阿哲','13900002003','北京','自由职业','合租单间',0,1,'希望有一只忠诚的狗狗陪伴，每天可遛狗两次。',2,'合租环境无法提供独立、稳定的养犬空间，建议更换居住条件后再次申请。',201,DATE_SUB(NOW(), INTERVAL 4 DAY),DATE_SUB(NOW(), INTERVAL 5 DAY)),
(104,'ADQA202612200104',104,3,202,'林小满','13900002002','上海','产品经理','整租一居室',1,1,'想给家里的猫找个伴，已准备幼猫粮与猫砂盆。',3,NULL,NULL,NULL,DATE_SUB(NOW(), INTERVAL 3 DAY)),
(105,'ADQA202612200105',106,3,203,'周阿哲','13900002003','北京','自由职业','合租单间',1,1,'家中有养猫经验，愿意绝育并定期体检。',0,NULL,NULL,NULL,DATE_SUB(NOW(), INTERVAL 16 HOUR)),
(106,'ADQA202612200106',107,3,204,'陈果果','13900002004','广州','公益项目专员','自有住房',1,1,'家中有院子，每天早晚各遛狗一小时，已了解拉布拉多运动需求。',0,NULL,NULL,NULL,DATE_SUB(NOW(), INTERVAL 11 HOUR)),
(107,'ADQA202612200107',109,3,204,'陈果果','13900002004','广州','公益项目专员','自有住房',1,1,'喜欢柯基，愿意为它控制体重并定期复查后腿。',1,NULL,201,DATE_SUB(NOW(), INTERVAL 5 DAY),DATE_SUB(NOW(), INTERVAL 6 DAY)),
(108,'ADQA202612200108',110,3,205,'苏小禾','13900002005','上海','志愿者','整租两居室',1,1,'长期参与救助志愿工作，家中有独立猫房与防护网。',1,NULL,201,DATE_SUB(NOW(), INTERVAL 3 DAY),DATE_SUB(NOW(), INTERVAL 4 DAY)),
(109,'ADQA202612200109',111,3,205,'苏小禾','13900002005','上海','志愿者','整租两居室',1,1,'每天可保证两小时户外运动。',2,'边牧运动量需求极高，申请人近期工作时间为长班制，暂不具备充足陪伴条件。',201,DATE_SUB(NOW(), INTERVAL 2 DAY),DATE_SUB(NOW(), INTERVAL 3 DAY)),
(110,'ADQA202612200110',112,3,206,'何一一','13900002006','深圳','设计师','整租开间',0,1,'喜欢暹罗猫，愿意为它准备猫爬架和定期体检。',3,NULL,NULL,NULL,DATE_SUB(NOW(), INTERVAL 1 DAY))
ON DUPLICATE KEY UPDATE app_no=VALUES(app_no),pet_id=VALUES(pet_id),shelter_id=VALUES(shelter_id),user_id=VALUES(user_id),
  real_name=VALUES(real_name),phone=VALUES(phone),city=VALUES(city),occupation=VALUES(occupation),housing=VALUES(housing),
  has_experience=VALUES(has_experience),family_agree=VALUES(family_agree),reason=VALUES(reason),status=VALUES(status),
  reject_reason=VALUES(reject_reason),reviewer_id=VALUES(reviewer_id),review_time=VALUES(review_time),create_time=VALUES(create_time);

-- 申请进度时间线（27 条）
INSERT INTO application_timeline (id,application_id,node,remark,create_time) VALUES
(1101,101,'提交申请','您已提交「团子」的领养申请',DATE_SUB(NOW(), INTERVAL 20 HOUR)),
(1102,101,'救助站审核中','救助站将在 3 个工作日内审核',DATE_SUB(NOW(), INTERVAL 20 HOUR)),
(1103,102,'提交申请','您已提交「布丁」的领养申请',DATE_SUB(NOW(), INTERVAL 7 DAY)),
(1104,102,'救助站审核中','救助站将在 3 个工作日内审核',DATE_SUB(NOW(), INTERVAL 7 DAY)),
(1105,102,'审核通过','恭喜！救助站已通过您的申请，请与救助站联系办理领养手续',DATE_SUB(NOW(), INTERVAL 6 DAY)),
(1106,103,'提交申请','您已提交「旺财」的领养申请',DATE_SUB(NOW(), INTERVAL 5 DAY)),
(1107,103,'救助站审核中','救助站将在 3 个工作日内审核',DATE_SUB(NOW(), INTERVAL 5 DAY)),
(1108,103,'审核驳回','合租环境无法提供独立、稳定的养犬空间，建议更换居住条件后再次申请。',DATE_SUB(NOW(), INTERVAL 4 DAY)),
(1109,104,'提交申请','您已提交「雪球」的领养申请',DATE_SUB(NOW(), INTERVAL 3 DAY)),
(1110,104,'救助站审核中','救助站将在 3 个工作日内审核',DATE_SUB(NOW(), INTERVAL 3 DAY)),
(1111,104,'用户取消申请','申请人已主动撤回本次领养申请',DATE_SUB(NOW(), INTERVAL 2 DAY)),
(1112,105,'提交申请','您已提交「咪咪」的领养申请',DATE_SUB(NOW(), INTERVAL 16 HOUR)),
(1113,105,'救助站审核中','救助站将在 3 个工作日内审核',DATE_SUB(NOW(), INTERVAL 16 HOUR)),
(1114,106,'提交申请','您已提交「黑豆」的领养申请',DATE_SUB(NOW(), INTERVAL 11 HOUR)),
(1115,106,'救助站审核中','救助站将在 3 个工作日内审核',DATE_SUB(NOW(), INTERVAL 11 HOUR)),
(1116,107,'提交申请','您已提交「小七」的领养申请',DATE_SUB(NOW(), INTERVAL 6 DAY)),
(1117,107,'救助站审核中','救助站将在 3 个工作日内审核',DATE_SUB(NOW(), INTERVAL 6 DAY)),
(1118,107,'审核通过','恭喜！救助站已通过您的申请，请与救助站联系办理领养手续',DATE_SUB(NOW(), INTERVAL 5 DAY)),
(1119,108,'提交申请','您已提交「汤圆」的领养申请',DATE_SUB(NOW(), INTERVAL 4 DAY)),
(1120,108,'救助站审核中','救助站将在 3 个工作日内审核',DATE_SUB(NOW(), INTERVAL 4 DAY)),
(1121,108,'审核通过','恭喜！救助站已通过您的申请，请与救助站联系办理领养手续',DATE_SUB(NOW(), INTERVAL 3 DAY)),
(1122,109,'提交申请','您已提交「闪电」的领养申请',DATE_SUB(NOW(), INTERVAL 3 DAY)),
(1123,109,'救助站审核中','救助站将在 3 个工作日内审核',DATE_SUB(NOW(), INTERVAL 3 DAY)),
(1124,109,'审核驳回','边牧运动量需求极高，申请人近期工作时间为长班制，暂不具备充足陪伴条件。',DATE_SUB(NOW(), INTERVAL 2 DAY)),
(1125,110,'提交申请','您已提交「奶茶」的领养申请',DATE_SUB(NOW(), INTERVAL 1 DAY)),
(1126,110,'救助站审核中','救助站将在 3 个工作日内审核',DATE_SUB(NOW(), INTERVAL 1 DAY)),
(1127,110,'用户取消申请','申请人已主动撤回本次领养申请',DATE_SUB(NOW(), INTERVAL 12 HOUR))
ON DUPLICATE KEY UPDATE application_id=VALUES(application_id),node=VALUES(node),remark=VALUES(remark),create_time=VALUES(create_time);

-- ---------------------------------------------------------------------
-- 6. 公益物资：商品 8 条 + 抢购活动 8 条 + 公益订单/捐赠记录 18 条
--    活动进度与订单严格一致：total_stock - stock == 订单数
--    201:0% 进行中 | 202:40% 进行中 | 203:100% 售罄 | 204:未开始 0%
--    205:62.5% 已结束 | 206:已关闭 | 207:未发布 | 208:66.7% 进行中
-- ---------------------------------------------------------------------
INSERT INTO mall_product (id,shelter_id,name,category,price,cover,images_json,detail,status) VALUES
(201,3,'公益猫粮 2kg（0% 进度）','宠物粮',29.90,'/static/prod/food.jpg','["/static/prod/food.jpg"]','营养均衡的公益补贴猫粮，收益用于流浪猫救助。',1),
(202,3,'公益狗粮 5kg（进行中）','宠物粮',59.90,'/static/prod/food.jpg','["/static/prod/food.jpg","/static/prod/bed.jpg"]','大颗粒犬粮，适合中大型犬日常喂养。',1),
(203,3,'体内外驱虫药（100% 售罄）','驱虫药',19.90,'/static/prod/deworm.jpg','["/static/prod/deworm.jpg"]','适用于猫犬的广谱驱虫药，按体重使用。',1),
(204,3,'冬季保暖宠物窝（未开始）','保暖窝',39.90,'/static/prod/bed.jpg','["/static/prod/bed.jpg"]','加厚保暖窝，帮助流浪动物温暖过冬。',1),
(205,3,'暖心猫砂 10L（已结束）','其他',9.90,'/static/prod/litter.jpg','["/static/prod/litter.jpg"]','低尘结团猫砂，救助站长期消耗物资。',1),
(206,3,'术后营养罐头（已下架）','其他',15.90,'/static/prod/food.jpg','["/static/prod/food.jpg"]','术后恢复期营养罐头，当前已下架。',0),
(207,3,'流浪猫绝育券（未发布活动）','其他',0.00,'/static/prod/bed.jpg','["/static/prod/bed.jpg"]','合作医院绝育公益券，用于控制流浪猫数量。',1),
(208,3,'幼犬奶粉（进行中）','宠物粮',35.00,'/static/prod/food.jpg','["/static/prod/food.jpg"]','适用于断奶期幼犬的羊奶粉。',1)
ON DUPLICATE KEY UPDATE shelter_id=VALUES(shelter_id),name=VALUES(name),category=VALUES(category),price=VALUES(price),
  cover=VALUES(cover),images_json=VALUES(images_json),detail=VALUES(detail),status=VALUES(status);

INSERT INTO flash_activity (id,shelter_id,product_id,title,flash_price,total_stock,stock,limit_per_user,start_time,end_time,status,warmed_up) VALUES
(201,3,201,'公益猫粮0元抢（进度0%）',0.00,10,10,1,DATE_SUB(NOW(), INTERVAL 1 DAY),DATE_ADD(NOW(), INTERVAL 30 DAY),1,0),
(202,3,202,'公益狗粮补贴（进行中40%）',0.00,10,6,1,DATE_SUB(NOW(), INTERVAL 1 DAY),DATE_ADD(NOW(), INTERVAL 30 DAY),1,0),
(203,3,203,'驱虫药公益补贴（100%售罄）',0.00,5,0,1,DATE_SUB(NOW(), INTERVAL 1 DAY),DATE_ADD(NOW(), INTERVAL 30 DAY),1,0),
(204,3,204,'冬季保暖窝（未开始）',9.90,20,20,1,DATE_ADD(NOW(), INTERVAL 1 DAY),DATE_ADD(NOW(), INTERVAL 8 DAY),1,0),
(205,3,205,'暖心猫砂公益抢购（已结束）',0.00,8,3,1,DATE_SUB(NOW(), INTERVAL 10 DAY),DATE_SUB(NOW(), INTERVAL 2 DAY),1,0),
(206,3,206,'术后营养罐头（已关闭）',0.00,12,12,1,DATE_SUB(NOW(), INTERVAL 5 DAY),DATE_ADD(NOW(), INTERVAL 5 DAY),2,0),
(207,3,207,'流浪猫绝育券（未发布）',0.00,15,15,1,DATE_ADD(NOW(), INTERVAL 2 DAY),DATE_ADD(NOW(), INTERVAL 12 DAY),0,0),
(208,3,208,'幼犬奶粉公益补贴（进行中）',0.00,6,2,1,DATE_SUB(NOW(), INTERVAL 2 DAY),DATE_ADD(NOW(), INTERVAL 20 DAY),1,0)
ON DUPLICATE KEY UPDATE shelter_id=VALUES(shelter_id),product_id=VALUES(product_id),title=VALUES(title),
  flash_price=VALUES(flash_price),total_stock=VALUES(total_stock),stock=VALUES(stock),limit_per_user=VALUES(limit_per_user),
  start_time=VALUES(start_time),end_time=VALUES(end_time),status=VALUES(status),warmed_up=VALUES(warmed_up);

INSERT INTO mall_order (id,order_no,activity_id,product_id,shelter_id,user_id,amount,status,fail_reason,receiver,receiver_phone,address,logistics_company,logistics_no,ship_time,create_time) VALUES
(601,2026122000000000601,202,202,3,202,0.00,1,NULL,'林小满','13900002002','上海市静安区测试路 3 号 1 室',NULL,NULL,NULL,DATE_SUB(NOW(), INTERVAL 20 HOUR)),
(602,2026122000000000602,202,202,3,203,0.00,2,NULL,'周阿哲','13900002003','北京市朝阳区测试街 8 号',  '顺丰速运','SF2026122000602',DATE_SUB(NOW(), INTERVAL 12 HOUR),DATE_SUB(NOW(), INTERVAL 18 HOUR)),
(603,2026122000000000603,202,202,3,204,0.00,3,NULL,'陈果果','13900002004','广州市天河区测试巷 6 号',  '中通快递','ZT2026122000603',DATE_SUB(NOW(), INTERVAL 10 HOUR),DATE_SUB(NOW(), INTERVAL 16 HOUR)),
(604,2026122000000000604,202,202,3,205,0.00,3,NULL,'苏小禾','13900002005','上海市徐汇区测试弄 9 号',  '圆通速递','YT2026122000604',DATE_SUB(NOW(), INTERVAL 8 HOUR),DATE_SUB(NOW(), INTERVAL 14 HOUR)),
(605,2026122000000000605,203,203,3,202,0.00,1,NULL,'林小满','13900002002','上海市静安区测试路 3 号 1 室',NULL,NULL,NULL,DATE_SUB(NOW(), INTERVAL 23 HOUR)),
(606,2026122000000000606,203,203,3,203,0.00,2,NULL,'周阿哲','13900002003','北京市朝阳区测试街 8 号',  '顺丰速运','SF2026122000606',DATE_SUB(NOW(), INTERVAL 11 HOUR),DATE_SUB(NOW(), INTERVAL 21 HOUR)),
(607,2026122000000000607,203,203,3,204,0.00,3,NULL,'陈果果','13900002004','广州市天河区测试巷 6 号',  '中通快递','ZT2026122000607',DATE_SUB(NOW(), INTERVAL 9 HOUR),DATE_SUB(NOW(), INTERVAL 19 HOUR)),
(608,2026122000000000608,203,203,3,205,0.00,3,NULL,'苏小禾','13900002005','上海市徐汇区测试弄 9 号',  '圆通速递','YT2026122000608',DATE_SUB(NOW(), INTERVAL 7 HOUR),DATE_SUB(NOW(), INTERVAL 17 HOUR)),
(609,2026122000000000609,203,203,3,206,0.00,3,NULL,'何一一','13900002006','深圳市南山区测试道 2 号',  '韵达快递','YD2026122000609',DATE_SUB(NOW(), INTERVAL 5 HOUR),DATE_SUB(NOW(), INTERVAL 15 HOUR)),
(610,2026122000000000610,205,205,3,202,0.00,2,NULL,'林小满','13900002002','上海市静安区测试路 3 号 1 室',  '顺丰速运','SF2026122000610',DATE_SUB(NOW(), INTERVAL 5 DAY),DATE_SUB(NOW(), INTERVAL 8 DAY)),
(611,2026122000000000611,205,205,3,203,0.00,3,NULL,'周阿哲','13900002003','北京市朝阳区测试街 8 号',  '中通快递','ZT2026122000611',DATE_SUB(NOW(), INTERVAL 4 DAY),DATE_SUB(NOW(), INTERVAL 7 DAY)),
(612,2026122000000000612,205,205,3,204,0.00,3,NULL,'陈果果','13900002004','广州市天河区测试巷 6 号',  '圆通速递','YT2026122000612',DATE_SUB(NOW(), INTERVAL 4 DAY),DATE_SUB(NOW(), INTERVAL 6 DAY)),
(613,2026122000000000613,205,205,3,205,0.00,3,NULL,'苏小禾','13900002005','上海市徐汇区测试弄 9 号',  '韵达快递','YD2026122000613',DATE_SUB(NOW(), INTERVAL 3 DAY),DATE_SUB(NOW(), INTERVAL 5 DAY)),
(614,2026122000000000614,205,205,3,206,0.00,3,NULL,'何一一','13900002006','深圳市南山区测试道 2 号',  '顺丰速运','SF2026122000614',DATE_SUB(NOW(), INTERVAL 3 DAY),DATE_SUB(NOW(), INTERVAL 4 DAY)),
(615,2026122000000000615,208,208,3,202,0.00,1,NULL,'林小满','13900002002','上海市静安区测试路 3 号 1 室',NULL,NULL,NULL,DATE_SUB(NOW(), INTERVAL 30 HOUR)),
(616,2026122000000000616,208,208,3,203,0.00,1,NULL,'周阿哲','13900002003','北京市朝阳区测试街 8 号',NULL,NULL,NULL,DATE_SUB(NOW(), INTERVAL 26 HOUR)),
(617,2026122000000000617,208,208,3,204,0.00,2,NULL,'陈果果','13900002004','广州市天河区测试巷 6 号',  '中通快递','ZT2026122000617',DATE_SUB(NOW(), INTERVAL 10 HOUR),DATE_SUB(NOW(), INTERVAL 22 HOUR)),
(618,2026122000000000618,208,208,3,205,0.00,3,NULL,'苏小禾','13900002005','上海市徐汇区测试弄 9 号',  '圆通速递','YT2026122000618',DATE_SUB(NOW(), INTERVAL 6 HOUR),DATE_SUB(NOW(), INTERVAL 18 HOUR))
ON DUPLICATE KEY UPDATE order_no=VALUES(order_no),activity_id=VALUES(activity_id),product_id=VALUES(product_id),
  shelter_id=VALUES(shelter_id),user_id=VALUES(user_id),amount=VALUES(amount),status=VALUES(status),
  fail_reason=VALUES(fail_reason),receiver=VALUES(receiver),receiver_phone=VALUES(receiver_phone),
  address=VALUES(address),logistics_company=VALUES(logistics_company),logistics_no=VALUES(logistics_no),
  ship_time=VALUES(ship_time),create_time=VALUES(create_time);

-- ---------------------------------------------------------------------
-- 7. 社区动态 12 条（日常分享/领养反馈/救助求助 + 长文/多图边界）
--    like_count / comment_count 与下方明细严格一致
-- ---------------------------------------------------------------------
INSERT INTO post (id,user_id,content,images_json,city,topic,like_count,comment_count,status,create_time) VALUES
(301,203,'周末去测试救助站做义工，给团子梳毛的时候它一直呼噜呼噜，太治愈了。','["/static/pet/naitang.jpg"]','北京','毛孩子日常',3,2,1,DATE_SUB(NOW(), INTERVAL 9 DAY)),
(302,202,'布丁来我家一周啦！从躲在沙发底到主动睡在我脚边，领养真的是一件双向奔赴的事。','["/static/pet/orange.jpg","/static/pet/naitang.jpg"]','上海','领养日记',4,3,1,DATE_SUB(NOW(), INTERVAL 8 DAY)),
(303,205,'【求助】小区地下车库发现一只疑似猫鼻支的幼猫，已经联系救助站，急需附近志愿者帮忙送医！','["/static/pet/zhima.jpg"]','上海','同城救助',2,1,1,DATE_SUB(NOW(), INTERVAL 7 DAY)),
(304,204,'新手养狗经验：规律作息、定时定量喂食、每天至少两次外出，比买多少玩具都重要。',NULL,'广州','科学养宠',1,0,1,DATE_SUB(NOW(), INTERVAL 6 DAY)),
(305,204,'小七最近学会了捡球！领养反馈：只要耐心陪伴，柯基的活力真的会感染整个家。','["/static/pet/kele.jpg"]','广州','领养日记',3,2,1,DATE_SUB(NOW(), INTERVAL 5 DAY)),
(306,206,'【求助】在城中村看到一只戴项圈的流浪狗，疑似走失，已拍照联系救助站核实。','["/static/pet/xiaohei.jpg"]','深圳','同城救助',0,1,1,DATE_SUB(NOW(), INTERVAL 4 DAY)),
(307,206,'深圳今天降温了，给楼下的流浪猫做了两个保温窝，希望它们能熬过这个冬天。','["/static/pet/doubao.jpg","/static/pet/kele.jpg","/static/pet/orange.jpg"]','深圳','毛孩子日常',2,0,1,DATE_SUB(NOW(), INTERVAL 4 DAY)),
(308,205,'汤圆领养反馈：每天在门口等我下班，布偶猫真的像小尾巴一样黏人。','["/static/pet/naitang.jpg"]','上海','领养日记',1,1,1,DATE_SUB(NOW(), INTERVAL 3 DAY)),
(309,203,CONCAT('【养宠长文】从领养前准备到日常护理的完整清单：', REPEAT('先确认家庭成员是否同意、居住环境是否允许养宠，再准备食盆水碗、猫砂盆或牵引绳、定期免疫驱虫预算以及至少十年的陪伴承诺。遇到行为问题优先正向训练，必要时咨询专业兽医或行为训练师。', 14)),'["/static/pet/orange.jpg","/static/pet/zhima.jpg","/static/pet/doubao.jpg","/static/pet/kele.jpg"]','北京','科学养宠',4,3,1,DATE_SUB(NOW(), INTERVAL 2 DAY)),
(310,202,'【求助】虹口区某小区有两只被遗弃的小猫，已暂时安置在楼梯间，求靠谱领养或中转家庭。','["/static/pet/doubao.jpg"]','上海','同城救助',0,0,1,DATE_SUB(NOW(), INTERVAL 2 DAY)),
(311,204,'公益物资到货啦，周末准备送到救助站，感谢每一位参与公益抢购的爪友。',NULL,'广州','毛孩子日常',1,0,1,DATE_SUB(NOW(), INTERVAL 1 DAY)),
(312,205,'今天带小七和黑豆去草坪社交，两只都很友好，救助站的狗狗越来越开朗了。','["/static/pet/kele.jpg","/static/pet/xiaohei.jpg"]','上海','领养日记',2,1,1,DATE_SUB(NOW(), INTERVAL 1 DAY))
ON DUPLICATE KEY UPDATE user_id=VALUES(user_id),content=VALUES(content),images_json=VALUES(images_json),city=VALUES(city),
  topic=VALUES(topic),like_count=VALUES(like_count),comment_count=VALUES(comment_count),status=VALUES(status),create_time=VALUES(create_time);

INSERT INTO post_like (id,post_id,user_id,create_time) VALUES
(501,301,202,DATE_SUB(NOW(), INTERVAL 8 DAY)),(502,301,203,DATE_SUB(NOW(), INTERVAL 8 DAY)),(503,301,204,DATE_SUB(NOW(), INTERVAL 7 DAY)),
(504,302,202,DATE_SUB(NOW(), INTERVAL 8 DAY)),(505,302,203,DATE_SUB(NOW(), INTERVAL 7 DAY)),(506,302,204,DATE_SUB(NOW(), INTERVAL 7 DAY)),(507,302,205,DATE_SUB(NOW(), INTERVAL 6 DAY)),
(508,303,203,DATE_SUB(NOW(), INTERVAL 6 DAY)),(509,303,205,DATE_SUB(NOW(), INTERVAL 6 DAY)),
(510,304,206,DATE_SUB(NOW(), INTERVAL 5 DAY)),
(511,305,202,DATE_SUB(NOW(), INTERVAL 4 DAY)),(512,305,203,DATE_SUB(NOW(), INTERVAL 4 DAY)),(513,305,206,DATE_SUB(NOW(), INTERVAL 4 DAY)),
(514,307,202,DATE_SUB(NOW(), INTERVAL 3 DAY)),(515,307,205,DATE_SUB(NOW(), INTERVAL 3 DAY)),
(516,308,204,DATE_SUB(NOW(), INTERVAL 2 DAY)),
(517,309,202,DATE_SUB(NOW(), INTERVAL 2 DAY)),(518,309,203,DATE_SUB(NOW(), INTERVAL 2 DAY)),(519,309,204,DATE_SUB(NOW(), INTERVAL 1 DAY)),(520,309,206,DATE_SUB(NOW(), INTERVAL 1 DAY)),
(521,311,205,DATE_SUB(NOW(), INTERVAL 1 DAY)),
(522,312,203,DATE_SUB(NOW(), INTERVAL 1 DAY)),(523,312,204,DATE_SUB(NOW(), INTERVAL 1 DAY))
ON DUPLICATE KEY UPDATE post_id=VALUES(post_id),user_id=VALUES(user_id),create_time=VALUES(create_time);

INSERT INTO post_comment (id,post_id,user_id,parent_id,content,status,create_time) VALUES
(401,301,204,0,'团子真可爱，祝早日找到家～',1,DATE_SUB(NOW(), INTERVAL 8 DAY)),
(402,301,205,401,'同感，已转发给朋友',1,DATE_SUB(NOW(), INTERVAL 8 DAY)),
(403,302,203,0,'布丁适应得真好！',1,DATE_SUB(NOW(), INTERVAL 7 DAY)),
(404,302,205,403,'谢谢关心，它现在很粘人',1,DATE_SUB(NOW(), INTERVAL 7 DAY)),
(405,302,206,0,'领养代替购买，赞',1,DATE_SUB(NOW(), INTERVAL 6 DAY)),
(406,303,202,0,'我也在附近，可以帮忙送物资',1,DATE_SUB(NOW(), INTERVAL 6 DAY)),
(407,305,202,0,'可乐看起来好精神',1,DATE_SUB(NOW(), INTERVAL 4 DAY)),
(408,305,205,407,'是的，每天都要跑两圈',1,DATE_SUB(NOW(), INTERVAL 4 DAY)),
(409,306,204,0,'已联系救助站核实',1,DATE_SUB(NOW(), INTERVAL 3 DAY)),
(410,308,206,0,'奶糖好乖',1,DATE_SUB(NOW(), INTERVAL 2 DAY)),
(411,309,204,0,'长文很有帮助，收藏了',1,DATE_SUB(NOW(), INTERVAL 2 DAY)),
(412,309,205,411,'尤其是饮食那段',1,DATE_SUB(NOW(), INTERVAL 1 DAY)),
(413,309,206,0,'感谢分享',1,DATE_SUB(NOW(), INTERVAL 1 DAY)),
(414,312,202,0,'小七和黑豆都好可爱',1,DATE_SUB(NOW(), INTERVAL 1 DAY))
ON DUPLICATE KEY UPDATE post_id=VALUES(post_id),user_id=VALUES(user_id),parent_id=VALUES(parent_id),content=VALUES(content),
  status=VALUES(status),create_time=VALUES(create_time);

-- 社区举报（待处理 1 条 + 已驳回 1 条，归属 shelter_id=3 供后台治理页展示）
INSERT INTO post_report (id,post_id,reporter_id,shelter_id,reason,status,handle_remark,handler_id,handle_time,create_time) VALUES
(701,306,202,3,'求助内容疑似重复/引流',0,NULL,NULL,NULL,DATE_SUB(NOW(), INTERVAL 3 DAY)),
(702,301,204,3,'疑似广告推广',2,'内容正常，驳回举报',201,DATE_SUB(NOW(), INTERVAL 6 DAY),DATE_SUB(NOW(), INTERVAL 7 DAY))
ON DUPLICATE KEY UPDATE post_id=VALUES(post_id),reporter_id=VALUES(reporter_id),shelter_id=VALUES(shelter_id),
  reason=VALUES(reason),status=VALUES(status),handle_remark=VALUES(handle_remark),handler_id=VALUES(handler_id),
  handle_time=VALUES(handle_time),create_time=VALUES(create_time);

-- ---------------------------------------------------------------------
-- 8. 辅助数据：关注、收藏、消息、日统计
-- ---------------------------------------------------------------------
INSERT INTO follow (id,user_id,follow_user_id,create_time) VALUES
(801,202,203,DATE_SUB(NOW(), INTERVAL 6 DAY)),
(802,202,205,DATE_SUB(NOW(), INTERVAL 5 DAY)),
(803,203,202,DATE_SUB(NOW(), INTERVAL 4 DAY)),
(804,204,205,DATE_SUB(NOW(), INTERVAL 3 DAY)),
(805,205,202,DATE_SUB(NOW(), INTERVAL 2 DAY))
ON DUPLICATE KEY UPDATE user_id=VALUES(user_id),follow_user_id=VALUES(follow_user_id),create_time=VALUES(create_time);

INSERT INTO pet_favorite (id,user_id,pet_id,create_time) VALUES
(801,202,101,DATE_SUB(NOW(), INTERVAL 6 DAY)),
(802,203,106,DATE_SUB(NOW(), INTERVAL 5 DAY)),
(803,204,109,DATE_SUB(NOW(), INTERVAL 4 DAY)),
(804,205,102,DATE_SUB(NOW(), INTERVAL 3 DAY)),
(805,206,112,DATE_SUB(NOW(), INTERVAL 2 DAY))
ON DUPLICATE KEY UPDATE user_id=VALUES(user_id),pet_id=VALUES(pet_id),create_time=VALUES(create_time);

INSERT INTO message (id,user_id,type,title,content,ref_id,is_read,create_time) VALUES
(901,202,'SYSTEM','欢迎来到爪爪星球','让每一份相遇，都成为温暖的开始。',NULL,0,DATE_SUB(NOW(), INTERVAL 20 DAY)),
(902,202,'ADOPTION','领养申请已通过','您的领养申请 ADQA202612200102 已通过审核',102,1,DATE_SUB(NOW(), INTERVAL 6 DAY)),
(903,203,'ADOPTION','领养申请未通过','您的领养申请 ADQA202612200103 未通过：合租环境无法提供独立、稳定的养犬空间。',103,0,DATE_SUB(NOW(), INTERVAL 4 DAY)),
(904,204,'ORDER','您的公益物资已发货','物流单号：ZT2026122000617',617,0,DATE_SUB(NOW(), INTERVAL 10 HOUR)),
(905,205,'INTERACT','有人赞了你的动态','社区发帖员 赞了你的动态',308,0,DATE_SUB(NOW(), INTERVAL 2 DAY)),
(906,206,'SYSTEM','欢迎来到爪爪星球','请文明发帖，共同维护温暖的社区氛围。',NULL,1,DATE_SUB(NOW(), INTERVAL 10 DAY))
ON DUPLICATE KEY UPDATE user_id=VALUES(user_id),type=VALUES(type),title=VALUES(title),content=VALUES(content),
  ref_id=VALUES(ref_id),is_read=VALUES(is_read),create_time=VALUES(create_time);

-- 3 号站近 30 天日统计（供工作台趋势图 / 大数据量渲染）
INSERT INTO daily_stat (shelter_id,stat_date,new_pets,new_applications,adopted,new_orders,page_views)
SELECT 3, DATE_SUB(CURDATE(), INTERVAL n DAY), n % 3, 1 + n % 4, n % 2, n % 5, 200 + n * 11
FROM (
  WITH RECURSIVE seq AS (SELECT 0 AS n UNION ALL SELECT n + 1 FROM seq WHERE n < 29)
  SELECT n FROM seq
) t
ON DUPLICATE KEY UPDATE new_pets=VALUES(new_pets),new_applications=VALUES(new_applications),adopted=VALUES(adopted),
  new_orders=VALUES(new_orders),page_views=VALUES(page_views);

-- ---------------------------------------------------------------------
-- 9. 注入结果自检
-- ---------------------------------------------------------------------
SELECT 'shelter' AS tbl, COUNT(*) AS rows_cnt FROM shelter WHERE id IN (1,2,3)
UNION ALL SELECT 'user', COUNT(*) FROM `user` WHERE id IN (201,202,203,204,205,206)
UNION ALL SELECT 'pet(shelter=3)', COUNT(*) FROM pet WHERE shelter_id=3
UNION ALL SELECT 'adoption_application', COUNT(*) FROM adoption_application WHERE shelter_id=3
UNION ALL SELECT 'application_timeline', COUNT(*) FROM application_timeline WHERE application_id BETWEEN 101 AND 110
UNION ALL SELECT 'mall_product(shelter=3)', COUNT(*) FROM mall_product WHERE shelter_id=3
UNION ALL SELECT 'flash_activity(shelter=3)', COUNT(*) FROM flash_activity WHERE shelter_id=3
UNION ALL SELECT 'mall_order(shelter=3)', COUNT(*) FROM mall_order WHERE shelter_id=3
UNION ALL SELECT 'post(QA)', COUNT(*) FROM post WHERE id BETWEEN 301 AND 312
UNION ALL SELECT 'post_like(QA)', COUNT(*) FROM post_like WHERE post_id BETWEEN 301 AND 312
UNION ALL SELECT 'post_comment(QA)', COUNT(*) FROM post_comment WHERE post_id BETWEEN 301 AND 312
UNION ALL SELECT 'post_report(shelter=3)', COUNT(*) FROM post_report WHERE shelter_id=3;
