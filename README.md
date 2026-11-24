# 一日策展

软工2401班 · 黄静雯 · Java Web 后端开发技术个人课程设计。

面向书店、画廊和社区文化空间的微展览协作平台。作品资料与实体展品分别建模，通过四个角色完成征集、审批、二维布展、入场接收、安装、开幕、异常复核和物主签收。小一策展助手支持根据已批准作品生成介绍和展签，经人工编辑确认后保存。

## 11 月 24 日预审材料

本次本地预审版本为 `v1.2.3-rc.5`。课程设计报告共 144 页，第 4.13 节集中展示后端技术、源码和真实运行截图，收录总体功能结构图、业务流程图、18 张实体属性图与 4 张物理 E-R 图。[可编辑数据库与业务模型](docs/一日策展数据库与业务模型.drawio)。系统代码沿用 `v1.2.2`。20 页演示文稿与投影 PDF 同步更新，第 10–19 页结合源码和复测记录讲解后端实现。先看[按老师清单逐项核对的结果](docs/提交前自查.md)。

| 视频 | 时长 | 看什么 |
|---|---|---|
| [项目展示](视频/一日策展_项目展示.mp4) | 3 分 04 秒 | 展览目录与馆藏图录、角色工作台、布展图、交接核对、Knife4j |
| [操作演示](视频/一日策展_操作演示.mp4) | 2 分 02 秒 | 同一单据从申请到签收，00:52 起看异常，01:43 起看另一位提供者被拒绝 |
| [完整运行演示](运行演示.mp4) | 3 分 18 秒 | 按个人项目 3–5 分钟要求展示完整业务操作 |

[课程设计报告随附说明（PDF）](课程设计报告附件_AI使用说明.pdf)可与报告一同提交。

## 验收入口

- [32项课程要求核对](docs/逐条验收.md)、[课程内容与源码映射](docs/course-learning-map.md)、[从零完成一次策展](docs/从零完成一次策展.md)。
- [144 页教师模板报告（Word）](课程设计报告.docx)、[报告 PDF](课程设计报告.pdf)、[报告随附的 AI 使用说明](docs/ai-usage-statement.md)。
- [20 页动态演示 PPT](项目演示.pptx)、[3 分 18 秒实际操作视频](运行演示.mp4)。
- [逾期归还和交接核验](docs/release-record-20261120.md) · [接口导出](docs/api-doc/openapi-current.json) · [数据库设计与 ER 图](docs/database-design.md)
- 此前冻结的课程提交版本为 `v1.2.2`，包含系统源码、40 页报告和封面微调后的演示文稿。运行包提供 JAR、前端成品、Git 历史和文件校验清单。[界面实测与截图](docs/visual-release-v121.md) · [公开源码仓库](https://github.com/hjw-gzu/yiri-exhibitions-javaweb)

## 技术与数据

后端采用 Java 21、Spring Boot 3.x、Maven、MyBatis-Plus、MySQL 8、jjwt、BCrypt 和 Knife4j。Controller、Service、Mapper分层，使用Entity、DTO、VO和统一Result。前端采用Vue 3与Vue Router，保持米白纸张、灰绿与陶红的画册风格。Three.js形象、DeepSeek和高级动效属于扩展功能。

数据库18张表、2363条初始记录、56个外键、87个非主键索引。17张主要业务及审计表各不少于10条；助手请求历史表由实际使用产生，初始为空。65个REST操作包括59个核心操作和6个助手操作。正常借展有七个状态，包含损伤复核分支、逐日资源占用、布局版本检查和多表事务。

三十件馆藏作品及图片来自克利夫兰艺术博物馆CC0开放资料，[来源逐件记录](docs/real-artwork-sources.md)。六组展览、场地排期、实物交接是课程案例。图片、字体和脚本随项目本地提供，运行页面不依赖国外CDN。

## 本机访问

静雯当前电脑双击根目录 `启动一日策展.cmd`，启动成功后打开[页面](http://127.0.0.1:18096/)和[Knife4j](http://127.0.0.1:18098/doc.html)。使用期间保留启动窗口；结束时双击 `停止一日策展.cmd`。[本机启动说明](docs/local-demo-launcher.md)解释现有数据库和配置的保存位置。

演示账号：`demo_provider`、`demo_curator`、`demo_staff`、`demo_admin`，本地演示口令均为 `Cezhan2026!`。账号分别对应提供者、策展人、工作人员和管理员。

## 换电脑构建与运行

准备Java 21、MySQL 8.0.16+和Node.js。将 `database/schema.sql` 和 `database/seed.sql` 依次导入新的空库。`data.sql` 与 `seed.sql` 相同，只选一份初始化数据执行。保留 `backend/storage/demo` 中的图片。

按照[本地启动文档](docs/local-startup.md)设置 `DB_URL`、`DB_USERNAME`、`DB_PASSWORD`、`JWT_SECRET`；值由运行环境注入。数据库口令和JWT密钥不保存在仓库中。以下命令在项目根目录执行：

```powershell
$env:FILE_STORAGE_ROOT=(Resolve-Path backend/storage).Path
$env:SPRING_PROFILES_ACTIVE="dev"
java -jar backend/target/exhibition-backend-1.0.0.jar
```

保持后端运行，另开终端执行 `node scripts/preview-local.cjs`，访问 `http://127.0.0.1:5173/`。完整ZIP带有JAR和前端成品，预览脚本只使用Node.js内置模块。GitHub源码仓库需先构建：

```powershell
# 在 backend 目录
mvn -s ../scripts/maven-settings.xml package
# 在 frontend 目录
npm ci --ignore-scripts
npm run build
```

`dev`开放接口文档，`prod`默认关闭接口文档。`/api/health`检查数据库连接，正常返回200，不可用返回503。可选的 `DEEPSEEK_API_KEY` 只在后端配置；未配置时核心策展流程可正常使用，助手会显示服务状态。[助手配置说明](docs/curator-assistant.md)

## 核心流程验证记录

11 月 20 日在独立数据库复测构建、接口、完整策展流程和归还清单，另用前端样例检查缺失图片、旧交接记录等边界情况。[本次版本核验](docs/release-record-20261120.md)

| 检查 | 实际结果 |
|---|---|
| Java单元与MySQL集成 | 48 项通过，含 14 项真实数据库集成。失败、错误、跳过均为 0 |
| HTTP业务及权限 | 151项通过 |
| 并发与故障回滚 | 15项通过 |
| 空库数据一致性 | 34项通过 |
| 桌面异常闭环、手机正常闭环 | 22项、21项通过 |
| 归还跟进与交接核对 | 18 项浏览器实测通过，物主签收后超期总数从 17 降至 16。另有 22 项前端边界用例通过 |
| 历次页面动效检查 | 61项、32项分别通过 |

各组范围存在交叉，分别统计。[本次后端实测](docs/api-test/release-20261120/backend.json) · [11 月 18 日页面和材料检查](docs/api-test/release-20261118/) · [前端动效实录](docs/evidence/promenade-motion/promenade-motion.mp4)

Dockerfile、Compose、探针与持久卷配置已提供，当前电脑缺少Docker/WSL，容器实机验证尚未完成。国内公网访问需学校或其他获准的中国大陆部署资源；当前本地地址只用于本机，GitHub链接用于源码提交。[部署说明](docs/deployment.md)

个人贡献和AI辅助范围见[贡献表](docs/contribution-table.md)及[AI使用说明](docs/ai-usage-statement.md)。本人验收与代码理解记录按实际完成情况填写。
