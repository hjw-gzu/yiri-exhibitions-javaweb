# 第一周后端安全单元测试记录

执行时间：2026-11-05，北京时间。工程：`backend/`；Java 21，Maven 完整 `package` 生命周期。本记录只描述实际执行的单元与 MockMvc 校验，不等同于真实数据库、完整业务流程或生产部署验收。

最终构建时间：2026-11-05 23:39:19 +08:00。结果：**28 项通过，0 失败，0 错误，0 跳过；BUILD SUCCESS**。最后的 OpenAPI 认证声明、生产文档关闭、管理员责任守卫和附件权限边界均已纳入 JAR，源码与产物一致。

本次 `backend/target/exhibition-backend-0.1.0.jar` 的 SHA-256：`9B480D79434EE5D9DDDA6D73F6952957E1D14B728BF63B9827310F046A67E980`。该值用于识别本轮联调产物；后续正常修改和重新构建会产生新值，最终提交仍以第四周 Git tag 为准。

| 测试类 | 数量 | 实际覆盖 |
|---|---:|---|
| AuthInterceptorTest | 4 | 公开 GET/禁止匿名 POST；角色不符 403；请求完成和失败后的 ThreadLocal 清理；数据库停用校验 |
| AuthServiceTest | 4 | 固定 PROVIDER 注册且 BCrypt 存储；数据库唯一冲突 409；停用/不存在账户统一凭据错误；UTF-8 超长登录密码拒绝 |
| AuthValidationTest | 2 | 注册附带 role 返回 400；超过 72 UTF-8 字节的注册密码返回 400，均不进入 Service |
| FileServiceTest | 4 | 已授权本地图片读取；路径穿越拒绝；按当前用户传入私有文件授权条件并对不可见返回 404；可执行 MIME 拒绝 |
| JwtServiceTest | 9 | 有效 Token；过期；缺 exp；缺 iat；未来 iat；超长有效期；错误 issuer；非正整数 subject；不同签名密钥 |
| UserServiceTest | 4 | 最后管理员停用守卫；未结责任守卫；旧版本冲突；等待数据库锁后已撤销的管理员不能写入 |
| MapperSyntaxTest | 1 | 使用真实 MyBatis XML 展开四种角色的私有附件查询，通过 SQL 解析，检查条件括号与动态片段组合 |

测试源代码位于 `backend/src/test/java/cn/yiricezhan/`，原始 Maven Surefire 结果由构建生成到 `backend/target/surefire-reports/`。`target` 是可重复生成的构建目录，不作为源码提交内容。

复现：配置 Java 21 和 Maven，在 `backend/` 执行 `mvn package`。测试使用模拟 Mapper 和临时目录，不需要数据库账号或真实 JWT 密钥；测试内短期固定密钥只用于构造签名案例，不用于运行应用。项目运行时的密钥必须由环境变量注入。

这 28 项不验证数据库事务的真实锁行为；SQL 解析也不验证 MySQL 实际字段和授权结果。这两项须结合另存的数据库初始化、HTTP 与并发实测结果评估。借展审批、归还确认、异常复核等第二周写接口尚未实现，因此未伪造相关通过记录。
