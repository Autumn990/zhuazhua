# 爪爪星球（ZhuaZhua Planet）全业务系统测试报告

- 报告时间：2026-12-20
- 测试方式：接口自动化 + 无头 Chrome UI 验证 + 响应式检查 + 构建/单测
- 测试环境：JDK 17、Spring Boot 2.7.18（8081）、MySQL 8.0（`zhuazhua`）、Redis（Lua 抢购）、RabbitMQ；前端 Vite：web 5173 / admin 5174 / mp 5175
- 测试数据脚本：`zhuazhua-server/sql/test_data.sql`
- 测试产物：`qa/api_test.mjs`、`qa/ui_test.mjs`、`qa/ui_responsive.mjs`、`qa/api_results.json`、`qa/ui_results.json`、`qa/ui_responsive.json`、`qa/*.log`、`qa/screenshots/`
- 约束执行：全流程未修改任何业务源码与原有 `schema.sql`/`data.sql`；QA 数据全部落在独立 3 号救助站（`shelter_id=3`）和独立 ID 段，不复用、不污染既有 1/2 号站数据与原有 23 个单测断言。

---

## 一、结论摘要

| 维度 | 结果 |
|---|---|
| API 自动化 | 共 201 项：**PASS 176 / FAIL 17 / INFO 8** |
| 浏览器 UI（51 页面 + 9 交互） | 51 个页面均无裂图、无横向溢出、无真实 Console error（仅 favicon 404）；交互出现问题见缺陷清单 |
| 响应式（15 页面 × 2 视口 = 30 项） | 仅 `admin-orders-1024`、`admin-stats-1024` 有 6px 横向溢出；web 1280/1024、MP 360/320 全部正常 |
| 后端单测 | 4 个测试类 **23/23 通过**（AuthIsolationTests 5、AuditFixesTests 3、FlashSaleTests 10、BusinessApiTests 5） |
| 前端构建 | web / admin / mp `npm run build` 全部成功（admin 有 chunk >500kB 警告） |
| 测试数据幂等性 | 连续执行 `test_data.sql` 两次，各表条数一致、可重复登录 |
| 主要风险 | 3 个 P0：并发点赞死锁 500 且计数不一致、已关闭活动可预热并抢购下单、上传文件 `/files/**` 404；另有 5 组 P1 |

**结论：当前版本不建议直接发布。** 核心链路（领养、订单、抢购正常路径、社区点赞/评论/发帖、后台 CRUD、RBAC 与租户隔离）基本可用，但存在可稳定复现的并发死锁、活动状态机失效、上传资源不可访问、输入异常统一 500 等阻断/严重缺陷。按约定，本报告提交后**等待你确认修复范围与方案，再统一修改并回归**。

---

## 二、第一阶段：测试数据注入汇总

### 2.1 脚本与幂等设计

- 脚本：`zhuazhua-server/sql/test_data.sql`（MySQL 8，依赖已导入 `schema.sql` + `data.sql`）
- 隔离：新增 3 号救助站「爪爪星球测试救助站」（`shelter.id=3`，`cert_status=2`）；账号 ID 201-206，宠物 101-118，申请 101-110，时间线 1101-1127，商品 201-208，活动 201-208，订单 601-618，动态 301-312，评论 401-414，点赞 501-523，举报 701-702，关注/收藏 801-805，消息 901-906。
- 幂等：脚本先按上述 ID 段与归属范围 `DELETE` 后 `INSERT ... ON DUPLICATE KEY UPDATE`，可反复执行；两次执行后自检条数一致。
- 密码：QA 账号统一使用 Hutool `BCrypt.hashpw` 生成的 BCrypt 哈希（`$2a$10$...`，60 位），明文统一为 **`Zz123456`**，已完成 `BCrypt.checkpw` 校验与真实登录验证。
- 说明：既有种子用户 `data.sql` 中 `password_hash=NULL`，仍可用默认密码 `123456` 首次登录并自动补写哈希（已实测 admin1 / 13800000003 登录成功）。

### 2.2 各表注入条数（以数据库实测为准）

| 表 | 3 号站 / QA 数据条数 | 说明 |
|---|---:|---|
| `shelter` | 1 | id=3 测试救助站 |
| `user` | 6 | id 201-206 |
| `pet` | 18 | id 101-118，覆盖猫/狗/兔鼠等、全部状态 0/1/2/3；含超长简介与 9 图边界宠物 118「小满」 |
| `adoption_application` | 10 | id 101-110：待审核×3、已通过×3、已驳回×2、已取消×2 |
| `application_timeline` | 27 | 与 10 条申请关联 |
| `adoption_notice` | 2 | 103 历史版本(status=2)、104 当前版本(status=1) |
| `mall_product` | 8 | id 201-208，含下架商品 206(status=0) |
| `flash_activity` | 8 | id 201-208，覆盖 0% / 进行中 / 40% / 62.5% / 66.7% / 100% / 未发布 / 未开始 / 已结束 / 已关闭 |
| `mall_order` | 18 | id 601-618：待发货 4 / 已发货 4 / 已完成 10；与活动已筹库存严格一致 |
| `post` | 12 | id 301-312，日常分享/领养反馈/救助求助/长文，含 4 图长文 309 |
| `post_like` | 23 | id 501-523 |
| `post_comment` | 14 | id 401-414，含二级回复 |
| `post_report` | 2 | id 701 待处理 / 702 已驳回 |
| `follow` | 5 | id 801-805 |
| `pet_favorite` | 5 | id 801-805 |
| `message` | 6 | id 901-906 |
| `daily_stat` | 30 | 3 号站近 30 天 |

- 图片 URL 全部复用仓库中真实存在的 `/static/pet/*.jpg`、`/static/prod/*.jpg`、`/static/logo/*.png`；UI 51 页实测 **0 张裂图**。

### 2.3 可直接登录的账号清单

| 角色 | 用户名 | 手机号 | 密码 / 登录方式 | 昵称 | 说明 |
|---|---|---|---|---|---|
| 管理员 | `test_admin` | 13900002001 | `Zz123456`（用户名密码登录） | 测试站管理员 | `SHELTER_ADMIN`，shelter_id=3 |
| 普通用户（领养人） | `test_adopter` | 13900002002 | `Zz123456` | 领养测试员 | USER |
| 普通用户（发帖人） | `test_poster` | 13900002003 | `Zz123456` | 社区发帖员 | USER |
| 普通用户（捐赠人） | `test_donor` | 13900002004 | `Zz123456` | 公益捐赠人 | USER |
| 普通用户（志愿者） | `test_volunteer` | 13900002005 | `Zz123456` | 救助志愿者 | USER |
| 普通用户（边界测试） | `test_boundary` | 13900002006 | `Zz123456` | 边界测试员 | USER |
| 既有管理员 | `admin1` | 13800000001 | 默认 `123456`（首次登录自动补哈希） | — | 1 号站，仅见本站数据 |
| 既有管理员 | `admin2` | 13800000002 | 默认 `123456` | — | 2 号站 |
| 既有普通用户 | — | 13800000003~13800000005 | 手机验证码登录，验证码固定 `123456` | — | `data.sql` 演示账号 |

---

## 三、第二阶段：测试覆盖清单（按模块）

### 3.1 认证与 RBAC（A01-A21，全部 ✅）

| 结果 | 用例 |
|---|---|
| ✅ | 管理员用户名+BCrypt 密码登录；普通用户用户名密码登录；错误密码不泄露账号存在性；不存在账号 400；手机验证码登录与错误验证码 400；发送验证码非法手机号 400 |
| ✅ | 图形验证码接口返回 captchaId+Base64；注册成功、错误图形验证码拒绝、两次密码不一致拒绝、重复用户名拒绝 |
| ✅ | 无 Token / 非法 Token 访问 `/api/user/me` 返回 401；登出后 Token 立即失效 401；手机号脱敏 |
| ✅ | 普通用户越权访问 `GET /admin/pets`、`GET /admin/dashboard`、`POST /admin/pets` 均返回 **403**；21 个 QA/既有账号登录角色正确 |

### 3.2 后台工作台 / 统计 / 设置 / 用户（D01-D10，全部 ✅）

| 结果 | 用例 |
|---|---|
| ✅ | 工作台 KPI 字段完整，数值与测试数据一致（total=17、待领养=11、已领养=3、待审=3、举报=1、进行中活动=4）；趋势 days=30 返回 30 条含今日；days 边界钳制（0→1、999→90）；类别分布聚合正确 |
| ✅ | 往来用户列表 5 人且手机号脱敏；关键词筛选生效 |
| ✅ | 3 号站救助站资料读取；admin1 仅读到 1 号站资料（租户隔离）；提交认证材料空材料被拒 |

### 3.3 宠物列表 / 筛选 / 详情（P01-P14：11 ✅ / 2 ❌ / 1 部分）

| 结果 | 用例 |
|---|---|
| ✅ | 默认排除已下架 P01；按物种 P03、物种+性别 P04、物种+性别+绝育+年龄区间 P05 组合筛选；关键词搜索 P06、无结果空列表 P07；分页每页 5 条无重复 P08；详情完整字段含多图 P09；已下架详情 404 P10；不存在宠物 404 P11；须知 v2 版本 P13；不存在救助站须知 404 P14 |
| ❌ | **P02** C 端 `GET /api/pets?status=3` 可读到已下架宠物 113 |
| ❌ | **P12** `GET /api/pets/abc` 返回 500（应为 4xx） |

### 3.4 领养申请全流程（AD01-AD31：30 ✅ / 1 ❌）

| 结果 | 用例 |
|---|---|
| ✅ | 提交申请校验：手机号格式错误 400、必填为空 400、家人未同意拒绝、未登录 401、宠物不存在 404、已下架宠物 404 |
| ✅ | 提交成功并联动宠物 0→1；同用户重复申请 409；他人申请审核中宠物 409（并发锁宠）；我的申请列表含宠物名；申请详情含时间线与进度 |
| ✅ | 越权隔离：他人申请详情/撤回 404；跨站管理员审核 404（AD17） |
| ✅ | 撤回：本人撤回待审核成功且宠物回到待领养 0；重复撤回 409；他人不可撤回 404 |
| ✅ | 审核通过：申请→1、宠物→2、时间线新增、重复审核 409；审核驳回：原因必填 400、申请→2、宠物回 0、重复驳回 409 |
| ✅ | 后台申请列表按状态/申请人关键词筛选；后台详情含时间线；不存在申请 404；admin1 仅见本站 5 只宠物；跨站宠物详情 404；按已下架筛选可查到 113 |
| ❌ | **AD30** 后台 `/admin/pets/page` 默认 total=17，未包含已下架宠物（应为 18） |

### 3.5 公益物资 / 抢购 / 订单（M01-M40：26 ✅ / 5 ❌ / 4 INFO）

| 结果 | 用例 |
|---|---|
| ✅ | 商品列表仅上架商品 M01；分类筛选 M02；关键词搜索 M03；不存在商品 404 M05 |
| ✅ | 活动列表仅已发布 M06；阶段与剩余库存正确 M07；进度百分比 0%/40%/100%/62.5%/66.7% 与订单数一致 M08；已关闭活动 C 端详情 404 M09；不存在活动 404 M10 |
| ✅ | 后台订单 total=18 M11；状态筛选 4/4/10 M12；收货人搜索 M13；分页 M14；详情字段与脱敏手机号 M15；admin1 跨站隔离 M16 |
| ✅ | 发货校验：缺物流单号 400、跨站 404、发货成功状态→2、重复发货 409 |
| ✅ | 确认收货：非本人 409、本人确认→3、重复 409；C 端订单详情仅本人可见 M23 |
| ✅ | 抢购监控初始值 M24；未预热 NOT_WARMED M25；跨站预热 404 M26；预热 201 后 Redis 库存=10 M27；抢购返回 ASYNC_PROCESSING M28；MQ 异步完成轮询 PENDING_SHIP M29；Redis/DB 库存与订单数一致 9/9/1 M30；一人一单 LIMITED M31；活动开始后重复预热 409 M33；已预热不可编辑 409 M34；未登录抢购 401 M40 |
| ❌ | **M04** 已下架商品 206 详情可被 C 端访问 |
| ❌ | **M15b** 订单 JSON 嵌套 `order.orderNo` 超出 JS 安全整数（`2026122000000000601` 解析成 `2026122000000000500`） |
| ❌ | **M32** 抢购 `receiverPhone=12345` 非法手机号未校验，仍返回 ASYNC_PROCESSING |
| ❌ | **M37** 已关闭活动 206 仍可预热、可抢购成功并生成订单（poll=PENDING_SHIP） |
| ❌ | **M39** 不存在活动 999999 抢购返回 `code=200, data.state=NOT_WARMED` |
| ℹ️ | M35 关闭已预热活动返回 200；M36 预热已关闭活动 206 返回 200；M38 监控快照 |

### 3.6 后台商品 / 活动 CRUD（CRUD01-CRUD13，全部 ✅）

| 结果 | 用例 |
|---|---|
| ✅ | 新增商品空名称 400、负价格 400、成功归属当前站；编辑商品并检索；跨站编辑 404、跨站搜索不可见 |
| ✅ | 新增活动结束早于开始 400、库存为 0 校验 400、引用非本站商品被拒、成功创建为未发布；编辑未预热活动成功；跨站活动详情 404；预热不存在活动 404 |

### 3.7 社区动态 / 评论 / 点赞 / 关注 / 举报（C01-C38：29 ✅ / 5 ❌ / 1 INFO）

| 结果 | 用例 |
|---|---|
| ✅ | 动态流分页 total=15 无重复 C01；带 city 参数筛选全部匹配 C03；关注流仅关注对象 C04；游客关注流空列表 C05；详情 images/作者 C06；不存在动态 404 C07 |
| ✅ | 未登录发帖 401；空白内容/超 2000 字/超 9 图均 400；发帖成功且作者/城市/多图正确 C13 |
| ✅ | 评论列表分页 C14；发表评论动态 commentCount 实时 +1 C15；回复评论 C16；空内容/超 500 字/不存在动态 404 C17-C19；删除自己评论、重复删除 404、他人评论 404、作者删除回复成功 C22-C24 |
| ✅ | 点赞切换 liked true→false 且计数 2→3→2 C25；不存在动态 404 C26；未登录 401 C27；关注/取关/自己关注拒绝/不存在用户 404/重复幂等/用户主页统计 C29-C34 |
| ✅ | 举报：首次成功、重复 409、空原因 400、不存在 404 C35；删除他人动态 404、作者软删除且详情/重复删除 404 C37 |
| ❌ | **C02** 游客访问同城 tab 返回全部城市动态（上海/北京/广州/深圳共 15 条） |
| ❌ | **C08** `GET /api/posts/abc` 返回 500（应 4xx） |
| ❌ | **C20** 评论 `content:12345` 非字符串返回 500 |
| ❌ | **C21** 评论 `parentId:"abc"` 返回 500 |
| ❌ | **C28** 4 个用户并发点赞同一动态：3 个 500，`like_count` 仅到 1（应 4） |
| ℹ️ | C38 已删除动态的评论列表仍返回 200/total=2 |

### 3.8 后台举报治理（R01-R07：6 ✅ / 1 INFO）

| 结果 | 用例 |
|---|---|
| ✅ | 3 号站举报列表仅含本站 2 条；按待处理筛选 1 条；admin1 跨站隔离；非法 action 400；跨站处理 404；下架处理：举报→1、动态同步下架（C 端 404）、重复处理 409 |
| ℹ️ | R07 后台无通用 `/admin/posts` 社区内容列表/删除接口（404），当前仅能通过举报治理 |

### 3.9 个人中心 / 收藏 / 签到 / 消息 / 上传（E01-E13：11 ✅ / 2 ❌）

| 结果 | 用例 |
|---|---|
| ✅ | 资料编辑成功持久化；非法性别 400；简介超 200 字 400；收藏切换与列表联动；收藏不存在宠物 404；未登录收藏 401 |
| ✅ | 签到积分 +5、重复签到被拒、签到信息含今日；消息未读数>0、列表/按类型筛选、全部已读后未读归零 |
| ✅ | 未登录上传 401；非法文件类型被拒 400 |
| ❌ | **E04** 纯空格昵称 `"   "` 被接受并保存 |
| ❌ | **E13** PNG 上传成功落盘，但返回的 `/files/20261220/abdf...png` 访问 404 |

### 3.10 异常 / 边界 / 空状态（X01-X13：8 ✅ / 2 ❌ / 3 INFO）

| 结果 | 用例 |
|---|---|
| ✅ | 搜索无结果返回空数组 200；搜索命中宠物与物资；非法分页参数不再 500；后台更新不存在宠物 404；查询/发货不存在订单 404；公开搜索游客可访问；首页聚合游客可访问且数据非空 |
| ❌ | **X01** 非法 JSON 请求体返回 500（应 400） |
| ❌ | **X02** 缺少必填查询参数 `/api/search` 返回 500（应 400） |
| ℹ️ | X06 未知路由 404；X07 `GET /api/auth/login` 返回 500（不支持方法）；X13 2 号站须知可访问 |

### 3.11 浏览器 UI / 响应式 / 工程检查

- **UI 页面（51 个，1440×900）**：web 游客/登录态各页面、admin 登录后 14 个后台页面、MP 21 个页面全部加载成功；**0 张裂图、0 个横向溢出、0 个未捕获 pageerror、0 个请求失败**。唯一 Console error 为三端 `favicon.ico` 404（web 首页、MP 首页）。`admin-login` 的 404 也为 favicon。
- **UI 关键交互（9 组）**：
  - `web-city-tab-guest`：游客同城 tab 显示上海/北京/广州/深圳混排（印证 C02）
  - `web-login-ui` / `mp-login-ui` / `admin-login-ui`：登录成功并正确跳转（web `/`、admin `/dashboard`、mp `/pages/user/profile`）
  - `web-adopt-invalid-phone`：手机号错误 toast 正常、弹窗保持打开，但出现未捕获 Promise rejection `Request failed with status code 400` 与重复 400 控制台报错（对应 P2-5）
  - `admin-pets-filter-offline`：筛选已下架显示 1 条「土豆」，但列表默认 total=17（对应 AD30）
  - `admin-activities-progress`：8 行进度条 0/0/0/40/100/67/0/63%，与数据一致
  - `admin-adoptions-tabs`：10 条中 2 条已取消申请状态 tag 渲染为空白（对应 P2-4）
  - `mp-publish-too-long`：无异常
- **Console warning（3 页，非 error）**：admin `Adoptions`、`Orders`、`Community` 出现 ElementPlus `[el-radio] label act as value is about to be deprecated`。
- **响应式（30 项）**：web 1280/1024、MP 360/320 无溢出；`admin-orders-1024`、`admin-stats-1024` 的 `scrollWidth=1030 > 1024`，`.topbar-right` 按钮越界 6px（表格内部横向滚动属正常）。
- **工程检查**：
  - `mvn test`：`AuthIsolationTests` 5、`AuditFixesTests` 3、`FlashSaleTests` 10、`BusinessApiTests` 5，**23/23 通过，0 失败**。
  - `npm run build`：web / admin / mp 全部 exit 0；admin 日志第 42 行有 `Some chunks are larger than 500 kB` 警告。
  - 服务日志无未处理线程泄漏/启动报错（除下述业务异常）。

---

## 四、第三阶段：缺陷清单（P0 / P1 / P2 / P3）

### P0 阻断

#### P0-1 并发点赞同一动态触发数据库死锁，接口 500 且点赞计数不一致
- **复现步骤**
  1. 用 4 个普通用户（如 202/203/204/205）登录获取 Token；
  2. 对同一动态（如 post 313）同时发起 `POST /api/posts/313/like`；
  3. 观察响应与 `post.like_count` / `post_like` 记录数。
- **实际结果**：4 个请求中 3 个返回 HTTP 500，仅 1 个成功；`like_count=1`，与成功的 1 条点赞一致但整体可用性失败且并发冲突直接暴露 500。
- **证据**
  - `qa/api_run.log`：`FAIL [C28] statuses=500/500,200/200,500/500,500/500, count=1`
  - `zhuazhua-server/target/server.log` 第 1532-1539 行：`DeadlockLoserDataAccessException ... Deadlock found when trying to get lock ... INSERT INTO post_like (post_id, user_id) VALUES (?, ?)`；第 1653、1774 行同类死锁。
- **定位**
  - `zhuazhua-server/src/main/java/com/zhuazhua/module/community/service/CommunityService.java:121-154`
    - `toggleLike` 在 `@Transactional` 内先 `delete`/`insert post_like` 再 `changeCount` 更新 `post` 行；并发事务对唯一索引 `(post_id,user_id)` 的间隙锁与 `post` 行写锁交叉，形成环形等待。
    - `changeCount`（151-153）`UPDATE post SET like_count = GREATEST(...) WHERE id=?` 在高并发更新同一热点行时放大冲突。
- **影响**：热门动态点赞大概率 500，移动端表现为“点赞失败/重复提示”，计数不可信。属核心互动链路阻断。

#### P0-2 已关闭活动仍可预热并被抢购成功生成订单（活动状态机失效）
- **复现步骤**
  1. 数据库确认活动 206 为 `status=2`（已关闭）、`stock=12`、已筹 0；
  2. 管理员 `POST /admin/activities/206/warmup`；
  3. 普通用户 `POST /api/mall/flash/206/grab`，携带任意收货信息；
  4. 轮询 `GET /api/orders/{orderNo}/status`。
- **实际结果**：预热返回 200；抢购返回 `{state:"ASYNC_PROCESSING", orderNo:"..."}`；轮询最终 `PENDING_SHIP`，订单成功落库。即已关闭活动可无限复制下单，且与 C 端活动详情 404（M09 正常）自相矛盾。
- **证据**
  - `qa/api_run.log`：`FAIL M37 warm=200, grab={"state":"ASYNC_PROCESSING",...}, poll=PENDING_SHIP`；`INFO M36 预热已关闭活动 206 返回 http=200`。
  - M35：关闭已预热活动 201 仅更新 DB `status=2`，Redis `flash:stock:{id}`/`flash:info:{id}` 未清理（关闭后仍具备抢购条件）。
- **定位**
  - `FlashService.java:73-95`：`warmup` 仅判 `a==null` 与“已预热且已开始”，**未校验 `a.getStatus()==1`（已发布）**。
  - `FlashService.java:98-118`：`grab` 完全依赖 Redis Lua 结果，未校验活动 DB 状态/发布态，也未校验是否存在；关闭活动时未清理 Redis 预热键。
  - 后台关闭/编辑活动接口（`AdminActivityController`/`MallService` 活动更新逻辑）：状态变为 2 时未同步删除 `stockKey(activityId)` / `infoKey(activityId)` / `usersKey(activityId)`。
- **影响**：运营下架或结束的活动仍可被下单，造成超卖、虚假捐赠、对账不平；属交易类阻断缺陷。

#### P0-3 上传文件落盘成功但 `/files/**` 访问全部 404
- **复现步骤**
  1. 登录用户 `POST /api/upload`（multipart `file`=任意 PNG）；
  2. 返回 `data="/files/20261220/xxxx.png"`；
  3. 浏览器/GET 访问 `http://127.0.0.1:8081/files/20261220/xxxx.png`。
- **实际结果**：HTTP 404；但 `zhuazhua-server/uploads/20261220/` 下文件真实存在（如 `abdf86afd8e849d6acecb7873b5cb039.png`）。
- **证据**
  - `qa/api_run.log`：`FAIL E13 url=/files/20261220/abdf86afd8e849d6acecb7873b5cb039.png status=404`。
- **定位**
  - `UploadConfig.java:15-19`：
    ```java
    registry.addResourceHandler("/files/**")
            .addResourceLocations(Paths.get(uploadDir).toAbsolutePath().toUri().toString());
    ```
    `Path.toUri()` 仅在目标目录已存在时才以 `/` 结尾；首次启动时 `./uploads` 尚不存在（上传时才 `mkParentDirs`），location 缺失尾部 `/`，Spring `ResourceHttpRequestHandler` 按文件而非目录解析，导致所有子路径无法命中；同时配置类未在启动时确保目录存在。`UploadController.java:39-42` 实际写入路径为 `new File(uploadDir, day).getAbsoluteFile()`（工作目录 `zhuazhua-server`），与 location 目标一致，排除写错目录。
- **影响**：宠物图片、认证材料、支付凭证等上传后全部裂图/404，上传功能整体不可用。

---

### P1 严重

#### P1-1 输入校验与全局异常映射缺失，多类非法请求统一返回 500
- **复现步骤与证据**（均可在 `qa/api_run.log` 与 `server.log` 对照）

| 子项 | 请求 | 实际 | 证据行 |
|---|---|---|---|
| P12 | `GET /api/pets/abc` | 500 | server.log:279 `MethodArgumentTypeMismatchException` |
| C08 | `GET /api/posts/abc` | 500 | server.log:1179 同类 |
| C20 | `POST /api/posts/313/comments` body `{"content":12345}` | 500 | server.log:1302 `ClassCastException: Integer cannot be cast to String` |
| C21 | 同上 `{"content":"hi","parentId":"abc"}` | 500 | server.log:1357 `NumberFormatException: "abc"` |
| X01 | 任意 POST 请求体 `{bad json` | 500 | `qa/api_run.log` FAIL X01 |
| X02 | `GET /api/search`（缺 keyword） | 500 | `qa/api_run.log` FAIL X02 |
| X07 | `GET /api/auth/login` | 500 | `qa/api_run.log` INFO X07 |

- **定位**
  - `GlobalExceptionHandler.java:15-42`：仅处理 `BizException`、`MethodArgumentNotValidException/BindException`、`ConstraintViolationException`，所有其余异常落入 37-42 行 `@ExceptionHandler(Exception.class)` 统一返回 `SERVER_ERROR(500)`；缺少对 `MethodArgumentTypeMismatchException`、`HttpMessageNotReadableException`、`MissingServletRequestParameterException`、`HttpRequestMethodNotSupportedException`、`HttpMediaTypeNotSupportedException` 的映射。
  - `CommunityController.java:71-75`：`comment` 用 `Map<String,Object>` 接收并强转 `(String) body.get("content")`、`Long.valueOf(pid.toString())`，无类型校验。
- **影响**：客户端传错类型、少传参数、JSON 畸形、非法 URL 参数均表现为“服务器内部错误”，难以定位且暴露服务异常；前端无法按 4xx 区分提示。应统一映射为 400/405/415 与规范业务码。

#### P1-2 订单 JSON 嵌套 `order.orderNo` 为 JS 数值，雪花 ID 精度丢失
- **复现步骤**：`GET /admin/orders` 或订单详情接口，用浏览器 `JSON.parse`/前端 axios 解析响应，比较 `data.orderNo` 与 `data.order.orderNo`。
- **实际结果**：原始 JSON `order.orderNo = 2026122000000000601`，JS `JSON.parse` 后 `order.order.orderNo = 2026122000000000500`；顶层 `orderNo` 为字符串，值正确。
- **证据**：`qa/api_run.log`：`FAIL M15b raw=2026122000000000601, topLevel=2026122000000000601, jsParsedNested=2026122000000000500`。
- **定位**
  - `OrderVO.java:8`：`private MallOrder order;` 直接序列化实体；`MallOrder.java` 中 `orderNo` 为 `Long`。
  - `MallService.java:297-298`：`v.setOrder(o); v.setOrderNo(String.valueOf(o.getOrderNo()));` 仅顶层转了字符串。
- **影响**：任何直接使用 `row.order.orderNo` 的前端逻辑（发货、确认收货、状态查询）会拿错订单号导致 404 或操作到不存在订单；Long 型 ID（userId、petId、orderNo）普遍存在同类风险。

#### P1-3 抢购接口未校验收货人/手机号/地址，非法手机号可下单
- **复现步骤**：登录用户 `POST /api/mall/flash/201/grab`，body `{"receiver":"张三","receiverPhone":"12345","address":"上海"}`。
- **实际结果**：返回 HTTP 200、`state=ASYNC_PROCESSING` 并锁定库存、生成订单号。
- **证据**：`qa/api_run.log`：`FAIL M32 http=200 ... orderNo=...`。
- **定位**
  - `GrabForm.java:6-10`：三个字段均无 `@NotBlank` / `@Pattern` 校验。
  - `FlashController.java` 抢购方法参数无 `@Validated`。
  - `FlashService.java:126-134`：直接把表单写入 `OrderMessage`，未做二次校验即锁定资格并投递 MQ。
- **影响**：垃圾订单占用库存与一人一单名额，后续发货/联系失败；应前置拒绝。

#### P1-4 C 端公开接口可读取已下架宠物与已下架商品
- **复现步骤**
  1. `GET /api/pets?status=3` → 返回已下架宠物 113。
  2. `GET /api/mall/products/206` → 返回已下架商品「术后营养罐头（已下架）」。
- **证据**：`qa/api_run.log`：FAIL P02 `total=1, ids=113`；FAIL M04 `http=200 body=200 name=术后营养罐头（已下架）`。
- **定位**
  - `PetService.java:67-71`：`if (q.getStatus()!=null) w.eq(status, q.getStatus()); else w.ne(status, STATUS_OFFLINE);` —— 外部可直接传 `status=3` 绕过默认过滤；`PetController.java:40-42` C 端列表直接透传 `PetQuery`。
  - `MallService.java:55-61`：`product(id)` 仅判空，未判断 `status==1`；列表 `products`（48-52）正确过滤了 status，但详情遗漏。
- **影响**：已下架/违规内容仍可被游客直接访问或通过链接分享，运营下架形同虚设；同时导致 P2-1（后台默认看不到已下架）。

#### P1-5 游客访问同城 tab 返回全城市动态
- **复现步骤**：未登录访问 C 端社区页 → 切换“同城” tab；或 `GET /api/community/posts?tab=city`（无 city、无 Token）。
- **实际结果**：返回上海/北京/广州/深圳共 15 条全部动态，被误认为同城内容。
- **证据**
  - `qa/api_run.log`：`FAIL C02 len=15, cities=上海,北京,广州,深圳`。
  - `qa/ui_results.json` 交互 `web-city-tab-guest`：城市文本含上海/北京/广州/深圳混排；截图 `qa/screenshots/` 对应交互。
- **定位**：`CommunityService.java:59-61`：`String c = StringUtils.hasText(city) ? city : me == null ? null : userMapper.selectById(me).getCity(); w.eq(StringUtils.hasText(c), Post::getCity, c);` —— `c=null` 时 `eq(false,...)` 不追加条件，退化为全量查询。
- **影响**：同城功能对游客语义错误，暴露其他城市内容；应在未登录且未指定城市时返回空页并提示登录/选择城市（或按显式 city 参数筛选）。

---

### P2 一般

| 编号 | 问题 | 复现步骤 / 证据 | 定位 |
|---|---|---|---|
| P2-1 | 后台宠物分页默认 `total=17`，不含已下架 18 只 | `GET /admin/pets/page` 默认；`FAIL AD30 total=17, hasOffline=false`；UI `admin-pets-filter-offline` 显示「共17只」，筛选已下架才见「土豆」 | `AdminPetController.java:77-80` 复用 `PetService.page`（`PetService.java:67-71` 默认排除下架）；应与 P1-4 拆分 C 端/后台查询方法，后台默认查全部 |
| P2-2 | 不存在活动的抢购返回 200 `NOT_WARMED` 假成功而非 404 | `POST /api/mall/flash/999999/grab` → `{code:200,data:{state:"NOT_WARMED"}}`；`FAIL M39` | `FlashService.java:98-118` 未先校验活动是否存在，直接由 Lua 返回 5；应先 `selectById` 判空/状态 |
| P2-3 | 资料纯空格昵称被接受 | `PUT /api/user/profile` body `{"nickname":"   "}` → 200 保存 `[   ]`；`FAIL E04` | `UpdateProfileForm.java:10` `@Size(min=1,max=20)` 不拒绝空白；`ProfileController.java:40-48` 未 trim/判 `hasText`；加 `@NotBlank` 并 trim |
| P2-4 | 后台领养申请「已取消」状态标签空白 | 打开后台领养申请页（含 2 条 status=3 数据）标签为空；`ui_results.json` `admin-adoptions-tabs` tags 第 4/5 项为 `""` | `frontend-admin/src/views/Adoptions.vue:64-68` `stMap` 仅 0/1/2，缺 `3: { label:'已取消', type:'info' }` |
| P2-5 | 提交领养申请返回 400 时未捕获 Promise rejection | C 端宠物详情填写非法手机号提交；toast 显示错误但页面 `pageerror: Request failed with status code 400`；`ui_results.json` `web-adopt-invalid-phone` | `frontend-web/src/views/PetDetail.vue:150-160` `try/finally` 无 `catch`，而 `frontend-web/src/api/http.js` 拦截器对非 200 已 toast 并 `Promise.reject`；应 `catch {}` 消除未处理 rejection |
| P2-6 | 1024 宽度下后台订单/统计页横向溢出 6px | 视口 1024×768 打开 `/orders`、`/stats`；`qa/ui_responsive.json` `scrollWidth=1030, clientWidth=1024`，`DIV.topbar-right@1030` 越界；截图 `resp-admin-orders-1024.png`、`resp-admin-stats-1024.png` | 后台布局顶栏右侧操作区无收缩/换行：`frontend-admin/src/views/Orders.vue`、`Stats.vue` 顶栏按钮区；加 `flex-wrap` / 缩小间距 / 媒体查询 |
| P2-7 | 三端 favicon.ico 404（Console error） | 打开 web 首页、admin 登录、MP 首页，Console `Failed to load resource: 404 @.../favicon.ico` | 三端 `index.html` 未声明 `<link rel="icon">`；补 favicon 或内联 data URL |
| P2-8 | 已删除动态的评论列表仍可读 | 删除动态 313 后 `GET /api/posts/313/comments` 仍返回 200 total=2；`INFO C38` | `CommunityService.java:158-175` `comments` 未校验动态存在且 `status=1`；应在列表前查 post，非正常状态返回 404 |
| P2-9 | 管理后台无通用社区内容管理（仅举报治理） | `GET /admin/posts` 404；`INFO R07` | 仅有 `AdminCommunityController` 举报接口；若产品要求“后台审核/删除社区内容”，需补 `/admin/posts` 分页/下架/删除接口及页面（否则文档应明确仅举报驱动） |

### P3 优化建议

| 编号 | 问题 | 证据 / 定位 |
|---|---|---|
| P3-1 | `schema.sql` 的 `DROP TABLE` 列表缺少 `pet_favorite`，非空库重复导入报 1050 | `schema.sql:5-7` 与 189 行建表；首次导入因旧表存在报错，删库重建后通过；将 `pet_favorite` 加入 DROP 列表即可幂等 |
| P3-2 | 种子用户头像 `/static/avatar/*.png` 无对应文件 | `data.sql` 中 user 头像字段；当前前端未用 `<img>` 渲染头像，故 UI 无裂图；应补文件或统一改为默认 logo |
| P3-3 | ElementPlus `el-radio label as value` 弃用告警（3 页） | admin `Adoptions.vue`、`Orders.vue`、`Community.vue` consoleWarnings；将 `:label` 改为 `:value` |
| P3-4 | admin 构建 chunk >500kB 警告 | `qa/build-frontend-admin.log:42`；建议路由懒加载/`manualChunks` 拆分 ElementPlus、ECharts |
| P3-5 | 关闭活动时未清理 Redis 预热键 | `M35` 关闭 201 后仍返回 200；应在状态置 2 时删除 `flash:stock/info/users:{id}`，与 P0-2 一并修复 |
| P3-6 | 长整型 ID 全局序列化策略 | 与 P1-2 同源；建议注册 Jackson `Long→String` 全局序列化器或对雪花 ID 字段统一 `@JsonSerialize(using=ToStringSerializer.class)` |
| P3-7 | 默认配置含明文口令与固定短信验证码 | `application.yaml`（MySQL/Redis/MQ 口令、`sms.mock-code=123456`）；生产环境应改为环境变量/密钥配置，Mock 登录关闭 |
| P3-8 | 抢购资格 Lua 状态码未覆盖活动不存在/已关闭的场景 | 与 P0-2、P2-2 相关；建议预热信息 Hash 增加 `status`，Lua 统一返回清晰状态或服务层先判 DB |
| P3-9 | 既有行为说明 | 关闭已预热活动返回 200、2 号站历史须知可访问、`GET /api/auth/login` 等 INFO 项，修复 P1-1 后自然规范化 |

---

## 五、修复策略（待确认后实施）

建议按批次修复，**每批完成后重跑 `qa/api_test.mjs`、`qa/ui_test.mjs`、`mvn test`、三端 build 并对比回归**。

### 批次 A（P0，必须修复）

1. **P0-1 点赞死锁**
   - `CommunityService.toggleLike` 开头对目标 post 加行锁串行化同一动态的点赞/取消：`SELECT ... FROM post WHERE id=? AND status=1 FOR UPDATE`（或 `selectById` 后 `last("FOR UPDATE")`），再执行 delete/insert + 计数更新；保持 `(post_id,user_id)` 唯一键幂等。
   - `changeCount` 使用单条原子 `UPDATE post SET {col} = GREATEST({col} + ?, 0) WHERE id = ?`（当前已是，保留）。
   - 捕获 `DeadlockLoserDataAccessException` 做最多 2 次重试或返回 409 友好提示，避免 500。
   - 备选：将计数更新改为独立 `REQUIRES_NEW` 短事务或异步校准（`like_count = (SELECT COUNT(*) ...)`），彻底消除交叉锁。
   - 回归：C28 并发 4 人（可扩到 10 人）全部 200、`like_count` 精确等于点赞记录数、无死锁日志。

2. **P0-2 活动状态机**
   - `FlashService.warmup` 增加 `if (a.getStatus() != 1) throw new BizException(CONFLICT/BAD_REQUEST, "仅已发布活动可预热")`。
   - `FlashService.grab` 先查活动（含 `selectById`）：不存在→404；`status!=1` 或已关闭/已结束→业务码拒绝（不扣库存、不投 MQ）；再走 Lua。
   - 活动关闭/下架/编辑结束时间等入口：同步删除 Redis `stockKey`/`infoKey`/`usersKey`；`grab` 的运营监控口径保持。
   - 回归：M36/M37 预热/抢购 206 均拒绝且订单数不变；关闭 201 后抢购返回 ENDED/已关闭；M27-M31 正常路径不变。

3. **P0-3 `/files/**` 404**
   - `UploadConfig`：`Files.createDirectories(Paths.get(uploadDir).toAbsolutePath().normalize())`；location 用 `Paths.get(uploadDir).toAbsolutePath().normalize().toUri().toString()` 并确保末尾 `/`（`if (!loc.endsWith("/")) loc += "/"`）；或用 `new File(uploadDir).getAbsoluteFile().toURI()` + 显式补 `/`。
   - 同时确认 `UploadController` 写入同一规范化目录；`AuthInterceptor` 不拦截 `/files/**`（现状已确认只拦 `/api/**`、`/admin/**`）。
   - 回归：E13 上传返回 URL 可 GET 200、Content-Type=image/png；UI 头像/宠物图/凭证无裂图。

### 批次 B（P1）

1. **P1-1 异常与校验**
   - `GlobalExceptionHandler` 增加 handler：`MethodArgumentTypeMismatchException`→400、`HttpMessageNotReadableException`→400、`MissingServletRequestParameterException`→400、`MissingPathVariableException`/`ServletRequestBindingException`→400、`HttpRequestMethodNotSupportedException`→405、`HttpMediaTypeNotSupportedException`→415、`BindException` 已覆盖。
   - `CommunityController.comment` 改为 `@Validated @RequestBody CommentForm`（`content @NotBlank @Size(max=500)`、`parentId Long`），去掉 Map 强转；`parentId` 解析失败由 400 兜底。
   - 回归：P12/C08/C20/C21/X01/X02/X07 全部 4xx 且响应体为规范 `Result`。

2. **P1-2 长整型精度**
   - 在 `MallOrder.orderNo`（及所有雪花 ID 字段）加 `@JsonSerialize(using = ToStringSerializer.class)`，或注册全局 `Long`→String Jackson 模块（需确认不破坏现有前端数值断言）。
   - 回归：M15b `JSON.parse` 后 `order.orderNo` 字符串与顶层一致；后台订单列表/发货/确认收货 UI 正常。

3. **P1-3 抢购表单校验**
   - `GrabForm`：`receiver @NotBlank @Size(max=32)`、`receiverPhone @NotBlank @Pattern("^1[3-9]\\d{9}$")`、`address @NotBlank @Size(max=128)`；`FlashController.grab` 加 `@Validated`；`FlashService` 入口判空/格式兜底（防 MQ 直投）。
   - 回归：M32 返回 400 且不扣库存、不生成订单号；正常抢购 M28 不受影响。

4. **P1-4 下架内容隔离**
   - C 端 `PetController` 列表忽略外部 `status`（或仅允许 0/1/2 且排除 3）；后台 `/admin/pets/page` 改为 `adminPage` 不过滤下架，支持 `status=3` 筛选（同时解决 AD30）。
   - `MallService.product(id)` 当 `p==null || p.getStatus()!=1` 抛 404；后台商品详情如有需要另走 `/admin/mall/products/{id}` 或保留独立后台查询方法。
   - 回归：P02/M04 返回 404；AD30 后台 total=18；其他宠物/商品列表用例全部通过。

5. **P1-5 同城游客**
   - `CommunityService.feed` 的 `city` 分支：无 city 且 `me==null` 时返回空页（total=0）或要求显式 city；不再退化为全量。
   - 回归：C02 游客 city tab 返回空列表并提示；登录用户未传 city 用本人城市；带 city 参数逻辑 C03 保持。

### 批次 C（P2/P3，建议同批或后续迭代）

- P2-1 后台宠物分页：并入 P1-4 拆分方法。
- P2-2 活动不存在：并入 P0-2 `grab` 前置查询。
- P2-3 `UpdateProfileForm.nickname` 改 `@NotBlank`，`ProfileController` trim 后判空。
- P2-4 `Adoptions.vue stMap` 增加 `3: { label:'已取消', type:'info' }`。
- P2-5 `PetDetail.vue submitApply` 增加 `catch {}`（拦截器已统一 toast），避免未捕获 rejection。
- P2-6 后台 Orders/Stats 顶栏小屏样式修正（媒体查询 `@media (max-width:1100px)` 或 `flex-wrap`）。
- P2-7 三端 `index.html` 增加 favicon（放 `public/favicon.ico` 并 link）。
- P2-8 `CommunityService.comments` 先查 post 正常状态，否则 404。
- P2-9 若需后台社区内容管理：补 `/admin/posts`（列表/下架/删除）接口与页面；否则在 README/接口文档中明确当前仅举报治理。
- P3：schema DROP 列表补 `pet_favorite`；补头像资源或改默认；ElementPlus `:label`→`:value`；构建分包；清理关闭活动 Redis key；配置外置与关闭 mock；补 README 接口文档。

### 回归验证计划（修复后执行）

1. 重新导入 `schema.sql`+`data.sql`+`test_data.sql`（验证 schema 幂等与 QA 数据幂等）。
2. 重启后端（`mvn spring-boot:run`），`mvn test` 应保持 23/23 通过。
3. 运行 `node qa/api_test.mjs`：目标 **PASS≥196、FAIL=0**（原 17 个 FAIL 全部转 PASS；同步更新脚本中 M35/M36/M37、AD30 等预期，INFO 项保留）。
4. 运行 `node qa/ui_test.mjs`、`node qa/ui_responsive.mjs`：目标 0 真实 Console error、0 未捕获 rejection、0 溢出、0 空白状态标签、0 裂图。
5. 三端 `npm run build` 成功；核对新截图。

**以上方案未执行任何代码修改。请确认是否按批次 A+B（P0/P1）全部修复，或指定优先范围；确认后我将统一修改并回归验证。**

---

## 附录：测试产物索引

| 产物 | 路径 |
|---|---|
| 测试数据脚本 | `zhuazhua-server/sql/test_data.sql` |
| API 自动化脚本 / 结果 / 日志 | `qa/api_test.mjs`、`qa/api_results.json`、`qa/api_run.log` |
| UI 自动化脚本 / 结果 / 日志 | `qa/ui_test.mjs`、`qa/ui_results.json`、`qa/ui_run.log` |
| 响应式脚本 / 结果 | `qa/ui_responsive.mjs`、`qa/ui_responsive.json` |
| 三端构建日志 | `qa/build-frontend-web.log`、`qa/build-frontend-admin.log`、`qa/build-frontend-mp.log` |
| 截图（50+） | `qa/screenshots/*.png`（含 `admin-adoptions.png`、`admin-activities.png`、`web-pet-detail-118-long.png`、`resp-admin-orders-1024.png` 等） |
| 服务运行日志 | `zhuazhua-server/target/server.log` |
| 单测报告 | `zhuazhua-server/target/surefire-reports/*.txt` |
