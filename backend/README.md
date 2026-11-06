# 一日策展后端

> 最终交付请先阅读 [项目入口](../README.md) 和 [验收记录](../docs/final-acceptance.md)。下方保留工程技术说明及阶段实现记录。

正式工程实现 58 项 REST 操作，字段以 [实际 OpenAPI](../docs/api-doc/openapi-week2.json) 为准。业务写入规则与回滚验证见 [第二周验收](../docs/week2-completion-record.md)。以下保留第一周基础接口索引供回归阅读。

## 环境与构建

使用 Java 21、Spring Boot 3.5.16、Maven、MyBatis-Plus 3.5.18、MySQL 8、jjwt 0.13.0、BCrypt 和 Knife4j UI 4.5.0。Knife4j 使用纯 UI 配合 springdoc 2.10.0，不启用不兼容的增强接口。没有引入 Spring Security 登录过滤链，认证入口是课程要求的 `HandlerInterceptor`。

先在 MySQL 8 的空数据库依次执行 `../database/schema.sql` 和 `../database/seed.sql`，然后在本目录执行：

```powershell
mvn package
```

产物是 `target/exhibition-backend-1.0.0.jar`。构建自动执行 JUnit 测试，测试使用模拟 Mapper，不连接或改写真实数据库；真实数据库与 HTTP 测试结果另外保存在项目 `docs/api-test`。

`.env.example` 仅用于列明变量，Spring Boot 不会自动读取 `.env`。请通过运行配置、当前终端环境变量或部署平台注入以下配置。不要把真实密码或 JWT 密钥提交进仓库。

| 变量 | 用途 / 默认值 |
|---|---|
| `DB_URL` | 必填，MySQL JDBC 地址，例如 `jdbc:mysql://127.0.0.1:3306/exhibition?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai` |
| `DB_USERNAME` / `DB_PASSWORD` | 必填，数据库账户与密码 |
| `JWT_SECRET` | 必填，随机原始字符串，UTF-8 至少 32 字节；不进行 Base64 解码 |
| `JWT_TTL_SECONDS` | 默认 3600，允许 60～86400 秒 |
| `FILE_STORAGE_ROOT` | 默认 `./storage`，生产使用固定绝对路径；附件 storage_key 相对该目录 |
| `SERVER_PORT` | 默认 8080 |
| `SPRING_PROFILES_ACTIVE` | 默认开发模式 `dev`；公开部署必须设为 `prod` |
| `CORS_ALLOWED_ORIGINS` | 逗号分隔的完整来源；开发默认 localhost/127.0.0.1:5173；生产默认无跨域许可，禁止通配符 |
| `API_DOCS_ENABLED` | 生产默认 false，临时受控演示文档时可设 true；开发模式开启 |

在数据库变量已经设置的当前 PowerShell 终端，可生成仅用于本次运行的随机 JWT 密钥并启动：

```powershell
$env:JWT_SECRET = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(48))
$env:FILE_STORAGE_ROOT = Join-Path (Get-Location) 'storage'
$env:SPRING_PROFILES_ACTIVE = 'dev'
java -jar target/exhibition-backend-1.0.0.jar
```

重启时应保留部署密钥，重新生成密钥会使旧 Token 失效。上面随机生成只是本地操作示例。应用无需代理或国外 CDN，图片由本地受控接口返回；最终国内公开部署由第四周计划完成。

## 第一周基础接口索引

除图片文件流外，响应均为 `{code,message,data}`。成功 `code=OK`；创建注册返回 HTTP 201，其余成功 200。失败使用真实 HTTP 400/401/403/404/409/500/503，不能只看响应 JSON 的 code。

JWT 通过 `Authorization: Bearer <accessToken>` 发送。所有 ID 序列化为字符串，避免前端大整数精度损失。分页返回 `{records,total,page,pageSize}`，page 从 1 开始，pageSize 最大 100。

| 设计编号 | 方法与路径 | 本周真实能力 |
|---|---|---|
| A01 | `GET /api/health` | 查询数据库，正常 200/UP；不可用 503/DOWN |
| A02 | `POST /api/auth/register` | `{username,displayName,password}`；只注册 PROVIDER；传入 role 等未知字段返回 400 |
| A03 | `POST /api/auth/login` | `{username,password}` → `{accessToken,tokenType,expiresAt,user}` |
| A04 | `GET /api/auth/me` | 当前数据库中的用户、启用状态和角色 |
| A05 | `GET /api/public/exhibitions` | 公开展览分页，keyword、openingFrom/openingTo 筛选 |
| A06 | `GET /api/public/exhibitions/{id}` | 可公开展览详情与已授权的作品宣传内容 |
| A07 | `GET /api/public/media/{id}` | 重新核对公开关系后返回 JPEG/PNG/WebP 图片 |
| A08 | `GET /api/users` | ADMIN 分页查询；keyword、role、enabled 筛选 |
| A09 | `PATCH /api/users/{id}` | ADMIN；`{expectedVersion,role?,enabled?,reason}`，版本、未结责任与最后管理员守卫 |
| A10 | `GET /api/staff-candidates` | CURATOR/ADMIN 查询启用的 STAFF 候选，分页与 keyword |
| A27 | `GET /api/exhibitions` | 当前角色可见的展览，多条件分页 |
| A36 | `GET /api/loans` | JOIN 借展、展览、作品、实物和用户；按当前角色过滤，支持 exhibitionId/status/keyword/entryFrom/entryTo/overdue |
| A38 | `GET /api/loans/{id}` | 当前可见单据基本详情、物况、保管人与安装位置；完整交接/异常时间线留待第二周 |
| A55 | `GET /api/files/{id}` | 当前可见附件元数据，绝不暴露磁盘路径 |
| A56 | `GET /api/files/{id}/content` | 有归属权限的图片文件流，不设公开磁盘静态映射 |
| A57 | `GET /api/statistics/loan-states` | 同一可见借展集合按状态分组，缺少状态补零 |
| A58 | `GET /api/statistics/operations` | total/received/returned/overdue/openIncidents，支持 exhibitionId、entryFrom、entryTo |

第一周基线包含上述 17 项。第二周已补齐 A01—A58；A38 返回基本字段、交接、异常及附件，A48 返回分页时间线。

开发模式访问 `http://localhost:8080/doc.html` 查看 Knife4j，OpenAPI JSON 为 `/v3/api-docs`。生产默认对文档 JSON、Knife4j 静态 UI、Swagger UI 和相关 webjars 路由返回不可访问；临时启用文档必须另外限制其外部访问范围。

## 分层、权限与并发说明

`controller` 处理请求和校验；`service` 处理业务、授权归属与事务；`mapper` 负责 SQL。`entity` 对应用户表，`dto` 定义写入请求，`vo` 明确返回字段，避免 Entity 中的密码散列进入响应。只读聚合使用参数化 SQL 返回投影，再由 Service 转为 VO。筛选值使用 `#{}` 绑定，没有拼接客户端 SQL。

拦截器有明确的公开方法和路径白名单。JWT 必须签名有效，带本应用 issuer、正整数 sub、iat、exp，不能未来签发或超过配置有效时长。每次受保护请求重新查询账号 enabled/role，禁用或调整角色不必等待 Token 自然过期。ThreadLocal 在请求入口、异常出口和 afterCompletion 都清理。

提供者只看到自己的借展，策展人只看到自己负责的展览，工作人员只看到分配的展览，管理员可查看全局。借展详情与私有附件不可见统一返回 404，列表与统计使用同一归属条件。公开资源只返回可公开展览与已获公开授权的宣传图片，交接和异常证据保持私有。

注册使用数据库唯一用户名约束兜住并发；重复用户名返回 409。密码保存 BCrypt（生产工程强度 12），注册长度为 8～64 个 Java 字符且 UTF-8 不超过 72 字节；登录超出 72 字节也不会进入 BCrypt 截断比较。不存在、停用和错误密码统一返回凭据错误。

账户调整在事务中按固定顺序锁住启用管理员，等待锁后重新核验操作者权限，保留至少一个可用管理员，再校验目标版本和未结责任。展览结束但存在未归还借展或未关闭异常时，策展人与工作人员仍不能被停用/改角色。成功使用条件更新增加 version。任何守卫或写入异常使事务回滚。当前用户调整写应用操作日志；用户不是 schema 中 state_change_log 支持的业务对象，不伪造状态日志。多表事务和回滚证据见第二周记录。

附件先核对数据库父对象归属，再检查规范化路径及真实路径均在 FILE_STORAGE_ROOT 内，防止 `..` 和链接跳出目录。只允许图片 MIME，响应包含 `nosniff`，私有内容不进入公共缓存。

日志只记录操作人员/目标 ID、角色和错误类型，不打印请求体、密码、密码散列、JWT 或 Authorization。状态日志与业务同事务保存，提交后记录应用级状态变化。

## 已有自动化测试

JUnit 覆盖 JWT 缺少到期/签发字段、过期、未来签发、错误签名和 issuer；未知 role 注册字段、UTF-8 超长密码、注册唯一约束冲突、泛化登录失败；角色拦截与 ThreadLocal 清理；最后管理员、责任和版本守卫；私有文件归属与路径穿越。单元测试不替代真实 MySQL 并发/HTTP 验证，具体通过数量以本次构建报告和 docs/api-test 的实测记录为准。
