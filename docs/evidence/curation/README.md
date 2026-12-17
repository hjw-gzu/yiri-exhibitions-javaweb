# 策展室实测记录

## 业务录像
[浏览器请求](browser.tsv)按操作发生顺序记录方法、路径与 HTTP 状态。签收前后检查同一笔借展。主演示中的《春信 · 花鸟小展》使用展览 61005、实物 CMA-REPLICA-143237、借展 61021 和异常 14。切换到另一位作品提供者后，同一笔单据返回 404。作品 61021 是删除测试用的《水岸晨光》，与同号借展属于两张表。已关联实物的作品 61020 删除返回 409。

[征集邀请函](invite.png)由页面直接导出。[启动复测](health.json)记录本机首页、后端、展览数量和本地路线结果。[前端与预览测试](node-results.txt)共 6 项。重新执行时，在项目根目录运行 `node --test scripts/curation.test.mjs scripts/preview-local.test.cjs`。

## 事务演示
技术视频中的《折页 · 东墙》使用另一座隔离库，数据库从空库初始化，编号与上文分开。展位竞争结果见 [race.json](race.json)，两次响应为 409 与 200，两份布局分别保存 0 与 1 项。[接口准备记录](intro-http.json)保留了预期的冲突响应。

[查询语句](queries.json)对照[开展前](before.json)、[第二笔日志写入失败后](rolled-back.json)与[解除故障重新开展](after.json)。失败后前两份结果逐项相同。成功后展览和两张借展单均为 ON_DISPLAY，版本号由 3 变为 4，新增 2 条开展日志。故障仅在独立测试库中注入，正常建库脚本没有测试触发器。

[Java 结果](suite-proof.json)按测试类汇总，12 类共 62 项。连接 MySQL 的三类为 ArtworkDeletionIntegrationTest、AssistantIntegrationTest 和 HandoverDossierIntegrationTest，分别运行 6、12、2 项。[版本信息](public-source.json)列明公开源码提交与改动文件。
