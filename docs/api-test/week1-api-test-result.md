# 第一周接口测试结果与复现说明

执行日期：2026-11-05；文档更新：2026-11-06。测试对象为本地正式后端 JAR、MySQL 8 专用测试库及真实演示附件；没有使用接口模拟服务代替后端。

**最终结果：Newman 执行 60 次 HTTP 请求、196 条断言，全部通过，0 失败；补充验收 13/13 项通过。** 这些是第一周基础能力的结果，不代表第二周借展流转等尚未实现的业务通过验收。

## 1. 实际执行与证据

| 材料 | 执行时间（北京时间） | 实际结果 / 用途 |
|---|---|---|
| `week1-newman-result.json` | 2026-11-05 23:47:13 | 正式实例的 60 次请求、196 条断言，0 失败；保留的初始完整通过记录 |
| `week1-newman-latest.json` | 2026-11-05 23:52:38 | 使用交付的 `scripts/run-api-tests.cjs` 再次执行，60 次请求、196 条断言，0 失败 |
| `week1-extra-api-result.md/json` | 见其中执行及单项复验时间 | 并发注册、CORS、生产配置文档关闭、OpenAPI 和日志等 13 项全部通过 |
| `backend-unit-test-result.md` | 2026-11-05 23:39:19 | 28 项 JUnit 测试通过及正式 JAR 哈希；独立于上述 196 条 HTTP 断言 |
| `../api-doc/openapi-week1.json` | 本轮从运行实例导出 | 17 条实际操作，6 条公开、11 条带 Bearer 安全声明 |
| `week1-health-failure-result.json` | 2026-11-05 23:58:37 | 专用 MySQL 停止前健康200/UP，停止后503/DOWN、SERVICE_UNAVAILABLE；独立于先前13项补充验收 |

JSON 结果只保留请求名称、方法、路径、状态、断言与汇总，不导出 Authorization、环境变量、响应中的 Token、密码或签名密钥。`week1-newman-latest.json` 会被下次运行更新；保留记录 `week1-newman-result.json` 不会被默认运行器覆盖。

## 2. 本轮验证了什么

| 范围 | 实际检查 |
|---|---|
| 公开访问 | 数据库健康、展览列表和详情、授权宣传图；草稿展览及私有交接图不能公开读取 |
| 注册和登录 | 正常注册/登录；注册只能创建提供者；未知 role/ownerId、空白昵称、非法 JSON、超过 BCrypt 72 UTF-8 字节的密码被拒绝；重复及大小写等价用户名冲突 |
| 身份与角色 | 无 Token、错误密码、畸形/篡改/过期/缺 exp/错误 issuer 的 JWT 被拒绝；Token 内伪造 ADMIN 声明不能覆盖数据库中的当前角色 |
| 账号调整 | 最后管理员和未结借展责任守卫；正常调整新建测试账号角色、停用、重新启用、恢复原角色；旧 Token 按数据库当前角色授权，停用后失效；旧版本更新被拒绝 |
| 归属控制 | 新账号不能看到他人借展；提供者可以读自己的单据，修改 ID 访问他人单据返回 404；工作人员不能读未分配展览的借展 |
| 查询与统计 | 分页上限/负数页码/倒置日期拒绝；最后一页之后返回空列表；当前用户统计与可见借展集合一致 |
| 私有附件 | 有权限的用户读取 metadata/content，无关用户不能下载；交接图片不能通过公共媒体入口取得 |
| 文档与方法 | 开发 Knife4j 页面和 OpenAPI 可访问；仅实现 GET 的公开列表不接受 POST，返回 405 |

补充验收另行确认：同一用户名两次同时注册返回一条 201、一条 409，数据库只有一行；18087 前端来源允许，非白名单来源预检及实际请求被拒绝；临时生产实例健康正常而文档 JSON、文档 UI 和开发环境真实存在的 Knife4j 脚本均返回 404；当前后端日志未发现已知运行密码、JWT 密钥、实际 Token 或 BCrypt 散列。该补充验收结束时只关闭临时18089实例，保留18088供主任务继续检查。

随后另行停止本轮专用 MySQL，真实验证健康接口从200/UP变为503/DOWN，结果见 `week1-health-failure-result.json`。整个第一周验收最终结束后，18087前端、18088开发后端、18089临时生产后端和33307专用MySQL均已关闭；上述测试地址不是当前持续在线服务。复现时需按说明重新启动本地环境。

当前有 17 条基础路由。A38 只完成单据基本详情、物况、保管和安装信息，完整交接/异常时间线仍待实现。审批、资源预占、接收、布撤展、归还确认、异常复核等写流程尚未实施，因此本记录不宣称这些流程、其多表回滚或资源预约并发已经通过。

## 3. 推荐复现方式：交付脚本 + Newman

### 3.1 准备本地测试库和后端

1. 使用 Java 21、MySQL 8 和 Node.js 24。在专用本地空库按顺序执行 `database/schema.sql`、`database/seed.sql`，不要对既有业务库执行初始化脚本。
2. 按 `backend/README.md` 设置数据库配置、随机 JWT 密钥及 `FILE_STORAGE_ROOT`，运行后端。附件目录使用交付的 `backend/storage`，使真实图片测试可以复现。
3. 保留与种子数据匹配的 `docs/api-test/week1-fixture-ids.json`。其中有已知本人/他人单据、未分配展览单据和私有图片 ID；不能用随意不存在的 ID 代替，避免把普通 404 错当越权控制证据。
4. 测试会创建新的专用账号，并调整、停用和恢复这个测试账号。运行器自动生成新用户名，每次运行不会重复使用上次注册名。测试中的种子账号仅用于专用演示库。

### 3.2 在 E 盘安装固定版本工具

下面命令在 PowerShell 中执行。工具和 npm 缓存均保存在 E 盘；不会给正式后端增加运行依赖，也不需要代理。

```powershell
$env:TEMP = 'E:/CodexData/temp'
$env:TMP = 'E:/CodexData/temp'
$env:npm_config_cache = 'E:/CodexData/cache/npm'
$testTools = 'E:/CodexData/work/javaweb-test-tools'
npm install --prefix $testTools --registry=https://registry.npmmirror.com newman@6.2.3 --no-audit --no-fund
```

本轮实际采用 Newman 6.2.3。以后更换 Node/Newman 版本时，应重新运行并保存结果，不沿用本次通过结论。

### 3.3 设置运行环境并执行

在项目根目录 `G01-project` 执行以下命令。变量名是 **`DEMO_PASSWORD`**，带下划线。`JWT_SECRET` 必须与当前本地后端完全相同，不能为测试另生成不同密钥；已有同名正确环境变量时无需再次输入。

```powershell
$env:NEWMAN_MODULE_DIR = 'E:/CodexData/work/javaweb-test-tools'
$env:API_BASE_URL = 'http://127.0.0.1:8080'
$env:DEMO_PASSWORD = Read-Host '输入专用种子账号密码' -MaskInput
$env:JWT_SECRET = Read-Host '输入当前本地后端使用的 JWT 密钥' -MaskInput
node ./scripts/run-api-tests.cjs
```

`Read-Host -MaskInput` 需 PowerShell 7；也可通过本机 IDE/终端运行配置注入变量，不要将真实值写进脚本或提交文件。本次实测端口为 18088；复现时将 `API_BASE_URL` 换成自己已经启动的本地端口。

运行器严格限制主机为 `127.0.0.1`、`localhost` 或本地 IPv6 回环地址，拒绝公网地址。它在内存中生成过期、缺 exp、错误 issuer、篡改签名及伪造历史角色等 JWT 测试输入，传入相同后端密钥才能准确验证签名通过后的业务约束。运行时不输出密钥或 Token。

默认输出 `docs/api-test/week1-newman-latest.json`。如需保留多次结果，可在运行前设置 `API_TEST_RESULT` 为 E 盘其他结果路径。脚本退出码 0 且报告 requests=60、assertions=196、failures=[]，才可认定这套集合本次完整通过；网络失败、断言失败或变量缺失不能算通过。

## 4. Postman / Apifox 导入说明

可导入 Postman Collection v2.1 格式的 `week1.postman_collection.json`，并导入或参照 `week1.postman_environment.example.json` 配置环境。**本轮实际执行工具是 Newman，未实测 Postman 或 Apifox GUI，不把“可导入格式”表述为 GUI 验收通过。**

手动运行时需注意：

- 示例环境的密码和异常 Token 字段故意留空，不能直接把空值当成有效测试输入；将密码只保存在本机环境。
- 每轮更换 `new_username`，并将 `upper_username` 设为同一用户名的大写形式，否则注册会受上轮数据干扰，大小写唯一性也失去测试意义。
- 需要顺序运行完整集合，登录与注册步骤会为后续步骤设置账号 ID、版本和 Token，不能跳过前置步骤。
- 过期、缺 exp、错误 issuer 和伪造历史角色的 Token 需要用当前本地后端密钥正确签名。交付运行器自动完成这一步；手动 GUI 运行需另行在本机生成对应输入，示例环境不会包含真实 Token。
- 例如 `no_exp_token` 为空而得到 401，只证明未携带凭证被拒绝，**不能证明合法签名但缺少 exp 的 Token 被拒绝**。同样不能把错误签名导致的 401 当作过期或 issuer 校验的通过证据。

## 5. 测试过程中修正的预期

首次集合把 `POST /api/public/exhibitions` 写成预期 401，实际框架先判断该路径未实现 POST，返回 405 `METHOD_NOT_ALLOWED`。这是合理的方法拒绝，已修正集合预期后重新执行，最终 196 条断言全通过；没有为满足错误预期修改应用。

补充验收首次用“带引号的 HTML 属性”提取 Knife4j 脚本，而压缩页面使用无引号属性，导致提取失败。改用标准 HTMLParser 后，仅重验该项：同一真实脚本开发返回 200、生产返回 404；应用代码未修改。完整初次原因与复验结果保留在补充报告中。

这些结果用于第一周基础版本验收。第四周冻结提交前，仍须针对届时完整业务、最终数据库脚本、部署环境和 Git tag 重新执行对应回归测试，并保存实际结果。
