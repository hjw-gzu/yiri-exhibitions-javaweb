# 一日策展

[终版标签 v1.3.0-final-20261217](https://github.com/hjw-gzu/yiri-exhibitions-javaweb/tree/v1.3.0-final-20261217) · [后端技术核对](docs/终版技术核对.md) · [课堂演示与时间点](docs/版本与视频.md) · [课程报告](课程设计报告.pdf) · [答辩 PPT](项目演示.pptx)

软工2401班 · 黄静雯 · Java Web 后端开发技术个人课程设计。

面向书店、画廊和社区文化空间的微展览协作平台。作品资料与实体展品分别建模，通过四个角色完成征集、审批、二维布展、入场接收、安装、开幕、异常复核和物主签收。小一策展助手支持根据已批准作品生成介绍和展签，经人工编辑确认后保存。

## 先从「我要策展」开始

使用策展人账号登录，进入「我的策展室」选择「新建展览」。依次定主题、排展期、看预览。保存后分派现场成员并开放征集。展览目录按名称、地点和阶段筛选，选中展览后可按提示继续审批、定位展位或处理异常。

[现场验收指南](最终验收指南.md) · [提交前自查](docs/提交前自查.md) · [实测证据](docs/evidence/curation/README.md) · [应用源码基线](https://github.com/hjw-gzu/yiri-exhibitions-javaweb/tree/curation-studio-20261217)

## 小一问答与看展路线 · 2026 年 12 月 17 日

在首页点「问小一」，试着问“贵阳有什么花鸟展？按作品帮我安排一条 15 分钟路线”。点作品名可以接着看图录。点「从这里分支」可以在保留原答案的同时尝试另一种路线。选择「看展夹」可调整顺序、导出路线。登录后可查询本人可见的借展进度。

- [交互方式、权限和后端实现](docs/小一Agent.md) · [问答测试集合](docs/api-test/20261217/agent.postman_collection.json)
- [后端与数据库测试](docs/api-test/20261217/java-tests.json) · [角色与单据归属核验](docs/api-test/20261217/role-checks.json) · [浏览器实测](docs/api-test/20261217/browser-checks.json)

本包包含可运行的前后端、源代码、数据库脚本和技术资料。沿用 12 月 16 日课程版的数据库结构，已有数据库无需重新导入。本包同时提供 149 页报告、28 页演示文稿、4 分 30 秒运行演示、2 分钟课堂演示和后端讲解。三段视频的章节与实测请求见[观看顺序](docs/版本与视频.md)。

## 核验入口

- [12 月 15 日构建、接口和操作记录](docs/api-test/20261215/README.md) · [版本核对](docs/提交前自查.md)
- [课程要求与源码](docs/逐条验收.md) · [从零完成一次策展](docs/从零完成一次策展.md)
- [OpenAPI](docs/api-doc/openapi-current.json) · [接口参数与错误码](docs/api-doc/api-design.md) · [数据库设计与 ER 图](docs/database-design.md)

## 技术与数据

后端采用 Java 21、Spring Boot 3.x、Maven、MyBatis-Plus、MySQL 8、jjwt、BCrypt 和 Knife4j。Controller、Service、Mapper分层，使用Entity、DTO、VO和统一Result。前端采用Vue 3与Vue Router，以雾蓝和米白为底，用黑色轮廓区分操作区域，奶油黄标记主要操作。Three.js形象、DeepSeek和高级动效属于扩展功能。

数据库18张表、2363条初始记录、56个外键、87个非主键索引。17张主要业务及审计表各不少于10条；助手请求历史表由实际使用产生，初始为空。68 个 REST 操作包括 60 个核心操作、6 个策展草稿操作和 2 个对话操作。正常借展有七个状态，包含损伤复核分支、逐日资源占用、布局版本检查和多表事务。

三十件馆藏作品及图片来自克利夫兰艺术博物馆CC0开放资料，[来源逐件记录](docs/real-artwork-sources.md)。六组展览、场地排期、实物交接是课程案例。图片、字体和脚本随项目本地提供，运行页面不依赖国外CDN。

## 本机访问

使用已配好数据库的本机启动脚本，访问 [一日策展](http://127.0.0.1:18096/?v=curation-1217) 或 [Knife4j](http://127.0.0.1:18098/doc.html)。显示“已就绪”后可关闭启动窗口。重启电脑后需再次双击启动脚本。启动配置与服务密钥仅保存在本机。首次换电脑运行请按下一节配置。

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

[个人贡献](docs/contribution-table.md) · [AI 使用说明](docs/ai-usage-statement.md)
