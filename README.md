# 一日策展

软工2401班 · 黄静雯 · Java Web 后端开发技术个人课程设计。一个面向书店、画廊和社区文化空间的城市微展览平台。

**先看[个人作业 32 条逐项验收](docs/逐条验收.md)或[老师验收指南](最终验收指南.md)。** 页面提供公开展览、二维布展图、四角色工作台和实物交接档案。后端提供 58 个 REST 操作，正常借展有七个状态，支持损伤复核、档期冲突与事务回滚。

## 本机和换电脑运行

本机成品入口为 [正式页面](http://127.0.0.1:18086/)，开发环境可以查看 [Knife4j](http://127.0.0.1:18088/doc.html)。这两个地址只指向正在使用的这台电脑。

换电脑时先解压完整发布包，并在新的 MySQL 8 空库中依次执行 `database/schema.sql`、`database/seed.sql`。评分截图中的 `data.sql` 与 `seed.sql` 是同一份初始数据，二选一执行。仓库使用 MySQL 8.0.16+ 的 CHECK 约束。准备 Java 21 与 Node.js 后，按[本地启动文档](docs/local-startup.md)注入 DB_URL、DB_USERNAME、DB_PASSWORD、JWT_SECRET；密钥应为独立生成的随机值。保留 backend/storage 下的演示图片。以下命令从项目根目录运行。

```powershell
$env:FILE_STORAGE_ROOT=(Resolve-Path backend/storage).Path
$env:SPRING_PROFILES_ACTIVE="dev"
java -jar backend/target/exhibition-backend-1.0.0.jar
```

保持后端终端运行，另开一个终端执行 `node scripts/preview-local.cjs`，打开 [本地预览](http://127.0.0.1:5173/)。发布包带有 JAR 和已构建的前端，预览脚本只使用 Node.js 内置模块。自行从源码构建时，在 backend 目录执行 `mvn -s ../scripts/maven-settings.xml package`，在 frontend 目录执行 `npm ci --ignore-scripts` 和 `npm run build`。亦可按启动文档使用 `scripts/start-local.ps1`。容器部署见[部署说明](docs/deployment.md)。

## 课程项目与数据

| 目录或文件 | 用途 |
|---|---|
| backend、frontend | Java 21 / Spring Boot 3 / Maven / MyBatis-Plus / jjwt / BCrypt / Knife4j；Vue 3 前后端分离 |
| database | MySQL 8 表结构、初始数据、种子一致性检查 |
| [需求](docs/requirements.md)、[数据库设计](docs/database-design.md)、[可缩放 ER 图](docs/er-diagram.svg) | 四角色、状态流转、16 表、关联与索引 |
| [接口导出](docs/api-doc/openapi-1.0.0.json)、[最终验证](docs/final-acceptance.md)、[业务记录](docs/business-flow-record.md) | 参数、结果、异常、权限、竞态与回滚 |
| [课程学习映射](docs/course-learning-map.md)、[评分要求](docs/course-requirements-checklist.md) | 教学方法、源码入口与 R01—R32 |
| [贡献表](docs/contribution-table.md)、[AI 使用说明](docs/ai-usage-statement.md) | 已发生的工作及学生本人复核登记 |
| [课程设计报告](课程设计报告.docx)、[演示 PPT](项目演示.pptx)、[运行演示](运行演示.mp4) | 20 页教师模板报告、20 页演示文稿与实际页面录像 |

登录演示账号为 `demo_provider`（提供者）、`demo_curator`（策展人）、`demo_staff`（现场）、`demo_admin`（管理）。本地演示口令均为 `Cezhan2026!`。只在演示数据环境中使用这些账号。

最终源码与报告、PPT、视频随 Git 标签 `v1.0.3` 保存，构建产物与版本校验文件随 ZIP 交付。本次修订整理报告和演示文稿，应用源码沿用 v1.0.2。生产模式已在本机用 Nginx、JAR、MySQL 联调。国内公网与容器实机验证的条件见部署说明。
