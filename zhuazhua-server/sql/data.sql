USE zhuazhua;
SET NAMES utf8mb4;

INSERT INTO shelter (id,name,intro,address,phone,business_hours,cert_status) VALUES
(1,'阳光流浪动物救助站','专注流浪猫狗救助、医疗、康复与领养的公益救助站。','上海市浦东新区阳光路88号','02112345678','09:00-18:00',2),
(2,'暖心宠物之家','演示用第二救助站，用于验证数据隔离。','上海市徐汇区暖心路6号','02187654321','10:00-17:00',2);

INSERT INTO `user` (id,username,phone,nickname,avatar,gender,city,bio,role,shelter_id,points) VALUES
(1,'admin1','13800000001','阳光站管理员','/static/avatar/admin1.png',0,'上海','阳光流浪动物救助站','SHELTER_ADMIN',1,0),
(2,'admin2','13800000002','暖心站管理员','/static/avatar/admin2.png',0,'上海','暖心宠物之家','SHELTER_ADMIN',2,0),
(3,'xiaonuan','13800000003','爪爪小暖','/static/avatar/u3.png',2,'上海','爱猫人士，想领养一只小橘猫','USER',NULL,20),
(4,'ajie','13800000004','铲屎官阿杰','/static/avatar/u4.png',1,'上海','养狗三年','USER',NULL,10),
(5,'xiaomili','13800000005','小米粒','/static/avatar/u5.png',2,'北京','动物保护志愿者','USER',NULL,0);

INSERT INTO pet (id,shelter_id,name,species,breed,gender,age_month,size,vaccinated,neutered,dewormed,health,personality,story,cover,images_json,status) VALUES
(1,1,'橘子','猫','中华田园猫',1,8,'中',1,0,1,'健康，已驱虫','亲人、爱撒娇','橘子是在小区车库被发现的幼猫，现在已经恢复得很好。','/static/pet/orange.jpg','["/static/pet/orange.jpg"]',0),
(2,1,'奶糖','猫','英短',2,12,'中',1,1,1,'健康，已绝育','温顺、安静','奶糖原本是被遗弃的家猫，性格十分温柔。','/static/pet/naitang.jpg','["/static/pet/naitang.jpg"]',0),
(3,1,'豆包','狗','柯基串串',1,18,'中',1,1,1,'健康','活泼、爱玩','豆包热爱奔跑，适合有院子或经常外出的家庭。','/static/pet/doubao.jpg','["/static/pet/doubao.jpg"]',0),
(4,1,'可乐','狗','拉布拉多',1,24,'大',1,1,1,'健康','聪明、友善','可乐曾是导盲犬训练中途退役的狗狗。','/static/pet/kele.jpg','["/static/pet/kele.jpg"]',0),
(5,1,'芝麻','猫','玳瑁猫',2,6,'小',1,0,1,'轻微猫鼻支，已治疗','胆小、慢热','芝麻怕生，需要有耐心的主人。','/static/pet/zhima.jpg','["/static/pet/zhima.jpg"]',0),
(6,2,'小黑','狗','中华田园犬',1,30,'中',1,1,1,'健康','忠诚','暖心之家的演示宠物，用于验证隔离。','/static/pet/xiaohei.jpg','["/static/pet/xiaohei.jpg"]',0);

INSERT INTO adoption_notice (shelter_id,version_no,content,status,publish_time) VALUES
(1,1,'1. 领养人需年满 20 周岁，有稳定收入与固定住所。\n2. 承诺不遗弃、不转赠、不买卖，终身负责。\n3. 按期免疫、绝育，接受救助站回访。\n4. 提交申请后将在 3 个工作日内审核。',1,NOW()),
(2,1,'暖心宠物之家领养须知 v1（演示）。',1,NOW());

INSERT INTO mall_product (id,shelter_id,name,category,price,cover,detail,status) VALUES
(1,1,'公益宠物粮 2kg','宠物粮',29.90,'/static/prod/food.jpg','营养均衡的公益补贴猫狗粮。',1),
(2,1,'体内外驱虫药','驱虫药',19.90,'/static/prod/deworm.jpg','适用于猫狗的驱虫药。',1),
(3,1,'冬季保暖宠物窝','保暖窝',39.90,'/static/prod/bed.jpg','加厚保暖，帮助流浪动物过冬。',1),
(4,2,'暖心猫砂','其他',9.90,'/static/prod/litter.jpg','演示商品。',1);

INSERT INTO flash_activity (id,shelter_id,product_id,title,flash_price,total_stock,stock,limit_per_user,start_time,end_time,status) VALUES
(1,1,1,'公益宠物粮限时抢',0.00,100,100,1,DATE_SUB(NOW(),INTERVAL 1 DAY),DATE_ADD(NOW(),INTERVAL 30 DAY),1),
(2,1,2,'驱虫药公益补贴',0.00,50,50,1,DATE_SUB(NOW(),INTERVAL 1 DAY),DATE_ADD(NOW(),INTERVAL 30 DAY),1),
(3,1,3,'冬季保暖窝抢购',9.90,30,30,1,DATE_ADD(NOW(),INTERVAL 1 DAY),DATE_ADD(NOW(),INTERVAL 7 DAY),1),
(4,2,4,'暖心猫砂（演示）',0.00,20,20,1,DATE_SUB(NOW(),INTERVAL 1 DAY),DATE_ADD(NOW(),INTERVAL 30 DAY),1);

INSERT INTO post (id,user_id,content,images_json,city,topic,like_count,comment_count) VALUES
(1,3,'今天去阳光救助站看了橘子，真的好亲人，想带它回家！','["/static/pet/orange.jpg"]','上海','领养日记',2,2),
(2,4,'分享一下新手养狗的经验：规律作息和耐心最重要。',NULL,'上海','养宠经验',1,0),
(3,5,'周末志愿者活动招募：流浪猫喂养与清洁。',NULL,'北京','公益活动',0,0);

INSERT INTO post_like (post_id,user_id) VALUES (1,4),(1,5),(2,3);
INSERT INTO post_comment (post_id,user_id,content) VALUES (1,4,'橘子好可爱！'),(1,5,'加油，祝你顺利领养～');
INSERT INTO follow (user_id,follow_user_id) VALUES (3,4),(3,5),(4,5);
INSERT INTO post_report (post_id,reporter_id,shelter_id,reason) VALUES (3,3,1,'疑似广告引流');

INSERT INTO message (user_id,type,title,content) VALUES
(3,'SYSTEM','欢迎来到爪爪星球','让每一份相遇，都成为温暖的开始。'),
(3,'INTERACT','有人赞了你的动态','铲屎官阿杰赞了你的动态');

INSERT INTO daily_stat (shelter_id,stat_date,new_pets,new_applications,adopted,new_orders,page_views)
SELECT 1, DATE_SUB(CURDATE(), INTERVAL n DAY), n%3, 2+n%5, n%2, 3+n%7, 100+n*7
FROM (SELECT a.N + b.N*10 AS n FROM
 (SELECT 0 N UNION SELECT 1 UNION SELECT 2 UNION SELECT 3 UNION SELECT 4 UNION SELECT 5 UNION SELECT 6 UNION SELECT 7 UNION SELECT 8 UNION SELECT 9) a,
 (SELECT 0 N UNION SELECT 1 UNION SELECT 2) b) t WHERE n < 30;
