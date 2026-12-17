# 一日策展

## 从首页开始策展

本分支提供分步建展、筹备进度、征集邀请函和按借展单定位布展。首页选择「我要策展」，使用策展人身份进入「我的策展室」。普通作品提供者可在参展台登记作品与实物，申请参加已开放的展览。

前端从 frontend 目录执行 npm ci 和 npm run build 后，可在项目根目录运行 node --test scripts/curation.test.mjs scripts/preview-local.test.cjs。Windows 的本机启动入口需要预先配置路径，换电脑请先按下方说明准备 MySQL 和运行环境。此分支更新程序源码，仓库中的原答辩材料保留作历史版本。

在书店、画廊和社区空间中组织一场微展览。作品提供者提交借展申请，策展人审批并安排展位，现场工作人员接收实物、布展和处理异常，物主确认签收后完成归还。

## 小一问答与看展路线 · 2026 年 12 月 17 日

在首页点「问小一」，试着问“贵阳有什么花鸟展？按作品帮我安排一条 15 分钟路线”。点作品名可以接着看图录。点「从这里分支」可以在保留原答案的同时尝试另一种路线。选择「看展夹」可调整顺序、导出路线。登录后可查询本人可见的借展进度。

- [交互方式、权限和后端实现](docs/小一Agent.md) · [问答测试集合](docs/api-test/20261217/agent.postman_collection.json)
- [后端与数据库测试](docs/api-test/20261217/java-tests.json) · [角色与单据归属核验](docs/api-test/20261217/role-checks.json) · [浏览器实测](docs/api-test/20261217/browser-checks.json)

## 2026 年 12 月 16 日版本记录

本版更新 Vue 前端和操作反馈，沿用原有 Java 接口、权限规则和数据库结构。首页展示六组馆藏主题，工作台可按借展状态筛选。三维助理小一可以从已批准作品起草介绍和展签，由策展人编辑后采用。

- [前端及业务复测记录](docs/api-test/20261216/ui.json)覆盖五种屏幕宽度、借展归还、越权查询、并发保存与开幕事务回滚。
- [接口契约](docs/api-doc/openapi-current.json) · [接口说明](docs/api-doc/api-design.md) · [测试集合与后端核验记录](docs/api-test/20261215/README.md)
- [数据库结构](database/schema.sql) · [示例数据](database/seed.sql) · [本地启动说明](docs/local-startup.md)

仓库内原有课程附件保留历史版本。新版报告、答辩文稿、配音视频与可直接运行的构建成品随课程压缩包交付。GitHub 源码需先执行下文的构建步骤。

## 技术与数据

后端采用 Java 21、Spring Boot 3.x、Maven、MyBatis-Plus、MySQL 8、jjwt、BCrypt 和 Knife4j。Controller、Service、Mapper分层，使用Entity、DTO、VO和统一Result。前端使用 Vue 3、Vue Router 和 Vite，在雾蓝和米白底上使用黑色轮廓，主操作以奶油黄突出显示。页面支持键盘操作和减少动态效果设置。Three.js形象、DeepSeek和高级动效属于扩展功能。

数据库18张表、2363条初始记录、56个外键、87个非主键索引。17张主要业务及审计表各不少于10条；助手请求历史表由实际使用产生，初始为空。68 个 REST 操作包括 60 个核心操作、6 个策展草稿操作和 2 个对话操作。正常借展有七个状态，包含损伤复核分支、逐日资源占用、布局版本检查和多表事务。

三十件馆藏作品及图片来自克利夫兰艺术博物馆CC0开放资料，[来源逐件记录](docs/real-artwork-sources.md)。六组展览、场地排期、实物交接是课程案例。图片、字体和脚本随项目本地提供，运行页面不依赖国外CDN。

## 本机访问

已具备演示配置的电脑可双击根目录 `启动一日策展.cmd`，启动成功后打开[页面](http://127.0.0.1:18096/)和[Knife4j](http://127.0.0.1:18098/doc.html)。使用期间保留启动窗口；结束时双击 `停止一日策展.cmd`。[本机启动说明](docs/local-demo-launcher.md)解释现有数据库和配置的保存位置。

演示账号：`demo_provider`、`demo_curator`、`demo_staff`、`demo_admin`，本地演示口令均为 `Cezhan2026!`。账号分别对应提供者、策展人、工作人员和管理员。

## 换电脑构建与运行

准备Java 21、MySQL 8.0.16+和Node.js。将 `database/schema.sql` 和 `database/seed.sql` 依次导入新的空库。`data.sql` 与 `seed.sql` 相同，只选一份初始化数据执行。保留 `backend/storage/demo` 中的图片。

按照[本地启动文档](docs/local-startup.md)设置 `DB_URL`、`DB_USERNAME`、`DB_PASSWORD`、`JWT_SECRET`；值由运行环境注入。数据库口令和JWT密钥不保存在仓库中。以下命令在项目根目录执行：

```powershell
$env:FILE_STORAGE_ROOT=(Resolve-Path backend/storage).Path
$env:SPRING_PROFILES_ACTIVE="dev"
java -jar backend/target/exhibition-backend-1.0.0.jar
```

保持后端运行，另开终端执行 `node scripts/preview-local.cjs`，访问 `http://127.0.0.1:5173/`。课程压缩包带有 JAR 和前端成品。使用 GitHub 源码时应先完成下方构建步骤，再运行上述启动命令。

```powershell
# 在 backend 目录
mvn -s ../scripts/maven-settings.xml package
# 在 frontend 目录
npm ci --ignore-scripts
npm run build
```

`dev`开放接口文档，`prod`默认关闭接口文档。`/api/health`检查数据库连接，正常返回200，不可用返回503。可选的 `DEEPSEEK_API_KEY` 只在后端配置；未配置时核心策展流程可正常使用，助手会显示服务状态。[助手配置说明](docs/curator-assistant.md)

## 12 月 15 日核心流程验证记录

12 月 15 日从独立空库构建并运行当日版本，核对包内 JAR、运行版 OpenAPI 及前端成品。结果可在[测试目录](docs/api-test/20261215/README.md)逐项查阅。

| 检查 | 实测结果 |
|---|---|
| Java 与数据库集成 | 54 项通过，含 20 项 MySQL 集成。无失败、错误或跳过 |
| HTTP、事务、空库检查 | 151 项 HTTP、15 项事务与并发、34 项初始数据约束通过 |
| 作品维护和权限 | 16 个 Postman 请求、36 条 Newman 断言均通过 |
| 真实浏览器 | 已验证四角色、作品维护、关联保护、布展冲突、借展与损伤归还、访问控制及筛选分页 |
| 打包与环境 | 交付 JAR 启动成功。开发环境文档 200，生产环境文档 404，数据库不可用时健康探针 503 |

不同测试组的覆盖范围有交叉。Dockerfile、Compose、持久卷与健康探针配置随附，Docker 运行及公网部署未在本轮验证。[部署说明](docs/deployment.md)

