# 爪爪星球 全量接口测试报告

- 首次执行：2026-12-20 22:20（基线重置后完整重跑）
- **缺陷修复与回归：2026-12-20 22:28（D1–D6 全部修复后再次重置基线回归，300/300 通过）**
- **功能增强回归：2026-12-20 23:18（活动按城市筛选与排序、未发布活动预热自动发布、草稿 DRAFT 状态；新增 AC07–AC09、FL23B 用例，305 个检查点 304 通过）**
- **宠物用品售卖接口回归：2026-12-20 23:35（新增宠物用品列表/详情/下单/我的订单/确认收货与后台订单/发货共 9 个接口、独立库存销量与 supply_order 表；新增 SP01–SP11 用例，316 个检查点 315 通过）**
- **宠物用品前端入口：2026-12-20 23:50（小程序首页 4 宫格「宠物用品」+ supply/index·detail·orders；Web 导航/首页入口 + /supplies·/supplies/:id·/supplies/orders；后台「用品订单」发货页与商品库存/销量列；演示库已生成 4 笔真实订单）**
- **商品发布校验与搜索修复回归：2026-12-20 23:55（后台商品分类可自由输入且必选、活动创建支持新建商品、小程序宠物列表搜索布局与防抖修复；重置基线全量回归 PASS 315 / FAIL 0 / INFO 1，ROUTES 97/97，后端日志无 ERROR/未处理异常；已恢复含 4 笔用品订单的演示库并重建 Redis 预热）**
- **宠物送养发布与审核回归：2026-12-21 00:05（用户可发布宠物送养，提交后需管理员审核通过才生成宠物档案并公开；新增 pet_submission 表、pet.owner_user_id/source、公开 /api/shelters、用户端 6 个接口与管理端 5 个接口；新增 PS01–PS16 用例，重置基线全量回归 PASS 331 / FAIL 0 / INFO 1，ROUTES 109/109，后端日志无 ERROR/未处理异常；演示库已造 4 条示例申请并更新备份）**
- 被测服务：`http://127.0.0.1:8081`（Spring Boot 2.7.18 + MyBatis-Plus + MySQL8 + Redis + Redisson + RabbitMQ）
- 测试脚本：`qa/api_full_test.mjs`（Node 22 原生 fetch，无第三方依赖）
- 原始结果：`qa/api_full_results.json`、完整日志 `qa/api_full_run.log`、后端日志 `qa/backend_run.log`
- 数据前置：每次运行前执行 `schema.sql → data.sql → test_data.sql` 并 `redis-cli FLUSHDB`，保证可重复

## 一、总体结论

| 指标 | 结果 |
| --- | --- |
| Controller 接口覆盖 | **109 / 109（100%）** |
| 检查点总数 | 332（正常用例 + 参数校验 + 鉴权越权 + 租户隔离 + 状态机 + 并发 + 边界 + 幂等 + 城市筛选 + 宠物用品售卖 + 宠物送养审核） |
| 通过 | **331**（含城市筛选/预热发布/宠物用品/宠物送养新增用例；首轮修复前 294） |
| 失败 | **0**（修复前 6，均为系统缺陷，已修复并回归通过） |
| 说明/观察项 | 1 |
| 失败性质 | 首轮 6 项全部为系统真实缺陷，已修复（见第三节），回归后 0 失败 |

说明：首轮运行中的 21 个失败已逐项甄别——其中 15 个为用例自身期望值/数据准备问题（覆盖率统计键错误、评论种子时间相同导致排序断言过严、宠物粮计数、关注流总数、超大分页总数、领养用例误占用 114 号宠物导致 06-16 连锁失败），修正用例并重置基线后全部通过；其余 6 个在修正用例后仍稳定复现，判定为系统缺陷。

### 分章节统计

| 章节 | 通过 | 失败 | 说明 |
| --- | --- | --- | --- |
| 1. 认证 / RBAC | 14 | 0 | 登录方式、非法/缺失 Token、67 个受保护接口未登录全 401、普通用户访问后台全 403、租户范围注入 |
| 2. 公共浏览（游客可访问） | 43 | 0 | 首页、搜索、救助站、须知、宠物列表/详情/筛选/分页、商品、活动（含按城市筛选与阶段排序 AC07–AC09）、动态列表/详情/评论/同城/热门 |
| 3. 社区只读基线 | 25 | 0 | 列表字段、封面、作者主页、关注/粉丝/共同关注、话题、城市、搜索、404 |
| 4. 个人中心 / 收藏 / 签到 / 消息 / 上传 | 30 | 0 | PRF09、U02、U04 已修复并通过 |
| 5. 后台只读（3 号站） | 44 | 0 | 仪表盘、趋势、分类、用户、救助站、宠物/申请/须知/商品/活动/订单/举报/动态全量读取 + 跨站隔离 |
| 6. 领养申请全流程 | 20 | 0 | 提交、锁宠、重复/并发 409、撤回、驳回、通过、状态机、时间线、跨站 404 |
| 7. 公益订单与抢购 | 51 | 0 | FL24 已修复并通过；FL23B 覆盖未发布活动直接预热自动发布 |
| 8. 社区写操作与后台治理 | 34 | 0 | CM09 已修复并通过 |
| 9. 后台写操作（商品/宠物/救助站/须知） | 16 | 0 | 增改、上下架、租户字段强制覆盖、校验 |
| 10. 认证注册与登出 | 12 | 0 | 图形/短信验证码一次性、自动注册、注册校验、登出失效、历史账号补哈希 |
| 11. 全局异常与边界 | 15 | 0 | ER11 已修复并通过 |
| 12. 宠物用品售卖 | 11 | 0 | 在售列表/分类/城市筛选/详情、下单校验（未登录 401、数量/手机号 400）、扣库存与销量、库存不足 409 不超卖、我的订单、越权 404、后台订单租户隔离、发货/重复发货 409、跨站发货 404、确认收货状态机 |
| 13. 宠物送养发布与审核 | 16 | 0 | 公开救助站列表、提交校验（未登录 401、字段 400）、待审核用户端不可见、越权 404/普通用户 403、管理端列表/详情/推荐救助站、驳回校验与通知、驳回后修改重提、通过生成宠物档案（个人送养、归属所选站、跨站租户隔离）、重复审核 409、已通过不可改/删、撤回与删除、列表筛选 |

## 二、关键通过项（抽样）

- **认证/RBAC**：用户名密码 / 手机号 / 短信验证码登录；错误密码与不存在账号提示一致；`Bearer ` 前缀；非法 Token 401；未登录访问 67 个受保护接口全部 401；普通用户访问全部 `/admin/**` 全部 403；管理员只能看到本站数据（`admin1` vs `admin3` 的宠物、申请、商品、活动、订单、举报、动态、须知均隔离）。
- **领养**：参数校验 7 项全 400；不存在/已下架宠物 404；已被锁定宠物 409；同一用户重复申请 409；撤回（本人可、他人 404、重复 409）；审核通过/驳回状态机与时间线节点完整；重复审核 409；跨站审核 404；两用户并发抢同一宠物仅 1 成功。
- **抢购**：未预热/未开始/已结束/已关闭活动 409；空对象 `{}` 400；库存 3 的 5 人并发仅 3 成功且无超卖；同一用户限购 1 件；成功后 MQ 异步创建订单 `CREATING → PENDING_SHIP`；19 位订单号 JSON 始终为字符串；发货 / 确认收货状态机与重复操作 409；订单列表按状态筛选与分页。
- **社区**：发帖多图去重 + 封面置顶 + 默认城市；HTML 字符原样保存不发生 XSS 注入（JSON 输出）；4 用户并发点赞计数一致；评论/回复/删除/他人删除 404；关注幂等、关注流、共同关注、粉丝通知；举报首次成功、重复待处理 409、后台处理写入备注；后台下架动态后 C 端不可见。
- **签到/消息/上传**：并发签到仅成功一次、连续天数奖励；未读数、单条/全部已读；上传合法图片返回可访问 URL；他人消息已读不生效（数据隔离）。
- **异常边界**：非法 JSON 400、缺参 400、类型错误 400、405、415、未知路由 404、SQL 注入探测无效果、负数页码不 500、超大分页 size 被限制且不 500。

## 三、缺陷清单与修复（D1–D6 均已修复并回归通过）

### D1【P2】上传接口缺少 `file` 字段返回 HTTP 500
- 接口：`POST /api/upload`
- 用例：U02
- 复现：登录后 `POST /api/upload`（multipart 表单但不含 `file` 字段）
- 期望：HTTP 4xx（400）与规范 `Result` 错误体，提示缺少文件
- 实际：`HTTP 500 {"code":500,"message":"服务器内部错误"}`；后端日志 `MissingServletRequestPartException: Required request part 'file' is not present`
- 根因：`GlobalExceptionHandler` 未处理 `MissingServletRequestPartException` / `MultipartException`，落入兜底 `Exception` 分支
- 建议：在 `GlobalExceptionHandler` 增加对 `MissingServletRequestPartException`、`MultipartException` 的处理，返回 400

### D2【P2】上传超过 5MB 文件返回 HTTP 500
- 接口：`POST /api/upload`
- 用例：U04
- 复现：上传 6MB 的 PNG
- 期望：HTTP 4xx，提示"文件过大/最大 5MB"
- 实际：`HTTP 500 {"code":500,"message":"服务器内部错误"}`；日志 `MaxUploadSizeExceededException: ... exceeds its maximum permitted size of 5242880 bytes`
- 根因：同上，`MaxUploadSizeExceededException` 未在全局异常处理器中映射
- 建议：增加 `MaxUploadSizeExceededException` 处理，返回 400 与可读提示

### D3【P2】编辑资料城市超长返回 HTTP 500
- 接口：`PUT /api/user/me`
- 用例：PRF09
- 复现：`{"city":"城".repeat(40)}`（DB `user.city VARCHAR(32)`）
- 期望：HTTP 400 参数校验错误
- 实际：`HTTP 500 {"code":500,"message":"服务器内部错误"}`；日志 `Data too long for column 'city'`
- 根因：`module/user/dto/UpdateProfileForm.java` 的 `city` 未加 `@Size(max = 32)`（`avatar` 等字段同样缺少长度约束）
- 建议：`UpdateProfileForm.city` 增加 `@Size(max = 32)`，`avatar` 增加合理长度上限；或统一在 service 层截断/校验

### D4【P2】发帖话题（及城市）超长返回 HTTP 500
- 接口：`POST /api/posts`
- 用例：ER11
- 复现：`{"content":" topic 超长测试","topic":"话".repeat(40)}`（DB `post.topic VARCHAR(32)`）
- 期望：HTTP 400
- 实际：`HTTP 500`；日志 `Data too long for column 'topic'`
- 根因：`module/community/dto/PostForm.java` 的 `topic`、`city` 无 `@Size(max = 32)`（`post.city` 同表同长度，存在同样问题）
- 建议：`PostForm.topic`、`PostForm.city` 增加 `@Size(max = 32)`

### D5【P1】抢购完全不传请求体仍可成功锁定资格并创建无收货人订单
- 接口：`POST /api/mall/flash/{activityId}/grab`
- 用例：FL24
- 复现：已预热且有库存的活动，带登录 Token、不带请求体直接 POST
- 期望：HTTP 400（缺少收货人/手机号/地址，且不应消耗库存）
- 实际：`HTTP 200 {"code":200,"data":{"state":"ASYNC_PROCESSING","orderNo":"..."}}`，随后 DB 生成 `mall_order.receiver = NULL, receiver_phone = NULL, address = NULL` 的订单（实测订单 `673493976304582659`，status=1）
- 根因：`FlashController.grab` 使用 `@Valid @RequestBody(required = false) GrabForm form`，请求体缺失时 `form == null`，`@Valid` 不生效；service 未对 `form == null` 显式校验，直接按空收货信息建单；且 `mall_order` 收货字段允许 NULL
- 建议：去掉 `required = false`（缺体自动 400），并在 `FlashService.grab` 入口对 `form == null` 抛参数错误；`mall_order` 三字段加 `NOT NULL` 兜底
- 备注：传空对象 `{}` 时校验正常返回 400（FL23 通过），仅"完全无请求体"可绕过

### D6【P1】500 字评论（合法上限）评论他人动态时 HTTP 500 且评论丢失
- 接口：`POST /api/posts/{id}/comments`
- 用例：CM09（对照用例 CM09B）
- 复现：用户 203 向用户 202 的动态 313 发送 `{"content":"评".repeat(500)}`
- 期望：HTTP 200 创建成功，评论数 0→1
- 实际：`HTTP 500 {"code":500,"message":"服务器内部错误"}`，事务回滚，评论未写入、评论数仍为 0；日志 `Data too long for column 'content'`
- 对照：同一 500 字评论发给自己的动态（`postB`）返回 200 且可正常删除（CM09B 通过）
- 根因：`CommentForm.content` 允许 `@Size(max = 500)`（DB `post_comment.content VARCHAR(500)`），但 `CommunityService.comment()` 在他人动态时发送站内信，内容拼接为 `昵称 + "：" + 评论正文`（最长 500 + 6 字），超出 `message.content VARCHAR(500)` 触发 `Data too long`，整个评论事务回滚
- 建议：通知正文按 `message.content` 上限截断（如正文取前 200 字 + "…"）或扩充 `message.content`；同时建议 `comment()` 中通知发送失败不应回滚已创建的评论（可 try/catch 或异步）
- 影响：评论长度接近 500 字且评论他人动态时必现（约 >493 字）

### 修复记录（2026-12-20 22:28）

| 缺陷 | 修改文件 | 修复内容 | 回归结果 |
| --- | --- | --- | --- |
| D1 / D2 | `common/GlobalExceptionHandler.java` | 新增 `MissingServletRequestPartException`、`MaxUploadSizeExceededException`、`MultipartException` 三个处理器，统一返回 HTTP 400 + 可读提示 | 缺 file → 400「缺少上传文件字段：file」；>5MB → 400「上传文件过大，单个文件最大 5MB」 |
| D3 | `module/user/dto/UpdateProfileForm.java` | `city` 加 `@Size(max=32)`，`avatar` 加 `@Size(max=255)`（与表结构一致） | city 40 字 → 400「city:城市最多 32 字」 |
| D4 | `module/community/dto/PostForm.java` | `topic`、`city` 加 `@Size(max=32)`，`cover` 加 `@Size(max=255)`（一并覆盖 post.city 同源问题） | topic 40 字 → 400「topic:话题最多 32 字」 |
| D5 | `module/mall/controller/FlashController.java`、`module/mall/service/FlashService.java` | 去掉 `@RequestBody(required=false)` 使缺体直接 400；service 入口增加 `form == null` 防御校验（先于 Lua 扣减，不消耗库存）；删除建单时的 null 分支 | 无请求体 → 400「请求体格式错误」，库中收货信息为 NULL 的订单数 = 0 |
| D6 | `module/user/service/MessageService.java`、`module/community/service/CommunityService.java` | 评论通知正文取评论前 200 字 + 「…」；`MessageService.send` 落库前对 title(100)/content(500) 做防御性截断（保护所有通知场景） | 500 字评论他人动态 → 200 创建成功，评论数 0→1，通知正常送达 |

回归命令与第五节一致：重置 `schema.sql + data.sql + test_data.sql`、`FLUSHDB` 后执行 `node qa/api_full_test.mjs`，结果 **PASS=315 / FAIL=0 / INFO=1，ROUTES 97/97**（含新增宠物用品售卖接口 SP01–SP11）；后端日志 `unhandled exception` 计数为 0。

## 四、观察项（2026-12-20 22:32 已全部修复）

1. **未知路由 404 响应体不统一**（ER07）——已修复。原返回 Spring 默认 `{"timestamp","status":404,"error":"Not Found","path"}`。新增 `common/ApiErrorController.java` 接管 `/error`（实现 `ErrorController`，替换 BasicErrorController），按 HTTP 状态映射为统一 `Result` 结构并强制 `application/json`；方法标记 `@Anonymous`，保证未登录访问不存在的 `/api/**`、`/admin/**` 路径也返回 404 而非 401。回归：`GET /api/not-exist-route-qa` → HTTP 404 `{"code":404,"message":"请求的资源不存在"}`；静态文件 `/files/not-exist-qa.png` → 同样返回 404 `Result`。
2. **他人消息标记已读无反馈**（MS06）——已修复。`MessageService.markRead` 先按 id 查询消息：不存在或不属于当前用户时抛 `BizException(NOT_FOUND, "消息不存在")`，按项目约定返回业务码 404（HTTP 200）；本人消息重复标记仍幂等成功。回归：202 越权标记 203 的消息 903 → 业务码 404，903 保持未读；不存在消息 999999 → 业务码 404；MS05 重复标记本人消息仍 200。
3. **发帖城市字段**与 D4 同源：已在 D4 修复中一并给 `PostForm.city` 增加 `@Size(max = 32)`。

观察项修复后再次重置基线回归：**PASS=300 / FAIL=0 / INFO=1，ROUTES 88/88**，后端日志 `unhandled exception` 为 0。

### 功能增强回归（2026-12-20 23:18）

针对“管理端发布城市活动后用户端看不到”与“多个抢购商品需要轮播”两项需求，后端调整如下，并新增用例回归：

- `ActivityVO` 新增 `city`、`shelterName`；`city` 由救助站地址解析（如「武汉市洪山区…」→「武汉」），与前端城市选择器口径一致。
- `GET /api/home`、`GET /api/mall/activities` 新增可选参数 `city`：传入时仅返回该城市救助站的活动，并按 `ONGOING → NOT_STARTED → SOLD_OUT → ENDED` 排序；不传时保持原列表行为（向后兼容，原有 AC01–AC06 不变）。
- `FlashService.warmup` 对未发布草稿活动（status=0）预热时自动发布为 status=1，管理端按钮对应改为「预热并发布」；`phase` 对 status=0 的活动返回 `DRAFT`（管理后台显示「未发布」），避免草稿活动因时间已到而误显示为「进行中」。
- 回归结果：AC07（上海同城 10 个活动筛选与阶段排序）、AC08（「上海市」写法兼容、无站城市北京返回空）、AC09（`/api/home?city=` 聚合过滤）与 FL23B（草稿直接预热自动发布并 C 端可见）全部通过；**PASS=304 / FAIL=0 / INFO=1，ROUTES 88/88**。

## 五、复跑方法

```bash
# 先按 README 配置环境变量：MYSQL_USER / MYSQL_PASSWORD / REDIS_PASSWORD
mysql -u"$MYSQL_USER" -p"$MYSQL_PASSWORD" --default-character-set=utf8mb4 < zhuazhua-server/sql/schema.sql
mysql -u"$MYSQL_USER" -p"$MYSQL_PASSWORD" --default-character-set=utf8mb4 < zhuazhua-server/sql/data.sql
mysql -u"$MYSQL_USER" -p"$MYSQL_PASSWORD" --default-character-set=utf8mb4 < zhuazhua-server/sql/test_data.sql
redis-cli -a "$REDIS_PASSWORD" FLUSHDB
node qa/api_full_test.mjs
```

脚本末尾自动输出 `SUMMARY: PASS/FAIL/INFO | ROUTES x/88` 并写入 `qa/api_full_results.json`（含每个用例的章节、断言详情、路由命中次数、未覆盖清单）。

## 六、结论

全系统 97 个接口（含新增宠物用品售卖 9 个接口）已 100% 实际调用覆盖，316 个检查点回归后 **315 通过、0 失败**（1 项为信息记录）。首轮发现的 6 个缺陷（D1–D6）与 2 项观察项均已修复并通过同一脚本回归；宠物用品售卖链路（独立库存与销量、下单防超卖、订单状态机、后台租户隔离与发货）全部通过。核心业务链路（认证鉴权、租户隔离、领养状态机与并发锁宠、抢购预热/限购/防超卖/MQ 异步建单、订单状态机、社区读写治理、签到消息上传）均正确，异常路径规范。
