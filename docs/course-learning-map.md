# 课程资料到项目实现的对应表

2026 年 12 月 15 日已增加作品删除和关联保护。当前 53 个路径对应 66 个操作，54 项 Java 测试全部通过，详见[本轮复测](api-test/20261215/README.md)。

**2026-11-17 阶段核对：** 已重新取得课程两组各 24 篇原文，检查当前源码、空库和运行接口。当时为 18 表、65 个操作；后端主体沿用课程技术，Three.js、DeepSeek 与高级动效是用户后续追加的扩展。完整现状和待补项见[本次后端课程核对](backend-course-audit-2026-11-17.md)。下方课程表的“待第二周”等文字是首周历史状态，不能作为当前完成情况。

> 最终版新增：第 16—17 节的方法对应四角色权限与私有照片；第 18—20 节对应逐日占用、事务、JOIN、动态分页及统计；第 21—24 节对应两套 Postman 回归、JAR 打包、报告、PPT、实录与标签。[最终验证](final-acceptance.md) · [课程方法与实现入口](week2-course-map.md)。下方第一周状态保留作阶段记录。

> 第二周事务、SQL 归属过滤、异常、文件和 Vue 操作逐项对应实际源码。[第二周课程方法与代码](week2-course-map.md) 下方章节表保留第一周验收时的状态。

更新：2026-11-06。依据：用户指定的 [JavaWeb 课程](https://my-xr.github.io/javaweb/index.html)（教学设计、教学资料各 24 节）、[CTTS 配套设计资料](https://my-xr.github.io/ctts/)及用户粘贴的课程项目要求。完整阅读记录保存在项目上级目录的《JavaWeb课程学习记录.txt》。

用户再次明确：必须使用指定资料中的技术与方法，并完全符合课程项目要求。这是后续实施的约束，不因为参考 GitHub 或制作页面而改变。

## 1. 课程章节如何落到本项目

| 课程章节 | 学习内容 | 一日策展的具体落点 | 要求编号 / 当前状态 |
|---|---|---|---|
| 01 | 前后端分离、角色与业务分析 | 公开浏览、提供者、策展人、现场人员、管理员；[Vue 请求层](../frontend/src/api.js)经 HTTP 连接后端 | R24、R28；正式前后端基础已联调，完整业务待第二周 |
| 02、04 | HTTP、JSON、REST、参数接收 | [AuthController](../backend/src/main/java/cn/yiricezhan/controller/AuthController.java)、[CatalogController](../backend/src/main/java/cn/yiricezhan/controller/CatalogController.java)区分 query/path/body/header，使用真实 HTTP 状态 | R09；58 项契约中已有 17 条实际路由，A38 为基础详情，尚未达到最终≥25条及全业务覆盖 |
| 03 | Spring Boot、Maven、配置与工程 | 正式 [pom.xml](../backend/pom.xml)、[application.yml](../backend/src/main/resources/application.yml)与 dev/prod 配置；Java 21 / Boot 3.5.16 | R01、R07、R23；正式工程已构建、`java -jar` 启动并实测，配置从环境注入 |
| 05、12 | Knife4j、OpenAPI、Apifox 与接口规范 | [OpenApiConfig](../backend/src/main/java/cn/yiricezhan/config/OpenApiConfig.java)、DTO/VO 文档及 Bearer 声明；[可导入集合](api-test/week1.postman_collection.json)与[导出 OpenAPI](api-doc/openapi-week1.json) | R09—R11；Knife4j 浏览器可访问，17 操作文档已导出；Newman 实跑通过，Apifox/Postman GUI 尚未实测 |
| 06—07 | JDBC、MyBatis/MP、Entity、Mapper、SQL 映射 | [UserEntity](../backend/src/main/java/cn/yiricezhan/entity/UserEntity.java)、[UserMapper](../backend/src/main/java/cn/yiricezhan/mapper/UserMapper.java)、[CatalogMapper.xml](../backend/src/main/resources/mapper/CatalogMapper.xml)；MP 分页及参数绑定 | R01、R06；真实 MySQL 8 已接入，用户增改和业务只读 Mapper 已运行；流程写入 Mapper 待补 |
| 08—09 | 动态条件、分页、JOIN/结果映射 | [CatalogService](../backend/src/main/java/cn/yiricezhan/service/CatalogService.java)将联查投影转为 VO；Mapper 使用动态筛选、固定排序和 JOIN | R18—R20；借展多条件分页、空页、日期/页码边界与分组统计均有真实 HTTP 结果；不逐行发起关联查询 |
| 10 | Service、业务规则、事务及回滚 | [UserService](../backend/src/main/java/cn/yiricezhan/service/UserService.java)使用事务、固定顺序行锁、未结责任守卫和版本条件更新；[AuthService](../backend/src/main/java/cn/yiricezhan/service/AuthService.java)处理注册唯一冲突 | R06、R16；账户事务已实现，数据库层回滚已有独立证据；审批同时写单据/预约/处理/状态日志等多表 Service 事务仍待第二周 |
| 11 | Entity / DTO / VO / Result、包结构 | [Requests](../backend/src/main/java/cn/yiricezhan/dto/Requests.java)、[Views](../backend/src/main/java/cn/yiricezhan/vo/Views.java)、[Result](../backend/src/main/java/cn/yiricezhan/common/Result.java)；统一返回，不直接暴露带哈希的 Entity | R06、R07；基础三层与 DTO/VO/Result 已实现；注册伪造 role/ownerId 的实际请求被拒绝 |
| 13—14 | @Valid、全局异常、日志、工程整合 | [GlobalExceptionHandler](../backend/src/main/java/cn/yiricezhan/common/GlobalExceptionHandler.java)、[UTF-8 密码校验](../backend/src/main/java/cn/yiricezhan/validation/Utf8PasswordValidator.java)和 Service 操作日志 | R21—R22；基础参数、业务/系统异常区分已实现，日志扫描无已知秘密；后续状态流转错误随业务补齐 |
| 15 | 注册登录、BCrypt | [AuthService](../backend/src/main/java/cn/yiricezhan/service/AuthService.java)固定 PROVIDER 注册、BCrypt 强度 12、泛化凭据错误；用户名数据库唯一约束 | R12；真实注册/登录通过，UTF-8 字节限制通过；同名并发注册得到 201+409 且数据库一行 |
| 16—17 | jjwt、HandlerInterceptor、角色与归属 | [JwtService](../backend/src/main/java/cn/yiricezhan/security/JwtService.java)、[AuthInterceptor](../backend/src/main/java/cn/yiricezhan/security/AuthInterceptor.java)、[CurrentUser](../backend/src/main/java/cn/yiricezhan/security/CurrentUser.java)、[FileService](../backend/src/main/java/cn/yiricezhan/service/FileService.java) | R12—R13；白名单、签名/时效、当前数据库角色、上下文清理与私有读取归属已实现并测试；业务写操作权限待第二周 |
| 18 | 需求、关系模型、ER、索引 | [数据库设计](database-design.md)、[schema.sql](../database/schema.sql)、[seed.sql](../database/seed.sql)、[verify-seed.sql](../database/verify-seed.sql) | R02—R05、R24；16 表共 1687 行、各表≥10条；空库一次初始化、32项一致性检查及午夜边界复验均通过 |
| 19—20 | 多表业务、复杂查询、事务 | Mapper 中借展 JOIN、状态 GROUP BY 和运营汇总；DDL 中保管/安装、日期占用及状态关系 | R14—R20；查询/统计和数据库约束已有实际结果；占用、状态机及保管转交写服务仍未实现，不以种子状态代替流程证据 |
| 21—22 | 核心接口、权限与异常综合实践 | [交付测试运行器](../scripts/run-api-tests.cjs)、[接口结果](api-test/week1-api-test-result.md)、[浏览器结果](api-test/week1-browser-result.md)；真实登录、查询、越权和异常输入联调 | R11—R22；第一周60次HTTP/196断言、补充13项均通过；完整征集→归还及损伤异常主流程仍待第二周 |
| 23 | Maven 打包、JAR、部署 | [backend/README](../backend/README.md)、CatalogController 健康接口、[AppConfig](../backend/src/main/java/cn/yiricezhan/config/AppConfig.java)的 CORS 与生产文档限制 | R08、R23、R28、R31；正式 package/JAR、dev/prod、本地健康200与数据库停机后503均已验证；Docker及国内公网部署未完成 |
| 24 | 演示、报告与提交材料 | 老师报告模板提纲、[真实截图](api-test/week1-browser-result.md)、[AI 使用记录](ai-usage-statement.md)；后续 PPT、视频及冻结 tag | R25—R30、R32；第一周真实证据已积累；最终报告正文/排版、PPT、视频、本人理解与最终tag仍待完成 |

## 2. 用户补充资料的用法

| 资料 | 本项目使用方式 | 边界 |
|---|---|---|
| [Maven Repository](https://mvnrepository.com/) | 查找依赖坐标并与官方说明核对 | 不因为版本新就直接升级；先验证组合 |
| [阿里云 Maven 镜像](https://developer.aliyun.com/mirror/maven) | 最小验证与正式 Maven 工程使用独立镜像配置及依赖缓存 | 缓存放 E 盘，不覆盖全局配置；正式构建已有通过记录 |
| [Apifox](https://apifox.com/)与[自动文档说明](https://apifox.com/apiskills/apifox-auto-generates-api-docs/) | 已从真实后端导出 OpenAPI，并提供 Postman v2.1 集合、角色变量和断言；实际自动执行使用 Newman | Markdown 设计、真实导出和实测结果分开；未在 Apifox/Postman GUI 实跑，不称其界面验收通过 |
| CTTS 设计专题 | 需求→总体/详细设计→数据库/接口→测试→部署的顺序，前后端协作方式 | CTTS 是案例和设计参考，不照搬校园任务业务，也不把其 Vue 架构入口说成完整系统的 Vue 教程 |
| [ProcessOn 用例图说明](https://www.processon.com/knowledge/umlyonglitu)与[架构图文章](https://www.cnblogs.com/hanease/p/16931374.html) | 角色、系统边界和架构图的表达方法 | 图中只画实际存在或明确计划的组件 |
| 用户指定 Apifox 分享页、CSDN 文章 | 已在学习记录标出未取得完整正文的部分；可获得后继续补学 | 不冒称读过不可访问正文，也不据此推断接口内容 |
| GitHub 与参考 PDF | 参考流程、资产追踪、信息组织等设计思路 | 不复制成品、不替换指定技术，不把他人成果写成自己的 |

## 3. 技术范围固定

正式后端保持 **Java 21 + Spring Boot 3.x + Maven + MyBatis-Plus + MySQL 8 + jjwt + BCrypt + Knife4j**。Java 21 以用户课程项目要求为准，不沿用部分示例的 Java 17；认证继续使用课程中的 HandlerInterceptor。前端采用已列入计划的 Vue 3 与 HTML/CSS/JavaScript；CTTS 有 Vue 3 架构入口，但不能据此声称课程已讲授所有前端细节。

早期 HTML 草图仍仅用于评审。现在已有独立 [Vue 工程](../frontend/package.json)，[Home](../frontend/src/views/Home.vue)、[Exhibition](../frontend/src/views/Exhibition.vue)、[Auth](../frontend/src/views/Auth.vue)、[Workspace](../frontend/src/views/Workspace.vue)与[Loan](../frontend/src/views/Loan.vue)连接真实后端，完成公开浏览、注册登录和按角色读取工作台；桌面/手机布局、错误/空态与服务恢复已有浏览器记录。尚未实现的审批、交接、布展保存等没有用假按钮冒充真实业务。

首周基础工程未增加微服务、Redis、消息队列。后续根据用户明确要求增加 DeepSeek 助理与 Three.js 三维人物，它们属于扩展，不能表述成 24 节课原有的必修内容。依赖小版本按 Java 21 / Boot 3.x 兼容组合统一，并在 [技术栈验证](environment-verification.md) 中记录验证。Vue 3 与 HTML/CSS/JavaScript 按前端计划实现；不能由 CTTS 的框架入口推断指定课程系统讲授了全部 Vue 细节。

教材属于分步示例：字段命名、响应形式与依赖版本存在章节差异。实施时统一为本项目契约，保留所学方法，并修正已确认的示例问题；不能为逐字照搬而违反课程最终要求。

## 4. 首周历史验收记录

完整验收以 [R01—R32 核对表](course-requirements-checklist.md) 及本次核对为准。首周当时已有真实工程、种子数据、17 条基础路由、28 项单元测试、60 次 HTTP 请求/196 条断言、13 项补充验收和正式页面浏览器记录；这些证据只支持当时各自执行的范围。健康降级另有 [数据库停机后503结果](api-test/week1-health-failure-result.json)。

首周的 58 项接口设计当时不等于全部实现，≥25 条接口、完整主流程、异常处理与多表事务/资源并发列为第二周任务，后续实施记录见本文顶部链接。该阶段结束后关闭了当时的预览与测试服务；这里的旧地址是历史复现入口。当前运行状态、Docker 验收、材料冻结，以及用户追加的大陆公网目标均按 2026-11-17 核对表分别记录。
