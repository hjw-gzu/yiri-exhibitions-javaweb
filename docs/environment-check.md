# 本机开发环境核查

核查日期：2026-11-05。第 1—4 节保留初次盘点结果；同日后续已完成独立 MySQL 连接、DDL 与最小 Boot 构建/JAR 验证，详见第 6 节和 `environment-verification.md`。没有读取用户已有数据库密码或云凭据。

## 1. 核查结果

| 组件 | 实际发现 | 当前判断 | 下一步 |
|---|---|---|---|
| Java 默认入口 | PATH 指向 Oracle `javapath`；直接调用该入口未及时返回，已停止该次检查 | 不作为当前项目可靠入口 | 使用明确的 Java 21 路径配置本项目 |
| 独立 Oracle JDK | `E:\Java`，Java / javac 23.0.2 | 版本不符合本项目 Java 21 要求 | 保留原安装，不更改其他项目的 Java |
| IDEA 自带 Java | `E:\Java\idea\IntelliJ IDEA 2024.3.2.2\jbr`，Java / javac 21.0.5 | 最小编译与运行通过，可做本地准备验证 | 正式项目构建仍需验证；后续独立 JDK 21 与部署版本统一配置 |
| 其他已找到 JDK | 用户 `.jdks` 下发现 `ms-17.0.20.1` | 不是课程要求版本；未执行其版本命令 | 不用它构建本项目 |
| Maven | IDEA 自带 3.9.9；不在当前 PATH | 明确项目工作目录后版本检查通过，返回 0，显示使用 Java 21；初次提示处理见第 3 节 | 继续验证实际依赖解析与完整构建 |
| MySQL 客户端 | `D:\MySQL\MySQL Server 8.0\bin\mysql.exe`，8.0.45 | 客户端可执行；注册表亦显示 MySQL Server 8.0.45 已安装 | 继续确认服务和数据库连接 |
| MySQL 服务 | 当前检查未看到 `mysqld` 进程；服务管理器读取被系统权限限制 | 无法据此断言服务未安装或确定停止；数据库连接未验证 | 在可用权限下核对实际服务与端口，再连接验证 |
| Git | `D:\Git\cmd\git.exe`，2.53.0.windows.2 | 版本检查通过 | 工程建立后纳入版本管理；最终验收后创建 tag |
| Node.js | `C:\Program Files\nodejs\node.exe`，24.14.0 | 版本检查通过 | 前端依赖选定后验证构建，不凭版本号宣称前端已可运行 |
| npm | 通过 Node 执行 npm CLI，11.9.0 | 版本检查通过 | 新缓存指定到 E 盘，验证实际安装与构建 |
| IntelliJ IDEA | 2024.3.2.2，位于 `E:\Java\idea` | 安装记录与相关文件存在 | 后端建立后导入并选择 Java 21 |
| Apifox | 本机程序文件存在，产品版本 2.8.47.0 | 已找到安装；未在本轮验证登录和集合运行 | 接口建立后导入集合并执行 |
| Docker | 当前 PATH 和标准程序路径未发现可执行文件 | 仅说明本轮未找到，不能排除装在其他位置 | 收到 Docker 课程细则后核对安装方式和验收需求 |
| E 盘 | 检查时约 111.6 GiB 可用 | 当前准备工作可继续使用 E 盘 | 后续下载和构建仍使用 E 盘；空间数值会变化 |

安装存在、版本命令通过、项目构建通过、业务运行通过是不同结论。本次没有将它们混写。

## 2. 已执行的最小 Java 21 验证

使用 IDEA 内的 `javac.exe`，按 `--release 21` 编译检查程序，再使用同一路径下的 `java.exe` 运行。程序在运行时检查 Java 主版本必须为 21。

```text
java version: openjdk 21.0.5 (JetBrains Runtime)
javac version: 21.0.5
compile: --release 21 -encoding UTF-8
result: Java 21 compile/run check passed: PREFLIGHT-001
exit code: 0
```

检查源码与 class 只放在 `E:\CodexData\work\javaweb-week1-preflight`，没有写入用户已有项目。该检查证明 Java 21 的基础编译与运行可用，不证明 Spring Boot、数据库、打包或业务功能已通过。

## 3. Maven 验证的实际边界

本轮仅在子进程中把 `JAVA_HOME` 指向上述 Java 21，并将临时目录指向 E 盘，然后运行 IDEA 自带 Maven 的版本命令。

```text
Apache Maven 3.9.9
Java version: 21.0.5, vendor: JetBrains s.r.o.
platform encoding: UTF-8
MAVEN_EXIT_CODE=0
```

初次命令还出现 `Access is denied.` 提示。检查 Maven 启动脚本后发现，它会向父目录查找 `.mvn`；后续在子进程明确设置 `MAVEN_BASEDIR` 为本项目目录，并从该目录重复版本检查，输出不再出现此提示，退出码为 0。该处理只限定本次调用的项目基目录，没有修改系统权限、全局环境变量或现有软件。

后续本机调用可沿用以下项目级配置；完整构建仍须在 `pom.xml` 建立后执行。这些是当前电脑路径，交付给其他机器时须使用该机器实际 Java 21/Maven 路径。

```powershell
$env:JAVA_HOME = 'E:\Java\idea\IntelliJ IDEA 2024.3.2.2\jbr'
$env:MAVEN_BASEDIR = 'E:\CodexData\2026-11-05\https-my-xr-github-io-javaweb\outputs\G01-project'
$env:MAVEN_SKIP_RC = '1'
$env:TEMP = 'E:\CodexData\temp'
$env:TMP = 'E:\CodexData\temp'
$env:MAVEN_OPTS = '-Djava.io.tmpdir=E:\CodexData\temp'
& 'E:\Java\idea\IntelliJ IDEA 2024.3.2.2\plugins\maven\lib\maven3\bin\mvn.cmd' -version
```

此处只验证版本，不下载依赖；实际构建时还要通过项目 settings 或参数将 Maven 本地仓库明确指向 E 盘。

Maven 镜像方案采用用户提供的[阿里云 Maven 官方说明](https://developer.aliyun.com/mirror/maven)，其公共仓库地址为 `https://maven.aliyun.com/repository/public`。本轮只核对官方配置说明，尚未验证项目依赖下载，未覆盖用户全局 settings.xml。

## 4. 项目级配置原则

- 当前发现的工具可先复用。独立 Java 21 或 Maven 如需补齐，使用 E 盘目录，不盲目重复安装。
- 新依赖缓存使用 `E:\CodexData\cache` 下相应目录；新临时文件使用 `E:\CodexData\temp`。
- Java、Maven、npm 的配置优先限定到本项目或本次终端；不改 Windows 全局 TEMP/TMP，不移动已有工具。
- 后端依赖版本以用户要求和兼容性验证为准，不能仅因缓存里存在某个版本就直接选用。
- 数据库地址、账号、密码、JWT 密钥由本机配置或环境变量提供；不在仓库、报告和聊天中保存真实秘密。
- MySQL 连接验证先确认实际服务与现有账号；不尝试猜密码，不重置已有数据库账号。

## 5. 尚未完成的环境验收

- [x] Java 21 基础编译运行通过；Maven 指定项目基目录后版本检查无权限提示。
- [ ] 固定正式项目 Java 21/Maven 及 E 盘依赖缓存配置，验证完整构建。
- [x] 独立临时 MySQL 8.0.45 实例真实连接与新空库 DDL 验证通过；未验证或修改用户原有服务。
- [x] 阿里云镜像依赖解析与 Java 21 / Spring Boot 3.x 独立最小工程 package、JAR 运行通过。
- [ ] `schema.sql`、`seed.sql` 在空库执行，检查主要表数据量和关联。
- [ ] 运行项目级 `mvn package`，使用 `java -jar` 启动。
- [ ] 验证 `/api/health`、Knife4j、认证和接口测试集合。
- [ ] 验证前端依赖安装、构建及前后端联调。
- [ ] 按 Docker 课程细则验证容器环境。
- [ ] 验证服务器运行和国内普通网络公开访问。

正式业务工程相关检查仍未验收；同日独立验证结果按上述勾选区分，不把组件测试算成认证或业务完成。

## 6. 同日后续验证更新

新增实测已经完成：Java 21 + Boot 3.5.16 + Maven 3.9.9 最小程序打包、JAR 启动、MySQL 8.0.45 真实连接、BCrypt/JWT 两项测试和健康/OpenAPI/Knife4j HTTP 检查。镜像使用阿里云公共仓库，所有新缓存和构建放 E 盘。

16 表最新 DDL 在新空库一次执行成功；10 组数据库层检查通过，包括两客户端争用唯一预约、SQL 多表失败后显式回滚。配套证据见 [技术栈验证](environment-verification.md) 和 [数据库结果](api-test/database-constraint-result.md)。

验证使用 E 盘新建临时 datadir 和专用生成口令，仅监听 127.0.0.1:33307；不需要用户交出已有数据库密码，不修改原有实例。正式开发库、seed、Service/API 和公网仍须后续建立与验收。临时运行资源的收尾状态见第一日记录。
