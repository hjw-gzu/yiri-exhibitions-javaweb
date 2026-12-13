# 第一日技术栈验证记录

日期：2026-11-05。对象是独立的最小验证程序，不是正式业务后端；属本机辅助调试与前置验证记录。实际证据保存在 [evidence/day1-stack](evidence/day1-stack/)，原始构建和运行记录保留在 E 盘临时工作区。

## 1. 为什么现在验证

在进入业务编码前检查 Java 21、Spring Boot 3.x、Maven、MyBatis-Plus、MySQL 8、jjwt、BCrypt 和 Knife4j 能否组合使用。技术种类遵循用户要求；小版本以兼容性实测为依据，不能把课件不同章节的版本直接拼接。

## 2. 已验证组合

| 部分 | 实际版本与配置 | 结论边界 |
|---|---|---|
| Java | JetBrains Runtime 21.0.5，编译目标 21 | 使用电脑现有 Java 21，未替换全局 Java |
| Maven | 3.9.9，阿里云 public 镜像，E 盘本地仓库 | 实际依赖解析和 package 成功 |
| Spring Boot | 3.5.16 | 保持课程要求的 3.x，验证 JAR 启动 |
| MyBatis-Plus | boot3-starter 3.5.18；分页配套 jsqlparser 3.5.18 | 依赖加载成功；Mapper/JOIN/分页业务仍待实现与测试 |
| MySQL | 8.0.45，独立临时实例，127.0.0.1:33307 | 真实连接与 SELECT 1 成功；没有修改原有实例 |
| jjwt | api/impl/jackson 0.13.0 | 签名、验签以及错误密钥拒绝测试通过 |
| BCrypt | spring-security-crypto，版本由 Boot 管理 | 正确密码匹配、错误密码拒绝测试通过；没有替代课程拦截器方案 |
| Knife4j | knife4j-openapi3-ui 4.5.0 | /doc.html HTTP 200 |
| OpenAPI 生成 | springdoc-openapi-starter-webmvc-ui 2.10.0 | /v3/api-docs 返回 OpenAPI 3.1.0，包含健康接口 |

具体依赖见 [验证程序 POM](evidence/day1-stack/compatibility-pom.xml)。springdoc 是 Knife4j 展示接口说明所需的生成组件，属于课程资料中已有的文档链路，不是更换文档体系。正式工程建立时沿用并锁定这组候选版本，再执行项目级复验。

## 3. 实际运行结果

| 检查 | 实际结果 | 证据 |
|---|---|---|
| Maven package | BUILD SUCCESS | [构建末尾记录](evidence/day1-stack/build-result.txt) |
| 两项加密组件测试 | 2 tests，0 failures，0 errors，0 skipped | [测试结果](evidence/day1-stack/crypto-test-result.txt)、[测试源码](evidence/day1-stack/CryptoCompatibilityTest.java) |
| 独立 JAR 启动 | 127.0.0.1:18085 上实际响应 | [HTTP 结果](evidence/day1-stack/http-result.json) |
| 数据库健康检查 | status=UP，SELECT 1 结果为 1 | 同上；验证接口的简单响应不是正式 Result 契约 |
| OpenAPI JSON | 解析成功，paths 包含 /api/health | 同上 |
| Knife4j 页面 | HTTP 200，文档配置指向 /v3/api-docs | 同上；这是 HTTP/配置验证，尚非正式业务文档 UI 验收 |
| 原型 HTTP 服务 | HTTP 200，浏览器交互另行检查 | [原型验证记录](api-test/prototype-check-result.md) |

构建时仅对子进程清除代理环境变量，并关闭 Java 系统代理继承；没有更改用户代理或系统设置。阿里云依赖获取成功不等于最终公网应用已通过国内网络验收。

## 4. 发现并修正的兼容问题

第一种组合使用 Knife4j Jakarta starter 4.5.0、springdoc 2.10.0 和增强配置。虽然 package 成功，实际请求 /v3/api-docs 却返回 500；运行记录显示 Knife4jOpenApiCustomizer 调用 SpringDocConfigProperties.getGroupConfigs 时出现 NoSuchMethodError。

修正方式：保留 Knife4j 官方 UI 4.5.0，使用 springdoc 2.10.0 生成接口描述，去除该 starter 的增强自动配置。本次不需要增强功能。重新构建后，健康接口、OpenAPI JSON、Knife4j 静态页面与配置检查全部正常。

这次检查说明“能编译”还不足以证明文档可用。后续正式后端仍要检查真实 DTO/VO、Bearer 调试、分组、错误响应和生产文档授权。

## 5. 隔离方式与尚未通过项

- 临时数据库、构建输出和缓存都在 E 盘；只启用本机回环地址。没有读取用户已有数据库口令，没有重置已有账号，没有对原有数据库执行脚本。
- 临时实例使用本次生成的专用口令，未写入项目交付文件；连接凭据通过配置或环境注入。JAR 验证结束后已停止该验证进程。
- 这两项 JUnit 测试不证明注册、登录、拦截器、Token 过期、角色或水平越权已通过。
- MyBatis-Plus 的存在不证明实体映射、Mapper、分页、JOIN、聚合或 Service 事务已通过。
- `seed.sql`、正式 backend/frontend、Apifox 可执行集合、前后端联调、Docker 与公网验收尚未完成。课程 R01/R08/R10/R12/R23 等最终状态仍需正式项目证据。

## 6. 官方兼容依据

- [Spring Boot 3.5 系统要求](https://docs.spring.io/spring-boot/3.5/system-requirements.html)：Java/Maven 版本范围。
- [MyBatis-Plus 安装](https://baomidou.com/getting-started/install/)：Boot 3 starter 与分页相关依赖。
- [jjwt 安装说明](https://github.com/jwtk/jjwt#installation)：api/impl/jackson 组合。
- [springdoc v2 官方说明](https://springdoc.org/v2/)：Boot 3 版本兼容关系。
- [Knife4j 版本与使用说明](https://doc.xiaominfo.com/docs/quick-start/start-knife4j-version)：UI 与增强功能的区分。
- [用户指定的阿里云 Maven 镜像说明](https://developer.aliyun.com/mirror/maven)：构建镜像来源。

官方资料用于兼容核对；课程要求和用户指定技术体系仍是实现依据。

收尾：本次 JAR、临时 MySQL 33307 和原型 HTTP 服务 18086 均已停止；详见 [第一日记录](day1-completion-record.md)。
