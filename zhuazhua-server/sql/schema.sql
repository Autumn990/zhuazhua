CREATE DATABASE IF NOT EXISTS zhuazhua DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE zhuazhua;
SET NAMES utf8mb4;

DROP TABLE IF EXISTS user_address, audit_log, post_report, post_comment, post_like, post, follow, daily_stat, mq_consume_log,
  mall_order, supply_order, flash_activity, mall_product, application_timeline, adoption_application, adoption_notice,
  pet_favorite, pet_submission, pet, message, sign_in, `user`, shelter;

CREATE TABLE shelter (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(64) NOT NULL COMMENT '救助站名称',
  logo VARCHAR(255), intro VARCHAR(1000),
  address VARCHAR(255), phone VARCHAR(20), business_hours VARCHAR(64),
  cert_status TINYINT NOT NULL DEFAULT 0 COMMENT '0未认证 1审核中 2已认证',
  cert_image VARCHAR(255),
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) COMMENT '救助站';

CREATE TABLE `user` (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  username VARCHAR(32) NULL,
  phone VARCHAR(11) NULL,
  password_hash VARCHAR(100) NULL,
  nickname VARCHAR(32) NOT NULL, avatar VARCHAR(255),
  gender TINYINT DEFAULT 0 COMMENT '0未知 1男 2女',
  city VARCHAR(32), bio VARCHAR(200),
  role VARCHAR(20) NOT NULL DEFAULT 'USER' COMMENT 'USER / SHELTER_ADMIN / PLATFORM_ADMIN',
  shelter_id BIGINT NULL COMMENT '管理员所属救助站',
  points INT NOT NULL DEFAULT 0,
  status TINYINT NOT NULL DEFAULT 1,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_username (username), UNIQUE KEY uk_phone (phone), KEY idx_shelter (shelter_id)
) COMMENT '用户';

CREATE TABLE sign_in (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL, sign_date DATE NOT NULL,
  continuous_days INT NOT NULL DEFAULT 1, points_gain INT NOT NULL DEFAULT 5,
  UNIQUE KEY uk_user_date (user_id, sign_date)
) COMMENT '每日签到';

CREATE TABLE message (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL, type VARCHAR(20) NOT NULL COMMENT 'SYSTEM/ADOPTION/ORDER/INTERACT',
  title VARCHAR(100) NOT NULL, content VARCHAR(500), ref_id BIGINT,
  is_read TINYINT NOT NULL DEFAULT 0,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_user_read (user_id, is_read),
  KEY idx_user_time (user_id, create_time, id)
) COMMENT '消息中心';

CREATE TABLE pet (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  shelter_id BIGINT NOT NULL, name VARCHAR(32) NOT NULL,
  species VARCHAR(16) NOT NULL COMMENT '猫/狗/其他', breed VARCHAR(32),
  gender TINYINT NOT NULL DEFAULT 0, age_month INT, size VARCHAR(8) COMMENT '小/中/大',
  vaccinated TINYINT DEFAULT 0, neutered TINYINT DEFAULT 0, dewormed TINYINT DEFAULT 0,
  health VARCHAR(200), personality VARCHAR(200), story VARCHAR(2000),
  cover VARCHAR(255), images_json VARCHAR(2000),
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0待领养 1审核中 2已领养 3已下架',
  owner_user_id BIGINT NULL COMMENT '发布人（个人送养）',
  source TINYINT NOT NULL DEFAULT 0 COMMENT '0救助站 1个人送养',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_shelter_status (shelter_id, status), KEY idx_filter (species, gender, status),
  KEY idx_status_time (status, create_time, id)
) COMMENT '宠物档案';

CREATE TABLE pet_submission (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL COMMENT '发布人',
  city VARCHAR(32) COMMENT '发布人所在城市',
  name VARCHAR(32) NOT NULL, species VARCHAR(16) NOT NULL COMMENT '猫/狗/其他', breed VARCHAR(32),
  gender TINYINT NOT NULL DEFAULT 0, age_month INT, size VARCHAR(8) COMMENT '小/中/大',
  vaccinated TINYINT DEFAULT 0, neutered TINYINT DEFAULT 0, dewormed TINYINT DEFAULT 0,
  health VARCHAR(200), personality VARCHAR(200), story VARCHAR(2000),
  cover VARCHAR(255), images_json VARCHAR(2000),
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0待审核 1已通过 2已驳回 3已撤回',
  reject_reason VARCHAR(500), reviewer_id BIGINT, review_time DATETIME,
  shelter_id BIGINT COMMENT '通过后归属救助站', pet_id BIGINT COMMENT '生成的宠物档案ID',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_user_status (user_id, status), KEY idx_status_time (status, create_time)
) COMMENT '用户送养申请';

CREATE TABLE adoption_notice (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  shelter_id BIGINT NOT NULL, version_no INT NOT NULL,
  content TEXT NOT NULL, status TINYINT NOT NULL DEFAULT 0 COMMENT '0草稿 1已发布 2历史',
  publish_time DATETIME,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_shelter_ver (shelter_id, version_no)
) COMMENT '领养须知';

CREATE TABLE adoption_application (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  app_no VARCHAR(32) NOT NULL, pet_id BIGINT NOT NULL, shelter_id BIGINT NOT NULL, user_id BIGINT NOT NULL,
  real_name VARCHAR(32), phone VARCHAR(11), city VARCHAR(32), occupation VARCHAR(32),
  housing VARCHAR(32), has_experience TINYINT, family_agree TINYINT, reason VARCHAR(1000),
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0待审核 1通过 2驳回 3已取消',
  reject_reason VARCHAR(500), reviewer_id BIGINT, review_time DATETIME,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_app_no (app_no), KEY idx_shelter_status (shelter_id, status), KEY idx_user (user_id), KEY idx_pet (pet_id)
) COMMENT '领养申请';

CREATE TABLE application_timeline (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  application_id BIGINT NOT NULL, node VARCHAR(32) NOT NULL, remark VARCHAR(300),
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, KEY idx_app (application_id)
) COMMENT '申请进度时间线';

CREATE TABLE mall_product (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  shelter_id BIGINT NOT NULL, name VARCHAR(64) NOT NULL,
  category VARCHAR(16) NOT NULL COMMENT '宠物粮/驱虫药/保暖窝/其他',
  price DECIMAL(10,2) NOT NULL DEFAULT 0, cover VARCHAR(255), images_json VARCHAR(2000), detail TEXT,
  stock INT NOT NULL DEFAULT 100 COMMENT '可售库存',
  sales INT NOT NULL DEFAULT 0 COMMENT '累计销量',
  status TINYINT NOT NULL DEFAULT 1 COMMENT '0下架 1上架',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_shelter (shelter_id),
  KEY idx_status_sales (status, sales, id)
) COMMENT '公益商品';

CREATE TABLE flash_activity (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  shelter_id BIGINT NOT NULL, product_id BIGINT NOT NULL, title VARCHAR(64) NOT NULL,
  flash_price DECIMAL(10,2) NOT NULL DEFAULT 0,
  total_stock INT NOT NULL, stock INT NOT NULL, limit_per_user INT NOT NULL DEFAULT 1,
  start_time DATETIME NOT NULL, end_time DATETIME NOT NULL,
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0未发布 1已发布 2已关闭',
  warmed_up TINYINT NOT NULL DEFAULT 0,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_shelter (shelter_id), KEY idx_time (start_time, end_time)
) COMMENT '抢购活动';

CREATE TABLE mall_order (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  order_no BIGINT NOT NULL, activity_id BIGINT NOT NULL, product_id BIGINT NOT NULL,
  shelter_id BIGINT NOT NULL, user_id BIGINT NOT NULL,
  amount DECIMAL(10,2) NOT NULL DEFAULT 0,
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0异步生成中 1待发货 2已发货 3已完成 4失败 5待支付 6已取消',
  active_flag TINYINT AS (IF(status IN (4, 6), NULL, 1)) STORED COMMENT '有效单唯一标记(4失败/6取消为NULL)',
  fail_reason VARCHAR(200),
  receiver VARCHAR(32), receiver_phone VARCHAR(11), address VARCHAR(255),
  logistics_company VARCHAR(32), logistics_no VARCHAR(64), ship_time DATETIME,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_order_no (order_no),
  UNIQUE KEY uk_activity_user (activity_id, user_id, active_flag) COMMENT '一人一单最终兜底（取消/失败可重抢）',
  KEY idx_user (user_id), KEY idx_shelter_status (shelter_id, status),
  KEY idx_status_time (status, create_time)
) COMMENT '公益订单';

CREATE TABLE supply_order (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  order_no BIGINT NOT NULL,
  product_id BIGINT NOT NULL,
  shelter_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  quantity INT NOT NULL DEFAULT 1,
  unit_price DECIMAL(10,2) NOT NULL DEFAULT 0,
  amount DECIMAL(10,2) NOT NULL DEFAULT 0,
  status TINYINT NOT NULL DEFAULT 1 COMMENT '0待支付 1待发货 2已发货 3已完成 4已取消',
  receiver VARCHAR(32), receiver_phone VARCHAR(11), address VARCHAR(255),
  logistics_company VARCHAR(32), logistics_no VARCHAR(64), ship_time DATETIME,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_order_no (order_no),
  KEY idx_user (user_id), KEY idx_shelter_status (shelter_id, status), KEY idx_product (product_id),
  KEY idx_status_time (status, create_time)
) COMMENT '宠物用品售卖订单';

CREATE TABLE mq_consume_log (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  message_id VARCHAR(64) NOT NULL, status TINYINT NOT NULL DEFAULT 0 COMMENT '0处理中 1成功 2失败',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_msg (message_id)
) COMMENT 'MQ消费幂等表';

CREATE TABLE post (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL, content VARCHAR(2000) NOT NULL, images_json VARCHAR(2000),
  city VARCHAR(32), topic VARCHAR(32),
  like_count INT NOT NULL DEFAULT 0, comment_count INT NOT NULL DEFAULT 0,
  status TINYINT NOT NULL DEFAULT 1 COMMENT '0已下架 1正常',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_user (user_id), KEY idx_city_time (city, create_time),
  KEY idx_status_time (status, create_time)
) COMMENT '社区动态';

CREATE TABLE post_like (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  post_id BIGINT NOT NULL, user_id BIGINT NOT NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_post_user (post_id, user_id)
) COMMENT '点赞';

CREATE TABLE post_comment (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  post_id BIGINT NOT NULL, user_id BIGINT NOT NULL, parent_id BIGINT NOT NULL DEFAULT 0,
  content VARCHAR(500) NOT NULL, status TINYINT NOT NULL DEFAULT 1,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, KEY idx_post (post_id)
) COMMENT '评论';

CREATE TABLE follow (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL, follow_user_id BIGINT NOT NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_follow (user_id, follow_user_id),
  KEY idx_follow_target (follow_user_id, id)
) COMMENT '关注';

CREATE TABLE post_report (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  post_id BIGINT NOT NULL, reporter_id BIGINT NOT NULL, shelter_id BIGINT NOT NULL COMMENT '治理归属救助站',
  reason VARCHAR(200) NOT NULL, status TINYINT NOT NULL DEFAULT 0 COMMENT '0待处理 1已下架 2已驳回',
  handle_remark VARCHAR(300), handler_id BIGINT, handle_time DATETIME,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_shelter_status (shelter_id, status),
  KEY idx_post_reporter (post_id, reporter_id, status)
) COMMENT '违规举报';

CREATE TABLE daily_stat (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  shelter_id BIGINT NOT NULL, stat_date DATE NOT NULL,
  new_pets INT NOT NULL DEFAULT 0, new_applications INT NOT NULL DEFAULT 0,
  adopted INT NOT NULL DEFAULT 0, new_orders INT NOT NULL DEFAULT 0, page_views INT NOT NULL DEFAULT 0,
  UNIQUE KEY uk_shelter_date (shelter_id, stat_date)
) COMMENT '日统计';

CREATE TABLE pet_favorite (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL, pet_id BIGINT NOT NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_pet (user_id, pet_id),
  KEY idx_user (user_id)
) COMMENT '宠物收藏';

CREATE TABLE IF NOT EXISTS audit_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    trace_id VARCHAR(64) DEFAULT NULL,
    operator_id BIGINT DEFAULT NULL,
    role VARCHAR(32) DEFAULT NULL,
    shelter_id BIGINT DEFAULT NULL,
    action VARCHAR(64) NOT NULL,
    target VARCHAR(128) DEFAULT NULL,
    detail VARCHAR(500) DEFAULT NULL,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    KEY idx_audit_time (create_time),
    KEY idx_audit_operator (operator_id, create_time),
    KEY idx_audit_action (action)
) COMMENT '敏感操作审计日志';

CREATE TABLE IF NOT EXISTS user_address (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  receiver VARCHAR(32) NOT NULL COMMENT '收货人姓名',
  receiver_phone VARCHAR(11) NOT NULL COMMENT '收货手机号',
  address VARCHAR(128) NOT NULL COMMENT '详细收货地址',
  tag VARCHAR(16) DEFAULT NULL COMMENT '标签：家/公司/学校等',
  is_default TINYINT NOT NULL DEFAULT 0 COMMENT '1默认地址 0普通',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_user_default (user_id, is_default, id)
) COMMENT '用户收货地址簿';
