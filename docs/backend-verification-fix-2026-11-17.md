# 隔离验证问题修复与复测

日期：2026-11-17。完整结果见 [本轮实际执行记录](api-test/backend-fix-20261117.json)。

## 1. 原因与处理

初次隔离启动命令在工具执行前被自动审批拒绝，返回内容仅为 `blocked by policy`，未提供细分规则。该次拒绝没有产生 Java 应用异常，不能据此判断后端业务出错。

重新准备验证环境时，使用本机 MySQL 管理客户端创建两套全新测试库和临时专用账号。应用账号只对这两套库具有 SELECT、INSERT、UPDATE、DELETE、ALTER 权限；JWT 测试密钥临时生成。不解密现有数据库或模型密钥，不创建目录联接，不将测试上传文件写入日常预览的存储目录。实际隔离应用启动和健康检查成功。

启用 12 项 MySQL 助理集成测试后，定位到 `acceptanceHistoryFailureRollsBackExhibition` 的环境依赖：原测试创建触发器制造数据库错误；本机开启二进制日志，普通测试账号创建触发器会收到 MySQL 1419，提示需要 SUPER 权限。

已将该项故障注入改为临时 CHECK 约束：只拒绝目标草稿从 GENERATED 写入 ACCEPTED。调用仍真实执行 MySQL 写入，在最后的采用历史更新处产生错误 3819，并检查展览介绍及草稿状态一起回滚。测试后删除该约束。没有赋予应用账号全局 SUPER，也没有调整 MySQL 的二进制日志或全局信任设置。

MySQL 驱动将此 CHECK 错误交给 Spring 时，可能归为 `UncategorizedSQLException`。测试按 `DataAccessException` 接收并进一步断言底层 SQL 错误码确为 3819，避免用任意异常冒充预定的数据库失败。

## 2. 本轮实际结果

| 验证 | 结果 |
|---|---|
| 新库 schema.sql → seed.sql | 两套独立新库成功初始化 |
| 新种子一致性检查 | 34 项，全部零违例 |
| Java 21 隔离 JAR | 健康接口 200/UP |
| 业务主流程、异常、权限与查询 | 151 项通过 |
| 多表故障回滚与真实并发 | 15 项通过 |
| Java 测试与 Maven package | 46 项通过，失败 0、错误 0、跳过 0；含 12 项 MySQL 助理集成测试 |
| 临时账号 | 已删除；测试数据库保留供本机复核 |
| 模型调用 | 使用受控测试替身，没有付费模型请求 |
| 现有日常预览 | 单独运行，未将上述测试写入其业务库 |

151 项业务检查包含申请、审批、入场交接、布展、开展、撤展、损伤处理、物主确认归还、非法状态、越权和统计。15 项专项包含第二件开展日志失败时整批回滚、归还确认失败时保管与交接回滚、布局保存冲突恢复，以及同一资源或归还/异常竞争。

## 3. 同时修正的产物

- `database/verify-seed.sql` 原先只枚举首版 16 张表，现补入 `user_permission_audit`，明确验证 17 张主要业务与审计表各不少于 10 行。
- 新增“所有表均已分类”检查，后续增加表却没有确定种子口径时会报出，不再漏检。
- `assistant_draft` 是运行时助理请求与采用记录，单独检查新库初始为空；主要表计数和辅助历史分开列出，不伪造模型调用来填充历史。若教师要求连运行时辅助记录也统一准备演示条目，应以明确标注的演示数据另行处理。
- 独立 `docs/er-diagram.svg` 已补齐为 18 表，与数据库说明中的模型一致；可使用 `python scripts/update-er-diagram.py` 离线重建。

## 4. 复现方式

交付的 `scripts/verify-isolated-local.py` 已按以下路径配置方式实际执行通过。需要 Python 3、Java 21、Maven、独立本机 MySQL 8；先正常构建后端，使 JAR 和 Maven 依赖缓存存在。脚本使用离线 Maven 构建复测。

设置以下环境变量，所有路径按本机修改：

| 变量 | 用途 |
|---|---|
| `YIRI_VERIFY_WORK` | 本次验证输出目录，建议在 E 盘；保存日志、测试上传及 JSON 结果 |
| `MYSQL_CLIENT` | MySQL 客户端可执行文件路径 |
| `MYSQL_TEST_OPTIONS` | 项目目录外的本机 MySQL 管理客户端配置文件；不提交口令文件 |
| `MYSQL_TEST_PORT` | 本机独立测试 MySQL 端口，默认 33307，主机固定为 127.0.0.1 |
| `JAVA_HOME` | Java 21 安装目录 |
| `MAVEN_COMMAND` | Maven 命令完整路径，例如本机的 mvn.cmd |
| `MAVEN_REPO` | 预先准备好的本地 Maven 缓存目录 |
| `TEMP`、`TMP` | 本次验证临时目录，建议在 E 盘 |
| `YIRI_VERIFY_API_PORT` | 隔离应用端口，默认 18107；已占用会拒绝启动 |

从项目根目录执行：

```powershell
python scripts/verify-isolated-local.py
```

管理客户端用于准备全新测试库、临时账号及核心故障注入；它应仅连接本机专用开发 MySQL。应用测试账号按库限权，验证结束后删除。两个数据库名均以 `yiri_w3_` 或 `yiri_assistant_it_` 和本次时间命名，SQL 注入/故障测试只落在新建库中。请勿将该验证器指向正式业务 MySQL。

结果写到 `YIRI_VERIFY_WORK/verification-results.json`，构建日志和 API 结果在同一目录；其中不输出数据库口令或 JWT。未完成的阶段会保持失败状态，并保留本机日志以便诊断。

## 5. 尚需外部环境的事项

本次解决了隔离运行、集成测试及种子检查/图示问题。Docker Engine 在本机仍不可用，容器启动、卷持久化及恢复还需要可用的 Docker 环境。报告、PPT、总演示视频和新 Git tag 的统一冻结仍按交付计划完成；本次测试结果不能替代这些材料。

容器配置、ER 实体、文档链接和辅助脚本另有 [14 项结构检查](api-test/backend-fix-structure-20261117.json)通过，其中明确标记未执行容器运行验收。
