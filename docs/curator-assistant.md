# 小一策展助理

更新日期：2026 年 11 月 10 日。

小一是“一日策展”的立体策展伙伴。用户确定的形象为陶土色贝雷帽、鼠尾草绿外套、奶油色长裤和手中的展览册。网页使用真正的三维几何、灯光与关节动画；图片仅用于不支持 WebGL 的设备回退。

## 使用流程

1. 使用策展人账号登录，从顶部导航下方的小一专区打开助理。
2. 选择本人负责的展览。展览详情页会自动选中当前展览。
3. 选择“展览标题与介绍”或“作品展签”。前者最多选 12 件已批准的借展作品；后者选择一件已经安排展位、尚未安装的作品。
4. 填写观众、主题和表达风格，点击“请小一起草”。页面明确说明此次发送给 DeepSeek 的文字资料范围。
5. 对照引用资料核对作者、作品和来源，编辑标题或正文。模型没有读取图片，不能据此证明画面细节。
6. 点击确认采用。展览方案写入展览标题和介绍；展签通过现有二维布展服务保存，旧展签进入布展历史。
7. 历史记录保留原始资料、模型原稿、人工采用内容及时间。可以下载文字稿，也可以进入业务页面查看保存结果。

作品标题、作者和来源来自 MySQL。普通观众可查看小一的介绍；作品提供者、现场工作人员和管理员不能调用策展生成接口。AI 不执行借展审批、资源分配、交接确认或展览状态流转。

## 立体形象与动作

- 原创形象：小一。纸黏土材质，沿用站点奶油色、陶土色与绿色。
- 打开时轻抬肩、弯肘招手，再平缓收手；手指并拢，握书手托在册子下沿。
- 鼠标靠近时转头，间歇眨眼；生成中低头阅读，书与托书手保持接触。
- 面板提供“暂停动作”，支持系统的“减少动态效果”；离屏、隐藏标签页停止持续渲染，退出时释放几何、材质和 WebGL 上下文。
- Three.js 0.187.0 随构建产物本地加载，按需分包。模型使用本地代码生成，不依赖外部模型或纹理地址。
- 动态录像：`docs/evidence/assistant/xiaoyi-motion.mp4`，为实际网页模型录制。

## DeepSeek 官方配置

官方文档核对地址：[首次调用](https://api-docs.deepseek.com/)、[Chat Completions](https://api-docs.deepseek.com/api/create-chat-completion/)、[JSON 输出](https://api-docs.deepseek.com/guides/json_mode/)。当前使用模型标识 `deepseek-v4-pro`。

| 环境变量 | 用途 | 默认值 |
| --- | --- | --- |
| `DEEPSEEK_API_KEY` | 官方 API 密钥，只保存在后端运行环境 | 空，助理显示等待配置 |
| `DEEPSEEK_BASE_URL` | HTTPS 接口基础地址 | `https://api.deepseek.com` |
| `DEEPSEEK_MODEL` | 模型标识 | `deepseek-v4-pro` |

本机 Windows 可在 PowerShell 中执行 `. ./scripts/configure-assistant.ps1`。脚本使用不回显输入，通过 Windows DPAPI 加密保存到 `E:/CodexData/work/javaweb-assistant/deepseek-key.local.xml`，仅当前 Windows 用户可解密。它只设置当前进程环境，不修改系统环境。随后在同一终端启动后端。已有配置可执行 `. ./scripts/configure-assistant.ps1 -LoadOnly` 后再启动后端。

服务器直接注入以上环境变量，或填写被 Git 忽略的 `.env` 后启动 Compose。密钥不进入前端、仓库、截图或测试集合。不得将本机密钥文件加入课程压缩包。

后端使用 Java 21 `HttpClient` 请求官方 HTTPS 接口，8 秒连接超时、65 秒请求超时，不跟随重定向。前端等待 80 秒，本地预览代理同步延长对应请求的超时；Nginx 接口读取超时 90 秒。不会自动重试付费请求，避免不明确的重复调用。

## 数据与权限

新增辅助表 `assistant_draft`，项目共 18 张表。空库执行 `schema.sql` 与 `seed.sql` 即可；现有数据库只需执行一次 `database/migrations/V106__assistant_drafts.sql`。助理调用历史初始为空，主要业务表原有不少于 10 条的数据不变。

| 字段 | 作用 |
| --- | --- |
| `creator_id`、`exhibition_id` | 创建人与展览外键 |
| `kind` | `PLAN` 或 `LABEL` |
| `request_key` | 同用户请求唯一编号，避免重复计费 |
| `instruction`、`context_json` | 用户需求与数据库资料快照 |
| `content_json`、`accepted_json` | 模型原稿与人工采用内容，分开保存 |
| `status`、`error_code` | 请求状态与规范错误码 |
| `model`、`created_at`、`updated_at` | 使用模型及生成、采用时间 |

索引包括 `(creator_id, request_key)` 唯一索引、`(creator_id, exhibition_id, id)` 历史分页索引，以及 `(creator_id, created_at, status)` 用量查询索引。生成状态为 `GENERATING → GENERATED → ACCEPTED`，异常为 `GENERATING → FAILED`。

生成前检查角色、展览所有权与选中借展记录归属；先在短事务中预留请求，再在事务外调用模型。对同一用户的用量检查使用行锁，每人最近 24 小时最多 20 次，同时只允许一个生成请求。重复编号返回已有记录；其他实例也不会重复发起调用。进程意外中断后的未完成记录在下一次生成时按两分钟阈值标记失败。

采用时重新校验所有权、展览版本、作品资料快照和业务状态；展签还检查布展版本并复用现有布展事务。若记录采用结果失败，展览介绍或展签写入一并回滚。模型响应只接收规定 JSON 字段，拒绝空白、截断、超长或引用未知作品的结果。展示使用 Vue 文本插值，不执行模型返回的 HTML。

## 接口

六个新增接口均需要 JWT 与 `CURATOR` 角色；当前合计 66 个 REST 操作。

| 方法 | 路径 | 作用 |
| --- | --- | --- |
| GET | `/api/assistant/status` | 配置状态，不返回密钥 |
| GET | `/api/assistant/exhibitions/{id}/context` | 本人展览与可用作品 |
| POST | `/api/assistant/drafts` | 起草方案或展签 |
| GET | `/api/assistant/drafts?exhibitionId=…&page=1&pageSize=5` | 本人草稿分页 |
| GET | `/api/assistant/drafts/{id}` | 草稿与引用资料 |
| POST | `/api/assistant/drafts/{id}/acceptance` | 确认并采用人工编辑内容 |

生成请求字段为 `requestKey`、`exhibitionId`、`kind`、`loanIds`、`instruction`。采用请求字段为 `expectedVersion`、`expectedLayoutVersion`、`title`、`body`。未配置返回 `503/AI_NOT_CONFIGURED`；上游超时返回 `504/AI_TIMEOUT`；无效输出返回 `502/AI_INVALID_RESPONSE`；并发和版本冲突使用明确的 `409` 错误。

## 核验范围

- Maven 构建和 46 项测试通过，其中新增 12 项使用独立 MySQL 数据库验证资料隔离、并发幂等、编辑采用、展签历史、异常记录及多表回滚。该组测试使用受控模型替身，未向 DeepSeek 发起付费调用。
- `scripts/check-assistant.py`：真实 HTTP 认证、参数、权限、未配置回退与健康接口检查。
- `scripts/check-assistant-ui.cjs`：真实登录、资料读取、3D 画布、动作暂停、减少动态、响应式和本地资源加载；生成与采用的界面展示另用明确的响应替身验证。数据库采用行为由上述真实 MySQL 集成测试验证。
- 2026-11-10 已加载用户在本机加密保存的配置。实际浏览器通过 Java 后端调用 `deepseek-v4-pro`，完成一份展览介绍与一份作品展签的真实生成、人工编辑和采用，16 项检查通过，未使用模型响应替身。两份成功稿分别约 17.3 秒、5.5 秒返回；这是本次观测值，不代表固定响应时间。
- 在独立测试展览 61006 上，确认介绍持久化、展签写入二维布展、其余展位不变、旧展签保留、历史包含原稿与采用稿、重复请求取得同一记录。另用 MySQL 直接核对两份已采用记录与业务字段一致。见[真实调用结果](api-test/assistant-live-results.json)、[数据库读回结果](api-test/assistant-live-persistence-results.json)及 `evidence/assistant/live-*.png`。
- 首次真实生成返回不符合输出契约的内容，被记录为 `FAILED/AI_INVALID_RESPONSE`，未修改业务资料。随后明确提示词中的引用 ID 列表、文案长度，并补充不含正文和密钥的失败原因日志。一次单独诊断调用仅用于核对服务返回结构；两份最终成功文案均重新通过应用真实调用生成。失败记录保留，不冒充成功记录。
- 2026-11-17 已在全新隔离 MySQL 中重新执行全部 46 项 Java 测试，含 12 项助理集成测试，失败、错误和跳过均为零，`mvn package` 成功。助理故障回滚测试改用临时 CHECK 约束，不再要求应用测试账号拥有全局 SUPER；模型响应使用受控替身，未产生付费调用。另有 151 项业务和 15 项事务并发检查通过，见[修复与复测](backend-verification-fix-2026-11-17.md)。普通策展流程不依赖模型服务。

助理是课程主流程之上的扩展功能。Java 21、Spring Boot、MyBatis-Plus、MySQL、JWT、BCrypt 与 Knife4j 保持原有体系。Three.js 和模型接口为新增扩展，不描述为课程原有教学内容。此轮工作在本地，尚未更新已发布 Git tag、课程报告、PPT、总演示视频和压缩包。
