> 本轮汇总（2026-11-18）：[当前32项核对](逐条验收.md) · [发布记录与本轮完整流程](release-record-20261118.md)。下文保留各次实测的原日期及版本。

# 最终版验收记录

2026-11-06 在 Windows 本机使用 Java 21、Spring Boot 3、MySQL 8、真实浏览器分别验证开发与生产模式。业务数据按演示、隔离测试与空库复验分开。本文为本次发布的结果，一、二周记录保留当时版本。

| 核对内容 | 实际结果与证据 |
|---|---|
| 数据结构与种子 | 真实新空库依次执行 schema.sql、seed.sql。16 张表，1687 行，每表至少 10 条，32 项一致性检查的违反数均为零。[结果](api-test/final/empty-database.json) |
| 构建与接口 | Maven package 成功，28 项单元测试通过；Vue 生产构建成功；最终 JAR 启动并导出 58 个操作。[OpenAPI](api-doc/openapi-1.0.0.json) |
| 认证和数据隔离 | Newman 60 个请求、196 项断言通过。含注册、登录、失效令牌、角色与单据归属。[集合](api-test/week1.postman_collection.json) · [结果](api-test/final/auth-newman.json) |
| 业务接口 | Newman 133 个请求、266 项断言通过，含正常、异常及拒绝场景。[集合](api-test/final/business.postman_collection.json) · [结果](api-test/final/newman.json) |
| HTTP 场景与事务 | 151 项 HTTP 检查，15 项状态日志、并发与数据库故障注入检查通过。[HTTP](api-test/final/http.json) · [数据库](api-test/final/transactions.json) |
| 桌面与手机 | 桌面异常流 20 项、28 次业务写请求；390 像素宽度正常流 19 项、22 次业务写请求，均从 Vue 界面触发。含跨角色操作、旧布局 409、双图读取、越权拒绝与单展统计。[桌面](api-test/week3-browser-incident.json) · [手机](api-test/week3-browser-normal.json) |
| 账号管理与历史记录 | 按停用账号名查询，从页面启用并恢复停用；归还后仍可展开带展签的历史分配。[记录](api-test/final/history-admin.json) |
| 文件校验 | PNG、JPEG、WebP 均上传成功；伪装图片、空文件及超过 10 MiB 限制的文件均以 400 拒绝。[结果](api-test/final/files.json) |
| 生产配置 | Nginx 实际提供前端成品，转发至 prod JAR；探针 UP，登录与详情刷新成功，文档入口返回 404。浏览器请求没有外部来源。[结果](api-test/final/production.json) |
| 交付材料 | 使用已发 Word 模板；报告含中英文摘要、五章、参考文献、AI 附录、真实截图及 Java 关键代码。PPT 经 v1.0.3 修订为 20 页，视频含 13 段真实界面操作和普通话讲解。 |

不同测试套件覆盖范围有交叉，上述数字各自计数。图片用于模拟交接场景。总计划中 T10 的容器实机和国内公网两项仍待环境，学生独立复核按实际发生后登记。

## 复跑

使用隔离的空测试库，与演示库分开。提供 `API_BASE_URL`、`DEMO_PASSWORD` 等进程环境变量。MySQL 回滚专项仅接受专用测试库名，对测试中的单据注入临时数据库触发器，执行者需有相应数据库权限。不要指向公共部署。

- 业务集合可导入 Postman 或 Apifox，配置 base_url 与 demo_password；文件请求使用 backend/storage/demo 下的随包图片。集合在 Newman 中使用项目根目录作为 working directory。身份集合含签名过期/错误令牌样例，完整重放方式见 scripts/run-api-tests.cjs 与 [测试说明](api-test/week2-testing.md)。
- HTTP 集成脚本为 scripts/check-week2.py，事务核对为 scripts/check-week2-transactions.py，附件校验为 scripts/check-final-files.py（Python、requests、Pillow）。
- 浏览器验收脚本为 scripts/check-week3-browser.cjs。另备 playwright-core 和可用 Chromium 浏览器，设置 BROWSER_TEST_TOOLS、EDGE_PATH、W3_UI_BASE、DEMO_PASSWORD；W3_FLOW=incident 验异常流，normal 验手机正常流。每次新建独立业务数据。复跑会刷新相应结果文件，请在工作副本操作。
- 完整课程路径和逐项指标见[课程学习映射](course-learning-map.md)、[评分清单](course-requirements-checklist.md)与[数据库设计](database-design.md)。

## 冻结与解压复验

后端接口版本 1.0.0，上一个提交标签 v1.0.1。本次交付检查发现快速切换页面时本地预览可能向已断开的连接发送图片。修复后专门验证了请求取消后的下一次健康请求，并从解压目录运行 JAR 和前端成品，在全新种子数据库登录、打开布展图、刷新深链接。两次统计回归应在其他测试停止写入同一隔离库后运行，避免其他用例改变分页与聚合的对照样本。

复跑预览中断专项：在完整发布包根目录执行 `node --test scripts/preview-local.test.cjs`；生产模板保留原请求 Host 与端口，登录与读取私有记录使用同源接口。

## v1.0.2 提交核对

个人评分与 4.1—4.9 条逐项判定见[逐条验收](逐条验收.md)。补齐 data.sql 同名种子，纠正注册及健康探针文档，补全空申请备注的日志。完整运行包使用重新构建的 JAR 和前端，接口版本仍为 1.0.0。

## 当前工作副本

2026-11-09 的新增功能、34 项单元测试、17 表空库初始化和界面检查见[本轮修订记录](refinement-record.md)。本页旧版的测试数字代表各自当时的执行结果，不替代新增版本验收。
