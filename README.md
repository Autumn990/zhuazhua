<div align="center">

# 爪爪星球 · ZhuaZhua Planet

**面向流浪动物救助站、领养人与志愿者的全栈公益平台**：覆盖宠物领养与用户送养审核、公益限时抢购、宠物用品商城、同城社区，以及按救助站隔离的多租户管理后台与平台治理中心。

[![Java](https://img.shields.io/badge/Java-17-ED8B00?style=flat-square&logo=openjdk&logoColor=white)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-2.7.18-6DB33F?style=flat-square&logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Vue](https://img.shields.io/badge/Vue-3.5-4FC08D?style=flat-square&logo=vuedotjs&logoColor=white)](https://vuejs.org/)
[![MySQL](https://img.shields.io/badge/MySQL-8.0-4479A1?style=flat-square&logo=mysql&logoColor=white)](https://www.mysql.com/)
[![Redis](https://img.shields.io/badge/Redis%20%2B%20RabbitMQ-6%2B%20%2F%203.x-DC382D?style=flat-square&logo=redis&logoColor=white)](https://redis.io/)

<img src="docs/images/01-web-home.png" alt="爪爪星球 Web 用户端首页" width="100%" />

</div>

---

## 项目亮点

- **公益限时抢购的并发闭环**：`seckill.lua` 在 Redis 中原子完成时间窗校验、一人一份限购、活动状态与库存扣减；RabbitMQ 异步建单（支持 `zhuazhua.mq.prefix` 队列隔离与发送端 Confirm/Returns 回调），消费端以 Redisson 锁（`lock:order:{activityId}:{userId}`，看门狗续期）+ 事务内「幂等日志 + `stock > 0` 乐观扣减 + 唯一索引兜底」落单，业务失败或重试耗尽经死信队列与 `seckill-rollback.lua` 自动归还库存与资格；正价订单支持 15 分钟超时自动关单并回补库存/名额。
- **缓存治理三件套**：`CacheClient.queryWithMutex` 以空值短 TTL（2 分钟）防穿透、`SETNX` 互斥锁 + `unlock.lua` 防击穿、随机 TTL 抖动防雪崩；写操作通过 `deleteAfterCommit` 在事务提交后删除缓存，保证先更新数据库再删缓存。
- **按救助站隔离的多租户与平台治理模型**：`RefreshTokenInterceptor` + `AuthInterceptor` 完成会话续期、`@Anonymous` 白名单与 `@RequireRole` 角色校验；MyBatis-Plus `TenantLineInnerInterceptor` 对 9 张业务表自动追加 `shelter_id` 条件。平台超管（`PLATFORM_ADMIN`）拥有独立管理菜单，覆盖机构认证审批、全站用户治理（禁用联动踢下线）、跨城社区内容治理与操作审计日志（`audit_log`）。
- **用户送养审核状态机**：个人送养先写入独立 `pet_submission` 表（0 待审核 / 1 已通过 / 2 已驳回 / 3 已撤回），不会提前暴露到 C 端；审核采用 `WHERE status = 0` 条件更新防并发重复审批，通过时临时切换租户上下文归档到指定救助站，各状态变更均发送站内信。
- **三端一致的全栈交付与回归**：Web / 管理后台 / 小程序 H5 共用一套 Design Tokens；后端 22 张业务表（含 `audit_log`），配套 **8 个测试类（48 个用例）** 与 331 项接口回归检查点，覆盖鉴权越权、租户隔离、状态机、幂等、并发抢购、超时关单与审计日志。

---

## 系统界面

<table>
  <tr>
    <td width="50%"><img src="docs/images/02-pet-adoption.png" alt="宠物详情与领养申请" width="100%" /><br/><sub><b>宠物详情</b>：健康档案、救助站认证信息与领养申请入口</sub></td>
    <td width="50%"><img src="docs/images/03-flash-sale.png" alt="公益限时抢购" width="100%" /><br/><sub><b>公益抢购</b>：分场倒计时、剩余库存与每人限购 1 份</sub></td>
  </tr>
  <tr>
    <td width="50%"><img src="docs/images/04-admin-dashboard.png" alt="救助站管理后台工作台" width="100%" /><br/><sub><b>管理后台</b>：30 日领养 / 订单趋势、待办事项与快捷操作</sub></td>
    <td width="50%"><img src="docs/images/05-admin-flash-sale.png" alt="抢购活动管理" width="100%" /><br/><sub><b>活动管理</b>：库存进度、Redis 预热状态与库存监控</sub></td>
  </tr>
  <tr>
    <td width="50%"><img src="docs/images/06-mp-home.png" alt="小程序端 H5 首页" width="100%" /><br/><sub><b>小程序端（H5）</b>：首页推荐、公益抢购轮播与底部导航</sub></td>
    <td width="50%"></td>
  </tr>
</table>

> 截图取自本地演示库（`demo_seed.sql`），分辨率 1440×900。

---

## 系统架构

<img src="docs/images/architecture.png" alt="爪爪星球系统架构图" width="100%" />

**公益抢购主链路**：

<img src="docs/images/flash-sale-sequence.png" alt="公益限时抢购主链路时序图" width="100%" />

### 技术栈

| 模块 | 技术选型 | 版本 |
| :--- | :--- | :--- |
| 语言与运行时 | Java（Maven 3.8+ 构建） | 17 |
| 后端框架 | Spring Boot、Spring MVC、Bean Validation、Spring AMQP | 2.7.18 |
| 持久层 | MyBatis-Plus（租户拦截器、分页插件）、MySQL Connector/J | 3.5.5 / 8.0.30 |
| 数据库 | MySQL | 8.0 |
| 缓存与并发 | Redis（Lettuce）、Redisson、Lua 脚本 | 6+ / 3.23.5 |
| 消息队列 | RabbitMQ（Direct 交换机 + 死信队列 + 手动 ACK） | 3.x |
| 工具与文档 | Hutool、Lombok、springdoc-openapi（Swagger UI） | 5.7.17 / 1.7.0 |
| Web 用户端 | Vue、Vue Router、Pinia、Axios、Vite | 3.5.12 / 4.4.5 / 2.2.4 / 1.7.7 / 5.4.8 |
| 管理后台 | 同 Web 基础栈 + Element Plus、ECharts | 2.8.4 / 5.5.1 |
| 小程序端（H5） | Vue、Vue Router、Vite | 3.5.12 / 4.4.5 / 5.4.8 |
| 测试与 QA | JUnit 5、MockMvc、Node 22 原生 fetch、Playwright Core | 1.49.1 |

---

## 快速开始

### 1. 环境依赖

| 依赖 | 版本 | 默认地址 |
| :--- | :--- | :--- |
| JDK | 17+ | — |
| Maven | 3.8+ | — |
| Node.js | 18+（QA 脚本需要 22+） | — |
| MySQL | 8.0 | `127.0.0.1:3306` |
| Redis | 6+ | `127.0.0.1:6379` |
| RabbitMQ | 3.x | `127.0.0.1:5672` |

### 2. 配置本地参数

```bash
cp zhuazhua-server/src/main/resources/application-example.yaml \
   zhuazhua-server/src/main/resources/application-local.yaml
```

`application-local.yaml` 已被 `.gitignore` 忽略，仓库只保留占位符模板。也可用环境变量覆盖（生产环境请配合 `.env.example` 使用 `SPRING_PROFILES_ACTIVE=prod`）：

| 环境变量 | 默认值 | 说明 |
| :--- | :--- | :--- |
| `SPRING_PROFILES_ACTIVE` | `local` | 激活的 Spring Profile（生产使用 `prod`） |
| `MYSQL_HOST` / `MYSQL_USER` / `MYSQL_PASSWORD` | `127.0.0.1` / `root` / 空 | MySQL 连接 |
| `REDIS_HOST` / `REDIS_PASSWORD` | `127.0.0.1` / 空 | Redis 连接 |
| `RABBIT_HOST` / `RABBIT_USER` / `RABBIT_PASSWORD` | `127.0.0.1` / 空 / 空 | RabbitMQ 连接 |
| `SMS_MOCK_CODE` | 空（默认禁用） | 仅本地/测试显式配置固定短信验证码 |
| `ALLOW_LEGACY_DEFAULT_PASSWORD` | `false` | 是否允许无密码哈希的历史演示账号使用 `123456` 首次登录 |
| `ALLOW_MOCK_PAY` | `false` | 仅本地测试可显式开启模拟支付，生产默认关闭 |
| `UPLOAD_DIR` | `./uploads` | 公开图片上传目录（不提交仓库） |
| `PRIVATE_UPLOAD_DIR` | `./private-uploads` | 救助站私有认证材料目录（需鉴权访问，不提交仓库） |

### 3. 初始化数据库

```bash
mysql -uroot -p --default-character-set=utf8mb4 < zhuazhua-server/sql/schema.sql
mysql -uroot -p --default-character-set=utf8mb4 < zhuazhua-server/sql/data.sql
```

可选：启动后端后一键导入完整演示数据（7 个城市救助站、46 个用户、44 只宠物、18 个抢购活动、56 条动态等），并自动预热进行中的活动、同步已购用户：

```bash
export MYSQL_USER=root MYSQL_PASSWORD=your-mysql-password
export REDIS_PASSWORD=your-redis-password
node zhuazhua-server/sql/apply_demo_seed.mjs
```

> 可用变量：`MYSQL_BIN`、`MYSQL_USER`、`MYSQL_PASSWORD`、`REDIS_CLI`、`REDIS_PASSWORD`、`API_BASE`（默认 `http://127.0.0.1:8081`）、`DEMO_PASSWORD`。
> `demo_seed.sql`（及扩展 `realistic_seed.sql`）与 QA 用的 `test_data.sql` ID 空间不兼容，请勿混用。

### 4. 启动后端（8081）

```bash
cd zhuazhua-server
mvn spring-boot:run
```

- Swagger UI（默认/本地环境启用，`prod` 自动关闭）：<http://127.0.0.1:8081/swagger-ui.html>
- OpenAPI JSON：<http://127.0.0.1:8081/v3/api-docs>

### 5. 启动前端三端

```bash
cd frontend-web   && npm install && npm run dev   # Web 用户端      http://localhost:5173
cd frontend-admin && npm install && npm run dev   # 管理后台        http://localhost:5174
cd frontend-mp    && npm install && npm run dev   # 小程序 H5 预览  http://localhost:5175
```

### 容器化一键启动

复制 `.env.example` 为 `.env` 并替换真实密钥后执行：

```bash
docker compose up --build -d
```

### 演示账号（演示库 / 基础种子）

本地演示可在 `application-local.yaml` 显式配置 `zhuazhua.sms.mock-code: 123456` 和 `zhuazhua.auth.allow-legacy-default-password: true`；生产默认禁用。

- **平台超管（管理后台 `5174`，导入 `demo_seed.sql` 后可用）**：`platform_admin`（`PLATFORM_ADMIN`，跨站机构认证审批、全站用户治理、社区内容治理与操作审计日志）。
- **救助站管理员（管理后台 `5174`）**：`admin1`（阳光流浪动物救助站）、`admin2`（暖心宠物之家），导入 `demo_seed.sql` 后另有 `nuanzhua_bj`、`zhujiang_gz`、`rongcheng_cd`、`xihu_hz`、`jiangcheng_wh`。
- **Web / 小程序**：用户名 `xiaonuan`、`buding_mama` 等，密码 `123456`；手机验证码登录 `13800000001` ~ `13800000005`（需开启 Mock 短信）。

---

## 测试

```bash
cd zhuazhua-server
# 全量 8 个测试类（48 个用例，需 MySQL / Redis / RabbitMQ）
mvn test

# 无外部 DB 依赖的单元测试（23 个用例）
mvn test -Dtest="AuthSecurityDefaultsTests,UploadControllerTests,AuditRemediationUnitTests"
```

---

## 目录结构

```text
ZhuaZhua-Planet/
├─ zhuazhua-server/                      # Spring Boot 后端（:8081）
│  ├─ Dockerfile
│  ├─ sql/
│  │  ├─ schema.sql                      # 22 张业务表（含 audit_log）
│  │  ├─ data.sql                        # 基础种子（2 个救助站、6 只宠物等）
│  │  ├─ demo_seed.sql / apply_demo_seed.mjs
│  │  ├─ realistic_seed.sql / apply_realistic_seed.mjs
│  │  └─ test_data.sql                   # QA 专用数据
│  ├─ src/main/java/com/zhuazhua/
│  │  ├─ cache/ common/ config/ mq/ security/
│  │  └─ module/{user,pet,mall,community,shelter}/
│  ├─ src/main/resources/
│  │  ├─ application.yaml / application-example.yaml / application-prod.yaml
│  │  └─ lua/                            # seckill.lua / seckill-rollback.lua / unlock.lua
│  └─ src/test/java/com/zhuazhua/        # 8 个测试类（48 个用例）
├─ frontend-web/                         # Web 用户端（Vue 3 + Vite，:5173）
├─ frontend-admin/                       # 救助站管理后台 & 平台治理（Element Plus + ECharts，:5174）
├─ frontend-mp/                          # 小程序端 H5 预览（Vue 3 + Vite，:5175）
├─ ui-prototypes/                        # 高保真 UI 原型与共享 design-tokens.css
├─ qa/                                   # 接口回归脚本、UI 巡检脚本与测试报告
├─ docs/images/                          # README 系统截图
├─ .github/workflows/ci.yml              # CI（后端单测 + 三端前端构建）
├─ docker-compose.yml / .env.example     # 容器编排与环境变量模板
└─ README.md
```

---

## 开发说明

- 三端样式共用 `ui-prototypes/01-design-system/design-tokens.css`，请勿移动该目录。
- 小程序端路由集中在 `frontend-mp/src/router.js`，新增页面需同时注册路由与 `pages.json` 标题。
- 运行时上传图片保存在 `zhuazhua-server/uploads/` 与 `zhuazhua-server/private-uploads/`（均已忽略），部署时需持久化这两个目录。
- 生产环境务必启用 `SPRING_PROFILES_ACTIVE=prod`（自动关闭 Swagger/OpenAPI、收敛日志级别、禁用 Mock 短信/默认口令/Mock 支付），并为 `/admin/**` 配置 HTTPS。
