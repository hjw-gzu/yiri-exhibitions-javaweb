# 一日策展前端

> 最终交付请先阅读 [项目入口](../README.md) 和 [验收记录](../docs/final-acceptance.md)。下方保留工程技术说明及阶段实现记录。

Vue 3 + Vue Router + Vite，原生 CSS，真实 HTTP/JSON 接口。第二周新增展览协作、现场办理、私有图片和流转时间线。

## 环境与安装

Node.js `^20.19.0 || >=22.12.0`；本机验证环境为 24.14.0。固定依赖见 `package.json` 和 `package-lock.json`。

在本目录的 PowerShell 执行（本机缓存遵循 E 盘偏好）：

```powershell
$env:TEMP = 'E:\CodexData\temp'
$env:TMP = 'E:\CodexData\temp'
$env:NPM_CONFIG_CACHE = 'E:\CodexData\cache\npm'
npm.cmd ci --ignore-scripts
```

`.npmrc` 使用国内 npm 镜像。运行页面不依赖该镜像；所有运行资源均打包或来自本应用后端。

## 本地启动

先按项目总 README 启动后端和数据库，再执行：

```powershell
$env:API_TARGET = 'http://127.0.0.1:8080'
npm.cmd run dev
```

默认访问 `http://127.0.0.1:5173`。后端使用不同端口时修改 `API_TARGET`；前端端口可用 `npm.cmd run dev -- --port 18087` 指定。默认绑定本机回环地址，不是公网发布。

可复制 `.env.example` 到 `.env.local` 配置本机环境。不要在任何 `VITE_*` 变量中存数据库密码、JWT 签名密钥或其他秘密：它们会被嵌入浏览器代码。

| 配置 | 说明 |
|---|---|
| `API_TARGET` | 仅开发服务器的 `/api` 反向代理目标，默认 `http://127.0.0.1:8080` |
| `VITE_API_BASE_URL` | 默认留空，使用同域 `/api`。仅在已配置后端跨域许可时使用不同 API 源地址；不得带末尾 `/api` |

## 构建与后续部署

```powershell
npm.cmd run build
```

生成 `dist/`。本轮已实际构建成功。部署时用国内服务器的 Nginx 等静态服务托管 `dist/`，同域转发 `/api` 到 Java 后端；Vue history 路由需要回退到 `/index.html`，否则直接刷新详情或工作台会返回 404。`/api` 必须优先匹配并保持其真实错误状态，不能回退成 HTML。

`npm.cmd run preview` 只用于检查构建页面。它不是生产服务，当前不提供开发 `/api` 代理；需要真实联调时使用上述 dev 服务或配置正式同域反向代理。

目前没有域名、服务器或真实公网发布，不声称已完成国内公开访问验收。

## 路由与行为

| 路由 | 当前行为 |
|---|---|
| `/` | 实际公开展览列表、关键词、分页；从列表选取实际展览作为主视觉 |
| `/exhibitions/:id` | 实际公开详情与已授权宣传图；不存在或未公开时显示错误 |
| `/login`、`/register` | 实际 JWT 登录、作品提供者注册；不提供自行选择管理员角色 |
| `/workspace` | 登录保护；按真实身份显示展览、借展、状态统计、操作统计与账号信息 |
| `/loans/:id` | 登录保护；从列表进入真实借展详情，显示物况、保管人、安装展位记录、实际安装和备注；可查看交接、附件、异常和时间线 |
| `/workspace` 管理员账号权限页 | 读取前 20 条用户记录；不伪装角色修改已经开放 |
| `/studio` | 按角色维护主数据、展览、成员，提交借展并保存展位与展签 |
| `/prototype/index.html#planner` | 独立历史交互原型，顶部标注演示数据，不写入数据库 |

公开页面使用公开 VO。工作台页面隐藏入口只改善体验，实际权限必须由服务端依据 JWT、角色、资源归属和展览成员关系校验。

Token 仅保存在当前标签页的 `sessionStorage` 与内存，刷新时通过 `/auth/me` 验证；退出或认证接口返回 401 后清理。密码不写入存储或日志。请求等待 15 秒后显示可重试错误；页面切换取消旧请求。

## 第二周实际验证

正式构建通过，转换 42 个模块。策展人从浏览器在南栖书房保存草稿、提交异常备注并查看私有图片。390 像素手机视口下借展详情无整页横向溢出。截图见 [验收记录](../docs/week2-completion-record.md)。二维画布与全角色逐页回归列入第三周。
