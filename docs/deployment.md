# 部署与国内访问

## 已验证环境

Windows 本地运行 Nginx 提供 frontend/dist，/api 原路径转发到生产配置的 Java 21 JAR 与 MySQL 8。浏览器验证首页、详情刷新、登录与健康检查；前端业务资源均来自同一来源。开发环境单独开放 Knife4j。详细 HTTP 结果见 [production.json](api-test/final/production.json)。发布 ZIP 可以离线使用预构建 JAR、前端文件和种子插画，前提是电脑已安装 Java、MySQL 与 Node.js。任何线上用户图片均应备份数据库和存储目录两部分。

## 有 Docker Engine 的机器

1. 使用支持 Compose v2 的 Linux 容器引擎，在项目根目录复制 `.env.example` 为 `.env`（PowerShell 可运行 `Copy-Item .env.example .env`）。分别填入独立的应用库密码、MySQL root 密码、至少 32 字节的 JWT 密钥。在 PowerShell 7 中可用 `[Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))` 生成随机值，每个字段单独生成。请勿提交真实值。
2. 在项目根目录运行 `docker compose config --quiet`，再运行 `docker compose up --build -d`。三项服务为 db、backend、web。首次创建空数据卷时，MySQL 按 01、02 顺序导入 schema 与 seed。重复启动复用已有卷。数据库按表探测就绪，后端通过 /api/health 检查真实数据库，web 随后启动。
3. 用 `docker compose ps` 确认健康，再打开 [容器本机入口](http://127.0.0.1:8080/)与[健康接口](http://127.0.0.1:8080/api/health)。发布包默认只将网页端口绑定本机；DB 和后端端口留在容器内部。需在受控本机检查文档时设置 `API_DOCS_ENABLED=true` 并重新创建后端，验证后恢复 false。
4. 上传附件持久化到 uploads 卷。普通停止使用 `docker compose stop`。升级前备份数据库和附件，保存后端与前端的同一版本。构建依赖使用项目 Maven 镜像与 npm 配置；镜像源可用 MYSQL_IMAGE、MAVEN_IMAGE、JRE_IMAGE、NODE_IMAGE、NGINX_IMAGE 指定可访问的可信仓库。网络受限的交付现场可预先导入已验证的镜像。
5. 本机已静态核对 Compose 的 YAML、服务依赖、探针、数据卷和构建路径；与容器相同的 Nginx 路由在本机通过语法和实际请求验证。当前机器缺少可运行 Linux 容器的引擎，容器内构建、重启后的卷持久化及实际容器探针须在有引擎的机器上执行，上述步骤作为交接清单。

## 国内公网交付条件

当前没有已授权的服务器、域名与接入信息。选定服务商和地域后，按服务商要求完成相应接入手续、域名解析与 HTTPS。HTTPS 终止在上游时，把 PUBLIC_ORIGIN 设为实际网站来源（例如带 https 的域名，不含路径），让外层反向代理连到本机绑定的 web 端口，只对外提供网站 HTTPS。上线前更换或禁用全部演示账号，切换独立数据库和随机密钥，关闭生产接口文档，检查真实场地素材授权。演示数据可留在本地验收环境。

发布后分别用国内家庭宽带与手机流量、不使用代理，实测首页图片、登录、布展保存、私有图片、附件上传和详情刷新。登记网址、时间、网络、版本与结果，才能在项目记录中标为公网验收通过。
