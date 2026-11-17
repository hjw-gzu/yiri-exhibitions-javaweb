# 本地启动与跨机器复现

> 最终版提供离线前端预览和预构建 JAR。[最终启动入口](../README.md) · [Docker 与公网准备](deployment.md)。以下为跨机器开发环境设置。

> 静雯当前电脑的独立演示入口见[本机启动说明](local-demo-launcher.md)：前端 18096、后端 18098。下文保留跨机器开发环境的配置方法，端口以各自配置为准。

适用范围：第一周正式前后端，尚不是公网部署。下文命令以 **G01-project 根目录**为起点，数据库、Java/Maven/Node 使用当前机器实际安装位置。不会自动安装或启动数据库服务，不复用写死的作者电脑路径。

## 1. 准备环境

| 工具 | 要求 | 检查 |
|---|---|---|
| JDK | **Java 21**，不是仅 JRE，也不是 Java 17/23 | `java -version`、`javac -version` |
| Maven | 建议 3.9.x；本轮使用 3.9.9 | `mvn -version` 同时检查它实际使用 Java 21 |
| MySQL | **8.0.16+**，必须执行 CHECK 约束；本轮 8.0.45 | 客户端连接后 `SELECT VERSION();` |
| Node.js | `^20.19.0` 或 `>=22.12.0`；本轮 24.14.0 | `node --version` |
| npm | 随兼容 Node 配套；本轮 11.9.0 | `npm --version` |
| PowerShell | 使用附带启动脚本时为 **7+** | `$PSVersionTable.PSVersion` |

若命令不在 PATH，只为当前终端加入本机实际工具目录；不要改其他项目的 JDK。可通过 `JAVA_HOME` 指定 JDK 21；IDEA 运行配置也要分别选择项目 SDK、Maven Runner JDK 与 Java 21。

本机新缓存和临时数据继续放 E 盘。以下路径是存储选择，不是源码位置依赖；在其他机器可以改成其可写的数据盘：

```powershell
$env:YIRI_DATA_ROOT = 'E:\CodexData'
New-Item -ItemType Directory -Force -Path (Join-Path $env:YIRI_DATA_ROOT 'temp') | Out-Null
$env:TEMP = Join-Path $env:YIRI_DATA_ROOT 'temp'
$env:TMP = $env:TEMP
$env:NPM_CONFIG_CACHE = Join-Path $env:YIRI_DATA_ROOT 'cache/npm'
$mavenCache = Join-Path $env:YIRI_DATA_ROOT 'cache/maven'
```

只影响当前终端与它启动的子进程，不设置 Windows 全局 TEMP/TMP。若 E 盘不可用，本机不能无提示回退到 C 盘。

## 2. 建立一个新的空库

保留 `database/` 与 `backend/storage/demo/`。先使用自己有权限的 MySQL 账号连接；`-p` 后不写密码，让客户端交互提示：

```powershell
mysql --host=127.0.0.1 --port=3306 --user=root -p --default-character-set=utf8mb4
```

这里 `root` 是建库账号示例；如果使用其他有建库权限的账号，替换 `--user`，不要重置已有账号。进入 MySQL 后执行：

```sql
CREATE DATABASE exhibition CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE exhibition;
SHOW TABLES;
SOURCE database/schema.sql;
SOURCE database/seed.sql;
SOURCE database/verify-seed.sql;
```

- `CREATE DATABASE` 若提示同名库已存在，先核对用途，选择新的库名；不要直接覆盖已有项目数据。
- `SHOW TABLES` 应为空。SQL 文件不创建/删除数据库、不修改数据库用户、不关闭外键检查。
- `SOURCE` 是 MySQL 客户端命令；从项目根目录启动客户端时上述相对路径有效。使用数据库 GUI 时，在新库执行 `schema.sql`，然后执行 `seed.sql`。按评分截图使用 `data.sql` 时，以其替代 `seed.sql`；两个文件内容一致，重复导入会冲突。
- 两份脚本各执行一次；不是迁移脚本，不支持在已经有数据的库重复灌入。遇到错误即停止排查，不使用 `--force` 跳过。
- `verify-seed.sql` 为只读一致性校验，刚初始化时每项违规数应为 0。它只适用于初始种子场景，后续注册或业务操作后不要把种子计数假定为不变。
- seed 日期相对执行当天的中国时区生成；演示数据与人物、图片均为虚构，不是实际运营成果。

本轮空库完整初始化的真实验证记录见 [种子初始化结果](api-test/seed-initialization-result.md)；其他机器仍须按自己的环境重新验证。

## 3. 构建后端并注入本地配置

终端 A 从项目根目录执行，Maven 使用项目镜像文件和数据盘缓存，不覆盖全局 settings：

```powershell
mvn -f backend/pom.xml -s scripts/maven-settings.xml "-Dmaven.repo.local=$mavenCache" package
```

成功产物：`backend/target/exhibition-backend-1.0.0.jar`。`mvn package` 会运行单元测试；构建测试不要求真实数据库密码。运行应用时再设置配置：

```powershell
$projectRoot = (Get-Location).Path
$env:DB_URL = 'jdbc:mysql://127.0.0.1:3306/exhibition?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai'
$env:DB_USERNAME = Read-Host '输入本地数据库账号'
$databasePassword = Read-Host '输入本地数据库密码' -AsSecureString
$env:DB_PASSWORD = [Net.NetworkCredential]::new('', $databasePassword).Password
$databasePassword.Dispose()

# 为本次本地会话产生随机密钥；不输出密钥，不写入文件。
$jwtBytes = New-Object byte[] 48
$jwtRandom = [Security.Cryptography.RandomNumberGenerator]::Create()
try {
    $jwtRandom.GetBytes($jwtBytes)
    $env:JWT_SECRET = [Convert]::ToBase64String($jwtBytes)
} finally {
    $jwtRandom.Dispose()
}

$env:SPRING_PROFILES_ACTIVE = 'dev'
$env:SERVER_PORT = '8080'
$env:FILE_STORAGE_ROOT = Join-Path $projectRoot 'backend/storage'
java "-Djava.io.tmpdir=$env:TEMP" -jar backend/target/exhibition-backend-1.0.0.jar
```

把 JDBC 的端口和库名改为第 2 步真实值，数据库账号应拥有该库应用所需权限。示例未在源码中写入任何运行密码。`JWT_SECRET` 接收原始 UTF-8 字符串，不做 Base64 解码；上面的随机 Base64 字符串只是生成安全长度字符串的方法。至少 32 UTF-8 字节，启动时会校验。

随机生成新密钥会令之前签发的 Token 失效；同一部署重启要通过自己的环境配置保留同一密钥。真实密钥不提交 Git，也不写入报告。后端 `.env.example` 只是字段说明，**Spring Boot 不会自动读取它**。

启动后访问：

- 健康接口：`http://127.0.0.1:8080/api/health`，数据库正常时 HTTP 200、`data.status=UP`。
- 开发接口文档：`http://127.0.0.1:8080/doc.html`。
- OpenAPI JSON：`http://127.0.0.1:8080/v3/api-docs`。

## 4. 启动前端

另开终端 B，从项目根目录执行。环境变量不会自动从终端 A 传到 B，因此此终端也指定自己的缓存：

```powershell
$env:YIRI_DATA_ROOT = 'E:\CodexData'
$env:TEMP = Join-Path $env:YIRI_DATA_ROOT 'temp'
$env:TMP = $env:TEMP
$env:NPM_CONFIG_CACHE = Join-Path $env:YIRI_DATA_ROOT 'cache/npm'
$env:API_TARGET = 'http://127.0.0.1:8080'
Set-Location frontend
npm.cmd ci --ignore-scripts
npm.cmd run build
npm.cmd run dev
```

Windows 推荐 `npm.cmd`，避免命中受执行策略影响的 npm.ps1；其他系统使用 `npm`。依赖由 `.npmrc` 指定国内镜像，锁文件控制版本。浏览器打开 `http://127.0.0.1:5173`，同域 `/api` 由 Vite 转发给 `API_TARGET`。

若需要不同端口，例如后端 18088、前端 18087：终端 A 设置 `SERVER_PORT=18088` 后运行；终端 B 设置 `API_TARGET=http://127.0.0.1:18088`，执行 `npm.cmd run dev -- --port 18087`。端口示例不是生产配置；不自动结束占用端口的其他程序。

正常开发代理方案无需让浏览器直接跨域访问后端。`VITE_API_BASE_URL` 默认留空；它与所有 `VITE_*` 值会进入浏览器代码，不能存数据库密码或 JWT 签名密钥。

## 5. 可选的相对路径启动脚本

已经安装工具、完成数据库初始化和 npm 依赖安装后，可以在项目根目录用 PowerShell 7 运行：

```powershell
# 终端 A：先按上文注入 DB/JWT 环境变量，再运行。
./scripts/start-local.ps1 -Component Backend -DataRoot $env:YIRI_DATA_ROOT

# 终端 B：另一个终端启动前端。
./scripts/start-local.ps1 -Component Frontend -DataRoot $env:YIRI_DATA_ROOT
```

脚本从自身位置寻找项目，前后端保持当前终端前台运行；**不会自动安装工具/服务、初始化数据库、关闭其他进程或修改系统环境**。脚本默认先构建再启动，已构建可加 `-SkipBuild`。自定义端口使用 `-BackendPort 18088 -FrontendPort 18087`；前端若已设置 `API_TARGET`，以该变量为准。Maven 不在 PATH 时，可传 `-MavenCommand` 为当前机器实际 Maven 可执行文件。

启动脚本已完成 PowerShell 语法解析检查；本轮服务的实际验证使用直接构建/启动命令，未把“脚本存在”写成它已在所有电脑运行成功。

## 6. 演示账号与图片目录

刚执行 seed 后，以下专用演示账号的密码统一为 **`Cezhan2026!`**；这不是数据库密码或 JWT 密钥。公开生产上线前必须替换或禁用演示账号。

| 账号 | 角色 | 用途 |
|---|---|---|
| `demo_provider` | 作品提供者 | 自己的借展记录；公开征集与本人参与的展览 |
| `demo_curator` | 策展人 | 负责展览及关联借展 |
| `demo_staff` | 现场工作人员 | 被分配展览及关联借展 |
| `demo_admin` | 管理员 | 管理查询与用户管理接口 |
| `other_provider` / `other_curator` / `other_staff` | 其他同角色 | 数据隔离对照 |
| `disabled_provider` | 停用提供者 | 登录拒绝场景 |

其他辅助提供者见 `seed.sql`。页面注册的新账号只有 PROVIDER，不允许自行选择管理员。

保留 `backend/storage/demo/` 中全部 PNG 与 `manifest.json`；数据库保存相对 `storage_key`，`FILE_STORAGE_ROOT` 指向其父目录 `backend/storage`。例如 key 为 `demo/cover-01.png`，实际由存储根目录加此 key 定位。不要把 `FILE_STORAGE_ROOT` 设成 `backend/storage/demo`，否则会多拼一层 demo。

前端只通过 `/api/public/media/{id}` 访问可公开图片；私有交接/异常素材通过鉴权接口读取。不要将整个 storage 目录映射成公开静态目录。文件为原创城市插画与过程示意，不能作为真实交接摄影证明。

## 7. 环境模式与常见问题

| 情况 | 处理 |
|---|---|
| `dev` | 明确开放 Knife4j/OpenAPI，适合本地学习；此配置直接开启文档，不能以 `API_DOCS_ENABLED=false` 覆盖其硬编码的 true |
| `prod` | 必须显式设置 `SPRING_PROFILES_ACTIVE=prod`；文档默认关闭，`API_DOCS_ENABLED=false` 保持关闭；私有 UI、JSON 与 webjars 入口同时受拦截 |
| 图片回退成“示意封面” | 检查 FILE_STORAGE_ROOT、demo 文件是否完整、当前展览/作品是否获准公开；不要绕过鉴权直接公开磁盘 |
| 健康返回 503 | 检查 MySQL 是否已由你启动、DB_URL/账号/密码、库是否初始化；不要把密码贴进截图 |
| 页面提示连接失败 | 先检查后端健康，再检查 API_TARGET 和端口；重启 Vite 才能加载变更的开发环境配置 |
| 新密钥后旧登录失效 | 正常签名失效，退出/重新登录；固定部署密钥需要安全环境注入 |
| 生产刷新详情 404 | 静态服务器需要 history 回退到 `/index.html`；`/api` 优先转后端并保留真实 HTTP 状态 |

个人评分标准按教师可复现的本地运行验收。你要求的中国大陆公网网址另行验证，学校资源确认后按[部署说明](deployment.md)接入。
