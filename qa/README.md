# QA 脚本与报告

本目录保存接口全量回归、演示数据脚本与测试报告，供本地复现使用。

## 目录内容

| 文件 | 说明 |
|---|---|
| `api_full_test.mjs` | 全量接口回归（331 项检查，覆盖 109 条路由），Node 22+ |
| `ui_responsive.mjs` / `ui_shots.mjs` | UI 响应式检查与页面截图脚本（需本机 Chrome + Playwright Core） |
| `demo_supply_orders.mjs` | 为演示库生成 4 笔宠物用品订单 |
| `demo_pet_submissions.mjs` | 为演示库生成 4 条送养申请（含 1 条审核通过） |
| `demo_redis_resync.mjs` | 从演示库恢复后重建 Redis 抢购预热数据 |
| `API_FULL_TEST_REPORT.md` | 最新全量接口回归报告 |
| `TEST_REPORT.md` | 首轮全量接口 + UI 测试报告 |
| `FIX_REGRESSION_REPORT.md` | 缺陷修复后回归报告 |

## 运行前置条件

1. 后端已在 `http://127.0.0.1:8081` 启动，MySQL / Redis / RabbitMQ 可用。
2. 设置环境变量（脚本不内置任何口令）：

```bash
export MYSQL_USER=root
export MYSQL_PASSWORD=your-mysql-password
export REDIS_PASSWORD=your-redis-password
# 可选：export REDIS_CLI=redis-cli  API_BASE=http://127.0.0.1:8081
```

3. 重置为 QA 专用基线（`demo_seed` 与 `test_data` 的 ID 空间不兼容，勿混用）：

```bash
mysql -u"$MYSQL_USER" -p"$MYSQL_PASSWORD" --default-character-set=utf8mb4 < zhuazhua-server/sql/schema.sql
mysql -u"$MYSQL_USER" -p"$MYSQL_PASSWORD" --default-character-set=utf8mb4 < zhuazhua-server/sql/data.sql
mysql -u"$MYSQL_USER" -p"$MYSQL_PASSWORD" --default-character-set=utf8mb4 < zhuazhua-server/sql/test_data.sql
redis-cli -a "$REDIS_PASSWORD" FLUSHDB
node qa/api_full_test.mjs
```

脚本会在 `qa/` 下生成 `api_full_results.json` 与运行日志，均已被 `.gitignore` 忽略。

## Realistic demo seed（增量）

在 `schema.sql + data.sql + demo_seed.sql` 已导入、后端 / MySQL / Redis / RabbitMQ 运行时执行：

```bash
node zhuazhua-server/sql/gen_realistic_seed.mjs
node zhuazhua-server/sql/apply_realistic_seed.mjs
```

增强脚本只面向 `demo_seed` ID 空间，检测到 `test_data.sql` 的 201+ 测试用户会拒绝执行；不会重建表，也不会 `FLUSHDB`，只清理并重建 `flash:*` 抢购缓存。脚本可重复执行。

演示账号口令统一为 `123456`（仅本地演示账号；数据库存储 Hutool BCrypt 哈希）。脚本不会创建额外账号或将真实凭据写入仓库。
