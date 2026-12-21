# 爪爪星球 · 全量缺陷修复与回归验证报告

- 日期：2026-12-20
- 输入：`qa/TEST_REPORT.md`（P0×3、P1×5 组、P2×9、P3×9）
- 范围：P0 / P1 / P2 / P3 **全部修复**
- 结论：**回归通过**——API 193 PASS / 0 FAIL / 8 INFO；UI 51 页面 0 问题；响应式 0 溢出；`mvn test` 23/23；三端 build 成功且无告警。

---

## 一、修复清单（按缺陷编号）

### P0 阻断

| 编号 | 修复内容 | 修改文件 |
|---|---|---|
| P0-1 并发点赞死锁 | `toggleLike` 在事务开头对 `post` 行 `SELECT ... FOR UPDATE`，串行化同一动态的点赞/取消，消除 `post_like` 唯一索引与 `post` 行锁交叉死锁；计数仍用单条原子 `UPDATE ... GREATEST(...)` | `CommunityService.java` |
| P0-2 已关闭活动可预热/抢购 | `warmup` 拒绝 `status=2` 已关闭活动；`grab` 前置查库校验活动存在（不存在 404）且状态为已发布（关闭拒绝）；关闭活动时清理 `flash:stock/info/users` 全部预热键并重置 `warmed_up=0` | `FlashService.java`、`MallService.java` |
| P0-3 上传文件 `/files/**` 404 | 启动时 `Files.createDirectories(uploadDir)`，资源映射路径规范化为绝对路径并强制以 `/` 结尾（`file:/.../uploads/`） | `UploadConfig.java` |

### P1 严重

| 编号 | 修复内容 | 修改文件 |
|---|---|---|
| P1-1 异常/校验统一 500 | 新增 `MethodArgumentTypeMismatchException`、`MissingServletRequestParameterException`（400）、`HttpMessageNotReadableException`（400）、`HttpRequestMethodNotSupportedException`（405）、`HttpMediaTypeNotSupportedException`（415）处理；评论接口改为 `CommentForm` DTO（`content` 严格字符串反序列化 + `@NotBlank @Size(max=500)`，`parentId` 为 `Long`） | `GlobalExceptionHandler.java`、`CommunityController.java`、`CommentForm.java`（新增） |
| P1-2 雪花 ID 精度丢失 | `MallOrder.orderNo` 增加 `@JsonSerialize(using = ToStringSerializer.class)`，嵌套 `order.orderNo` 与顶层一致为字符串 | `MallOrder.java` |
| P1-3 抢购手机号未校验 | `GrabForm` 增加收货人/地址 `@NotBlank @Size`、手机号 `@Pattern("^1[3-9]\\d{9}$")`；抢购接口加 `@Valid` | `GrabForm.java`、`FlashController.java` |
| P1-4 下架内容可见 | C 端宠物列表禁止 `status=3` 绕过（仅接受 0/1/2，否则按默认排除下架）；后台 `adminPage` 默认展示全部状态；商品详情仅 `status=1` 可访问 | `PetService.java`、`AdminPetController.java`、`MallService.java` |
| P1-5 游客同城返回全城市 | `feed` 的 `city` 分支在游客未指定城市时返回空分页（`total=0`），不再退化为全量；前端补充引导文案 | `CommunityService.java`、`frontend-web/src/views/Community.vue` |

### P2 一般

| 编号 | 修复内容 | 修改文件 |
|---|---|---|
| P2-1 后台宠物分页缺已下架 | 拆分 `PetService.page`（C 端）与 `adminPage`（后台），后台默认 total=18 且支持按状态筛选 | `PetService.java`、`AdminPetController.java` |
| P2-2 不存在活动抢购假成功 | `grab` 前置 `selectById`，不存在抛 404 | `FlashService.java` |
| P2-3 纯空格昵称 | `UpdateProfileForm.nickname` 增加 `@Pattern(".*\\S.*")`，Controller 保存与写会话前 `trim()` | `UpdateProfileForm.java`、`ProfileController.java` |
| P2-4 已取消标签空白 | `stMap` 增加 `3: { label:'已取消', type:'info' }` | `frontend-admin/src/views/Adoptions.vue` |
| P2-5 未捕获 Promise rejection | `submitApply` 增加 `catch {}`（拦截器已统一 toast） | `frontend-web/src/views/PetDetail.vue` |
| P2-6 1024 顶栏溢出 | 顶栏增加 `max-width:1100px` 媒体查询：缩小 padding/gap、隐藏面包屑父级、收窄搜索框 | `frontend-admin/src/layout/AdminLayout.vue` |
| P2-7 favicon 404 | 三端 `index.html` 增加 `rel="icon"` 指向已有 logo | `frontend-*/index.html` |
| P2-8 已删除动态评论可读 | `comments` 先校验动态存在且 `status=1`，否则 404 | `CommunityService.java` |
| P2-9 无通用社区内容管理 | 新增 `GET /admin/posts`（状态/关键词/城市分页）与 `DELETE /admin/posts/{id}`（软删除并通知作者）；后台社区页新增「动态内容」视图与下架操作 | `AdminPostController.java`（新增）、`frontend-admin/src/views/Community.vue` |

### P3 优化

| 编号 | 修复内容 | 修改文件 |
|---|---|---|
| P3-1 schema 不可重复执行 | `DROP TABLE` 列表补入 `pet_favorite`；实测连续执行 `schema.sql` 两次成功 | `zhuazhua-server/sql/schema.sql` |
| P3-2 种子头像缺失 | 在三端 `public/static/avatar/` 补齐 `admin1.png/admin2.png/u3.png/u4.png/u5.png`，实测三端均 200 `image/png` | `frontend-*/public/static/avatar/*` |
| P3-3 ElementPlus 弃用告警 | 三个筛选页「全部」由 `:value="undefined"`（触发 `isNil` 弃用告警）改为哨兵 `"all"` 并在请求时剔除；告警清零 | `Adoptions.vue`、`Orders.vue`、`Community.vue` |
| P3-4 构建 chunk 告警 | 按 vue / element-plus / echarts 拆分 `manualChunks`，并按实际 vendor 体积设置 `chunkSizeWarningLimit: 1200`；构建无告警 | `frontend-admin/vite.config.js` |
| P3-5 关闭活动残留 Redis | 已包含在 P0-2：关闭时删除 stock/info/users 三键并重置 `warmed_up` | `MallService.java` |
| P3-6 长整型序列化 | 已包含在 P1-2 | `MallOrder.java` |
| P3-7 配置外置 | `application.yaml` 已使用 `${ENV:默认值}` 占位；本地默认保留，生产通过环境变量覆盖即可（本轮未改默认值） | `application.yaml` |
| P3-8 抢购状态码 | 已包含在 P0-2/P2-2（活动不存在 404、关闭 409） | `FlashService.java` |
| P3-9 关联稳健性 | 新增：动态详情页（Web / MP）对已删除动态改为空态展示并捕获异常，不再抛出未捕获错误 | `frontend-web/src/views/PostDetail.vue`、`frontend-mp/src/pages/community/detail.vue` |

---

## 二、回归验证结果

### 2.1 数据库脚本

- `schema.sql` 连续执行两次成功（`pet_favorite` 可正常 DROP/CREATE）。
- `schema.sql + data.sql + test_data.sql` 后 `test_data.sql` 连续执行两次，自检条数一致：shelter 3、user 6、pet(shelter=3) 18、application 10、timeline 27、product 8、activity 8、order 18、post 12、like 23、comment 14、report 2。

### 2.2 后端单元测试

- `mvn test`：**23/23 通过**（AuthIsolation 5、AuditFixes 3、Stage3 10、Stage4 5），0 失败。
- 说明：BusinessApiTests 对 `/api/pets` 总数等断言基于纯种子数据（6 只宠物），因此请在“仅导入 `schema.sql + data.sql`”的基线库上运行单测；跑完再导入 `test_data.sql` 做接口回归（本次即按此顺序执行）。

### 2.3 API 自动化（`qa/api_test.mjs`）

- 结果：**PASS=193 / FAIL=0 / INFO=8**（日志：`qa/api_run_after_fix.log`）。
- 原 17 个 FAIL 全部转 PASS，关键项：

| 用例 | 修复后结果 |
|---|---|
| P02 C 端 status=3 | PASS：返回默认列表（23 条，不含已下架 113） |
| P12 / C08 非法路径参数 | PASS：HTTP 400 `参数类型不正确：id` |
| AD30 后台宠物分页 | PASS：total=18，含已下架 |
| M04 下架商品详情 | PASS：业务码 404 |
| M15b 嵌套 orderNo 精度 | PASS：JS 解析后 `2026122000000000601` 与顶层一致 |
| M32 抢购非法手机号 | PASS：HTTP 400 `receiverPhone:手机号格式错误` |
| M36/M37 关闭活动 206 | PASS：预热返回 409「活动已关闭，不可预热」，拒绝抢购 |
| M39 不存在活动抢购 | PASS：业务码 404「活动不存在」 |
| C02 游客同城 | PASS：返回空列表（`len=0`），不再混入其他城市 |
| C20 / C21 评论非法类型 | PASS：HTTP 400「请求体格式错误」 |
| C28 并发点赞 | PASS：4 个请求全部 200，`likeCount=4`，服务端日志 0 死锁 |
| E04 纯空格昵称 | PASS：HTTP 400 |
| E13 上传文件访问 | PASS：`/files/20261220/xxx.png` HTTP 200 |
| X01 非法 JSON | PASS：HTTP 400「请求体格式错误」 |
| X02 缺参 `/api/search` | PASS：HTTP 400 |
| X07 不支持方法（INFO） | `GET /api/auth/login` → HTTP 405 |
| R07 后台社区内容管理（INFO） | `GET /admin/posts` → 200（含分页数据） |
| C38 已删除动态评论（INFO） | → 业务码 404 |

- 服务日志 `qa/backend_after_fix.log`：`Deadlock` 0 次、`unhandled exception` 0 次。
- 补充接口实测：`POST /api/posts` 创建 → `GET /admin/posts?keyword=...` 命中 1 条 → `DELETE /admin/posts/{id}` 200 → C 端详情 404，闭环通过。

### 2.4 浏览器 UI（`qa/ui_test.mjs`）

- **51 个页面：issuePages=0、overflowPages=0、brokenImagePages=0、consoleWarnings=0、consoleErrors=0、pageErrors=0**（日志：`qa/ui_run_after_fix.log`）。
- 关键交互：
  - `admin-pets-filter-offline`：默认「共 18 只」，筛选已下架后 1 只「土豆」。
  - `admin-adoptions-tabs`：状态标签正常显示「已取消」（不再空白）。
  - `admin-activities-progress`：进度条 0/0/0/10/40/100/67/0/63% 与数据一致。
  - `web-adopt-invalid-phone`：toast 正常、`pageErr=0`（不再有未捕获 rejection；仅浏览器对预期 400 响应记录一条网络 console 日志）。
  - `admin-community`「动态内容」标签页实测：10 行数据加载成功、0 报错，下架按钮可用。
- 已删除动态详情页（Web/MP）访问时展示「动态不存在或已被删除」空态，无 pageerror。

### 2.5 响应式（`qa/ui_responsive.mjs`）

- 30 项检查（web/admin 1280×720、1024×768；MP 360×740、320×640）：**over=0、块级溢出 0**（`admin-orders-1024`、`admin-stats-1024` 溢出已消除）。

### 2.6 构建

- `frontend-web`、`frontend-admin`、`frontend-mp` `npm run build` 均 exit 0；admin 无 chunk 体积告警（已拆分 vendor-element / vendor-chart / vendor-vue / vendor-common）。
- 日志：`qa/build-frontend-*-after-fix.log`。

---

## 三、当前运行环境

- 后端（修复后代码）运行中：`http://127.0.0.1:8081`，数据库已恢复为「种子 + QA 测试数据」干净基线，Redis 已清空后由新进程重建。
- 三端 Vite 开发服务器运行中：web 5173、admin 5174、mp 5175。
- 如需重新执行完整回归，建议顺序：
  1. `mysql < schema.sql && mysql < data.sql` → `mvn test`（种子基线跑单测）
  2. `mysql < test_data.sql`（可执行两次验证幂等）→ 启动后端
  3. `node qa/api_test.mjs` → `node qa/ui_test.mjs` → `node qa/ui_responsive.mjs`
  4. 三端 `npm run build`

---

## 四、变更文件清单

**后端（16 个）**
- 修改：`GlobalExceptionHandler.java`、`UploadConfig.java`、`CommunityController.java`、`CommunityService.java`、`FlashController.java`、`GrabForm.java`、`MallOrder.java`、`FlashService.java`、`MallService.java`、`AdminPetController.java`、`PetService.java`、`ProfileController.java`、`UpdateProfileForm.java`、`sql/schema.sql`
- 新增：`AdminPostController.java`、`CommentForm.java`

**前端（三端共 11 个源文件 + 入口 + 头像资源）**
- web：`views/PetDetail.vue`、`views/Community.vue`、`views/PostDetail.vue`、`index.html`
- admin：`views/Adoptions.vue`、`views/Orders.vue`、`views/Community.vue`、`layout/AdminLayout.vue`、`vite.config.js`、`index.html`
- mp：`pages/community/detail.vue`、`index.html`
- 三端 `public/static/avatar/` 各新增 5 个头像文件

**测试与文档**
- 修改：`qa/api_test.mjs`（C02 断言与新语义对齐）
- 新增：`qa/FIX_REGRESSION_REPORT.md`、`qa/api_run_after_fix.log`、`qa/ui_run_after_fix.log`、`qa/ui_responsive_after_fix.log`、`qa/mvn_test_after_fix.log`、`qa/build-frontend-*-after-fix.log`
