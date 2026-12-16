# 一日策展接口设计

当前版本按 HTTP 方法和路径共计 68 项操作，包括 60 项核心业务及 8 项助手操作。下文 A01—A58 对应第二周交付，账号调整历史及助手操作见本页末尾。注册成功返回 201，健康探针在数据库可用时返回 200、不可用时返回 503。[当前 OpenAPI](openapi-current.json) · [早期接口导出](openapi-1.0.0.json) · [注册与探针实测](../api-test/final/submission-audit.json)

依据：`../requirements.md`、`../database-design.md`、`../course-requirements-checklist.md`。表名与约束以数据库设计和 `database/schema.sql` 为准；接口使用驼峰 DTO/VO，不直接返回 Entity。

第一周导出与验证分开归档：接口集合 `../api-test/week1.postman_collection.json`，实测报告 `../api-test/week1-api-test-result.md`，Newman 原始结果 `../api-test/week1-newman-result.json`；执行结论只以已生成的报告内容为准。

## 作品登记与删除

在作品提供者的“我的作品”页面，新建调用 POST /api/artworks，列表用 GET /api/artworks?keyword=水岸&enabled=true&page=1&pageSize=10，详情和编辑分别使用 GET 与 PATCH /api/artworks/{id}。编辑后以响应中的 version 作为下次写入的 expectedVersion。

新增 DELETE /api/artworks/{id}?expectedVersion=1。路径编号须为正，版本号为非负整数，均为必填项。请求携带提供者的 Bearer 令牌，无请求体。服务在事务中锁定作品行并核对物主，删除语句按编号、物主、版本匹配，同时排除有实物或图片的作品。保留既有实物、附件和借展历史。已关联作品可在没有有效借展时选择停用。

| 状态 | 结果 |
|---|---|
| 200 | 删除一行，返回 {"code":"OK","message":"操作成功","data":null} |
| 400 / 401 | 缺少合法版本号或未登录 |
| 403 / 404 | 角色无权操作，或作品不存在、属于其他物主 |
| 409 | VERSION_CONFLICT 表示版本过期，BUSINESS_GUARD_FAILED 表示作品已存在关联 |

[本轮请求集合与结果](../api-test/20261215/README.md)

## 1. 公共契约

### 1.1 请求与响应

- 基路径 `/api`；JSON 使用 UTF-8，文件上传使用 multipart/form-data。
- 数据库 BIGINT 标识在 JSON 中统一作为十进制字符串，避免浏览器大整数精度丢失；示例 `"42"`。尺寸为毫米整数，宽高必须大于 0；布展不旋转。
- 日期为 `YYYY-MM-DD`，按北京时间自然日、首尾日均占用；时间戳为带时区 ISO 8601，例如 `2026-11-05T14:00:00+08:00`。
- 公开注册成功返回 HTTP 201，其他业务创建与读写成功返回 HTTP 200；返回 `Result<T>`，健康接口也使用 `Result<HealthVO>`。文件内容接口成功时返回二进制及正确 Content-Type，失败仍返回 JSON Result。
- 分页参数：`page=1`、`pageSize=10`；page≥1，pageSize∈[1,100]。超范围返回 400，超出最后一页返回空 records 和真实 total。排序仅允许明确字段，默认 `createdAt DESC,id DESC`。
- 所有 DTO 使用 `@Valid`；状态枚举、尺寸、日期顺序、备注长度和附件数量均校验。未知敏感字段如 role、ownerId、actorId 不接受为业务输入；注册出现 role 字段返回 400。
- 普通创建/修改 DTO 的字符串长度上限与数据库字段保持一致；错误 details 可返回字段名及说明，不回显密码、Token 或内部 SQL。

成功与失败示例只是结构样例，不是实际请求结果：

```json
{"code":"OK","message":"操作成功","data":{"id":"42","status":"APPROVED","version":2}}
```

```json
{"code":"VERSION_CONFLICT","message":"数据已更新，请刷新后重试","data":null,"details":{"currentVersion":3}}
```

`PageVO<T>={records,total,page,pageSize}`。无业务数据的成功响应使用 `data:null`。错误返回真实 HTTP 错误状态，不把所有错误包成 HTTP 200。

### 1.2 认证、角色与归属

认证方式为 `Authorization: Bearer <JWT>`，由 jjwt 签发/验证、HandlerInterceptor 校验；再从数据库核对用户当前启用状态和角色。Token 中的历史角色不能覆盖数据库当前授权。退出登录首版由前端清除本地 Token，不额外实现刷新 Token 体系。

| 简写 | 含义 |
|---|---|
| V | 访客；只可访问 A01—A03、A05—A07 明确的公开接口 |
| P | PROVIDER，作品提供者；只能维护自己的作品/实物、申请自己的实物、确认自己的归还与异常 |
| C(E) | CURATOR，且为展览 E 的负责策展人 |
| S(E) | STAFF，且当前是展览 E 的有效成员 |
| A | ADMIN；可管理基础配置、用户及查看业务审计，不代替提供者确认，不默认执行现场业务 |
| R(L) | 对借展 L 有读取关系的 P(物主)、C(对应展览)、S(对应展览) 或 A |

`/api/health`、注册、登录及 `/api/public/**` 中**本文列明的 GET 路径**进入白名单。不能用 `/api/**` 或任意 method 的模糊通配放行。开发环境按需放行 Knife4j 的静态页和 OpenAPI JSON；生产文档需演示授权，具体文档路径随实际组件版本配置，不计入 58 个业务接口。

Controller 检查角色入口，Service 检查成员/所有权和状态；当前用户从认证上下文读取，不能由请求体替代。请求结束清理用户上下文。列表、统计、文件下载也必须套用归属过滤。

错误角色调用明确受限模块返回 403；已登录用户请求不可见的私有对象统一返回 404，避免通过错误差异枚举他人单据。管理员审计使用相同只读接口，但不能绕过状态与双方确认规则进行写入。

### 1.3 公共错误码

下表是每个受保护接口的公共错误集；第 3 节各行另列业务错误，因此不重复填写认证、校验和系统错误。

| HTTP | code | 条件 |
|---|---|---|
| 400 | VALIDATION_ERROR | 参数缺失、非法枚举、日期/尺寸/页码不合法、未允许字段 |
| 401 | INVALID_CREDENTIALS | 账号或密码不匹配；不给出账号是否存在的区别 |
| 401 | AUTH_REQUIRED / TOKEN_INVALID / TOKEN_EXPIRED | 无 Token、验签失败或过期；禁用账号的旧 Token 也失效 |
| 403 | FORBIDDEN | 角色不允许执行该类操作 |
| 404 | NOT_FOUND | 不存在或当前用户不可见的资源 |
| 409 | VERSION_CONFLICT | expectedVersion 或 expectedLayoutVersion 已过期 |
| 409 | STATE_CONFLICT | 当前状态不支持该动作，例如已接收后取消 |
| 409 | RESOURCE_CONFLICT | 实体或展位档期已占用、实际保管方冲突 |
| 409 | DUPLICATE_SUBMISSION | 用户名/实物编号/同展览同实物申请等业务唯一约束冲突 |
| 409 | BUSINESS_GUARD_FAILED | 前置条件未满足，如尚有安装展品、未结异常、未确认交接 |
| 409 | FILE_BINDING_CONFLICT | 文件已绑定别处或用途/归属不匹配 |
| 413 / 415 | FILE_TOO_LARGE / FILE_TYPE_UNSUPPORTED | 大小或实际媒体内容不符合限制 |
| 500 | SYSTEM_ERROR | 未预料系统异常；客户端只看通用提示，详细堆栈留在受控日志 |
| 503 | SERVICE_UNAVAILABLE | 健康检查发现数据库不可用；不向外返回连接地址、口令或底层异常 |

### 1.4 并发、重试和版本

1. 所有修改既有对象的请求带 `expectedVersion`；Service 用状态/版本条件更新，成功时递增版本。布局单独用 `expectedLayoutVersion`，对应 exhibition.layout_version。
2. 同展览同实体申请由业务唯一约束保证只建一次；终态也不删除后重建。重复申请返回 409；前端查询现有单据定位结果。
3. 审批、接收、安装、拆下、归还和异常复核等重复动作，以状态/版本条件更新及关联记录约束保证一次有效变化。**本版不承诺所有 POST 的响应重放**：重试可收到明确 409，客户端刷新当前单据，不继续盲目连点。
4. 资源按日唯一约束为最终防线；接收时另以实体 `current_loan_id` 锁定实际保管，防止计划日期过期后重复收件。受控事务统一更新业务、占用、处理记录和状态日志。
5. 布展保存是完整 items 列表替换的事务；遗漏一项代表请求移除，但已有实际安装的项必须原位保留。后端按版本、归属、状态、尺寸、展位和日期重新检查，不信任客户端 preview。
6. 每次成功状态变更写状态日志（当前用户、服务器时间、前后状态、备注）；初始业务状态也有初始日志。失败写入回滚，不留“成功”状态日志。

对业务命令 A32、A37、A39—A47、A50、A52、A53，客户端发送 `X-Request-Id`（UUID），缺失或格式错误返回400，网络重试沿用原值。服务端对产生的 processing_record/incident_record 按“请求 UUID＋命令＋实体 ID＋记录类型”生成 64 字符 SHA-256 派生 request_id，满足记录表的操作者/请求唯一约束；批量命令各实体分别派生，避免同一请求多行互相冲突。只写状态日志的动作仍由状态/版本保证一次变化。重复键返回明确409，不承诺重放旧响应；未成功事务没有已提交键，可重试。此约束与状态/版本检查共同使用，不能只依赖前端防重复按钮。

## 2. DTO 与 VO 约定

### 2.1 常用 DTO

| DTO | 主要字段与规则 |
|---|---|
| RegisterDTO | username、displayName、password；角色固定 PROVIDER；用户名唯一；密码按课程规范验证并限制 BCrypt 可处理的 UTF-8 字节长度，不静默截断 |
| LoginDTO | username、password；错误请求不记录口令 |
| UserUpdateDTO | expectedVersion、role?、enabled?、reason；不能禁用/降权最后一个可用管理员；存在未结业务或未转交保管责任时拒绝造成流程无负责人的变更 |
| ArtworkCreate/UpdateDTO | title、authorName、category=PHOTOGRAPHY/ILLUSTRATION、description、promoAttachmentId?、publicConsent、enabled?；修改含 expectedVersion；owner 取当前 P。publicConsent 映射当前宣传附件的 public_authorized；管理员仅可作停用/撤销公开等管理调整，不能修改作者身份冒充作者 |
| ExhibitCreate/UpdateDTO | artworkId、code、widthMm、heightMm、displayMethod=WALL/EASEL、conditionNote?、enabled?；所有权跟随本人作品；修改含 expectedVersion；有借展历史或有效占用的关键字段按需求冻结 |
| ConditionRecordDTO | expectedVersion、targetCondition、reason；仅本人实物已在自己保管且无有效业务占用时可维护物况，targetCondition须不同于当前值；占用守卫只检查未结已批准借展及其当前/未来预约，已归还单据保留的当日/历史行不永久阻塞物况记录；变化写EXHIBIT日志，不虚造借展 |
| VenueDTO / SlotDTO | 场地 name/city/address/description/planWidthMm/planHeightMm/enabled；展位 code/name/xMm/yMm/maxWidthMm/maxHeightMm/displayMethod/enabled；坐标单位 mm，必须在场地平面范围内；修改含 expectedVersion |
| ExhibitionDTO | title、venueId、entryDate、openingDate、closingDate、returnDueDate、introduction、coverAttachmentId?；日期满足 entry≤opening≤closing≤returnDue；修改含 expectedVersion。收到任何申请后场地/日期锁定；code 由服务端生成，不让用户控制主键或负责人 |
| MembersDTO | expectedVersion、staffUserIds；替换展览工作人员集合，用户须启用且角色 STAFF；有实际保管责任未转交的成员不能移除 |
| TransitionDTO | expectedVersion、action、reason；action 仅允许第 4 节枚举，不接受任意 targetStatus |
| LayoutSaveDTO | expectedLayoutVersion、items[{loanId,slotId,labelText}]；同一 loan 和 slot 各出现一次；labelText 为展签内容；明确提交完整列表 |
| LoanCreateDTO | exhibitionId、exhibitId、entryDate、returnDueDate、note?；日期须与展览约定一致，表示提供者确认借期；不接受 ownerId/actorId/status |
| DecisionDTO | expectedVersion、decision=APPROVE/REJECT、reason；拒绝必填理由 |
| ActionDTO | expectedVersion、reason；用于取消、安装、退展等；现场事实的发生时间由服务器记录，不允许伪造操作者 |
| ReceiveDTO | expectedVersion、conditionStatus、conditionNote、attachmentIds；接收人是当前 C/S，交出人是该实物提供者；绑定附件后形成交接记录。正常接收要求 NORMAL；发现损伤不直接按正常收件，处理说明见第 4 节 |
| RemovalDTO | expectedVersion、mode=REPOSITION/TEARDOWN、reason；原展位由服务端读实际安装字段，不接受客户端改写历史位置 |
| WithdrawDTO | expectedVersion、reason、removalNote?；仅开展前提前退展；若仍安装须同事务生成真实撤下记录，不允许只改状态 |
| ReturnHandoverDTO | expectedVersion、conditionStatus、conditionNote、attachmentIds；只能在实际撤下后登记；登记物况应与已确认的异常处置结论一致；登记不等于物主已确认 |
| ReturnConfirmDTO | expectedVersion、handoverId、remark；仅物主确认该借展待确认 RETURN 交接，不能确认其他单据交接 |
| CustodyTransferDTO | expectedVersion、toUserId、reason；目标必须是本展览有效的现场处理人（负责策展人或已分配 STAFF）；原保管人由服务端读取 |
| IncidentCreateDTO | expectedVersion（借展版本）、type、description、attachmentIds；当前借展已经接收且无未关闭异常 |
| IncidentRecordDTO | expectedVersion（异常版本）、action=NOTE/ASSIGN/SUBMIT_REVIEW、content、attachmentIds、assignedTo?、resolution?、resultCondition?；NOTE 不改状态；ASSIGN 派单/认领并开始 PROCESSING；SUBMIT_REVIEW必须给resolution与resultCondition，分别存incident.resolution_mode/resolution_condition，此时不改实物物况；RESTORE必须拟定NORMAL |
| IncidentReviewDTO | expectedVersion（异常版本）、expectedLoanVersion、accepted、remark；服务端按待复核结论和借展挂起来源计算目标状态，不接受客户端自选任意目标 |

DTO 未列的持久化细节由服务端确定。物况 `NORMAL/MAINTENANCE/RETIRED` 与 loan 状态分开；文件用途沿数据库的 `ARTWORK_PROMO/EXHIBITION_COVER/HANDOVER/INCIDENT/LOAN_NOTE`。

### 2.2 核心返回模型

| VO | 内容 |
|---|---|
| LoginVO / CurrentUserVO | accessToken、expiresAt、tokenType、UserSummary；普通用户信息只有 id/displayName/role/enabled 等需要字段；任何 VO 不含 passwordHash |
| PublicExhibitionVO | 展览主题、公开场地地址、开展/闭展日期、介绍、已授权宣传图和作品公开信息；不含申请名单、用户联系方式、loanId、交接照片或异常证据 |
| ArtworkVO / ExhibitVO | 作品资料；实体编号、尺寸、物况、可用性、版本；当前保管信息仅按读取关系返回 |
| ExhibitionVO | 负责策展人、约定日期、状态、成员摘要、version/layoutVersion；提供者只获得申请所需基础信息及自己的关联，不返回他人借展明细 |
| LoanListVO / LoanDetailVO | 单据、展览、作品、实体、提供者摘要、状态、版本、物况、保管与安装事实；列表联查返回，不逐行 N+1 |
| LayoutVO | layoutVersion、场地/展位坐标及限制、items[{loanId,slotId,labelText,loanStatus,isInstalled}]；他展占用只反馈 unavailable，不泄露无权查看的单据 |
| ReadinessVO | ready、issues[{code,loanId?,slotId?,message,actionHint}]、checkedAt；只是一时检查结果，开展时必须重新检查 |
| HandoverVO / IncidentVO / TimelineVO | 交接/确认、异常及处理记录、状态前后及操作者；IncidentVO带resolution/resultCondition供物主核对拟定处置；附件只给受控 metadata/content 路径 |
| MutationVO | id、status?、version、layoutVersion?、affectedCount?；业务需要时返回更新后的详情 VO |
| FileVO | id、originalName（净化）、mediaType、size、purpose、bindingState；不返回物理磁盘路径或未授权直链 |
| HealthVO | status=UP/DOWN；执行轻量数据库连通检查，成功HTTP200、不可用503；不返回数据库路径、账户或异常堆栈 |

## 3. 接口目录

以下每行均是**待实现**。`Page<T>` 为 PageVO；无参数记“—”。受保护接口默认遵守 1.2 权限和 1.3 公共错误；表中错误为额外业务冲突。括号中的版本字段均为请求必须字段，不能省略后覆盖他人更新。

### 3.1 认证与公开浏览（7 个）

| 编号 | Method / Path | 权限与范围 | 输入 | 返回 | 前提与业务错误 |
|---|---|---|---|---|---|
| A01 | GET `/api/health` | V | — | `Result<HealthVO>` | 轻量数据库连通检查；可用HTTP200，不可用503 SERVICE_UNAVAILABLE；不泄露配置 |
| A02 | POST `/api/auth/register` | V | RegisterDTO | CurrentUserVO | 用户名唯一；DUPLICATE_SUBMISSION；role 等升权字段 VALIDATION_ERROR |
| A03 | POST `/api/auth/login` | V | LoginDTO | LoginVO | 账号启用且 BCrypt 验证成功；INVALID_CREDENTIALS |
| A04 | GET `/api/auth/me` | 已认证 | — | CurrentUserVO | 查询当前有效身份，不接收 userId |
| A05 | GET `/api/public/exhibitions` | V | page/pageSize、keyword、openingFrom?/openingTo? | `Page<PublicExhibitionVO>` | 仅已发布且允许公开的展览；草稿不进入结果 |
| A06 | GET `/api/public/exhibitions/{id}` | V | id | PublicExhibitionVO | 非草稿、非取消且当前允许公开；否则 NOT_FOUND |
| A07 | GET `/api/public/media/{id}` | V | id | 图片流 | 封面须绑定可见展览；作品宣传图须授权/启用，且被可见展览的已批准或后续有效/历史借展引用，排除未批准/拒绝/取消单据；其他一律 NOT_FOUND |

### 3.2 用户管理与工作人员候选（3 个）

| 编号 | Method / Path | 权限与范围 | 输入 | 返回 | 前提与业务错误 |
|---|---|---|---|---|---|
| A08 | GET `/api/users` | A | 分页、keyword、role、enabled | `Page<UserSummary>` | 无密码哈希；不能作为普通账号查所有用户的入口 |
| A09 | PATCH `/api/users/{id}` | A | UserUpdateDTO | UserSummary | 最后可用管理员、未结业务/保管责任守卫；BUSINESS_GUARD_FAILED、VERSION_CONFLICT |
| A10 | GET `/api/staff-candidates` | CURATOR / A | keyword、分页 | `Page<StaffCandidateVO>` | 仅启用 STAFF 的 id/displayName，不暴露手机号、登录账号等不必要信息 |

### 3.3 作品与实体展品（9 个）

| 编号 | Method / Path | 权限与范围 | 输入 | 返回 | 前提与业务错误 |
|---|---|---|---|---|---|
| A11 | GET `/api/artworks` | P 自有；C/S 相关借展；A 审计 | 分页、keyword、enabled | `Page<ArtworkVO>` | 归属先过滤；不允许任意 ownerId 扩大范围 |
| A12 | POST `/api/artworks` | P | ArtworkCreateDTO | ArtworkVO | 作品归属当前用户，宣传文件绑定有效；FILE_BINDING_CONFLICT |
| A13 | GET `/api/artworks/{id}` | 同 A11 | id | ArtworkVO | 不可见 NOT_FOUND |
| A14 | PATCH `/api/artworks/{id}` | P 自有；A 仅管理停用/撤销公开 | ArtworkUpdateDTO | ArtworkVO | 主体身份不可改；有有效业务的停用/尺寸关联风险被拒绝，管理撤销公开不抹除流转历史；BUSINESS_GUARD_FAILED |
| A15 | GET `/api/exhibits` | P 自有；C/S 相关借展；A | 分页、artworkId、conditionStatus、freeFrom?/freeTo? | `Page<ExhibitVO>` | 查询期顺序有效；可用性兼顾日期占用与实际保管 |
| A16 | POST `/api/exhibits` | P | ExhibitCreateDTO | ExhibitVO | artwork 属于本人；code 唯一；DUPLICATE_SUBMISSION |
| A17 | GET `/api/exhibits/{id}` | 同 A15 | id | ExhibitVO | 不可见 NOT_FOUND |
| A18 | PATCH `/api/exhibits/{id}` | P 自有；A 仅停用管理 | ExhibitUpdateDTO | ExhibitVO | 有借展历史的编号/所有者不可改；有效占用期关键尺寸不可改；BUSINESS_GUARD_FAILED |
| A19 | POST `/api/exhibits/{id}/condition-records` | P 自有且实物已在本人保管 | ConditionRecordDTO | ExhibitVO | currentLoanId为空，无未结已批准借展及其当前/未来占用；已归还单据保留的当日/历史行不阻止维护；BUSINESS_GUARD_FAILED；EXHIBIT物况日志同步保存 |

### 3.4 场地与固定展位（7 个）

| 编号 | Method / Path | 权限与范围 | 输入 | 返回 | 前提与业务错误 |
|---|---|---|---|---|---|
| A20 | GET `/api/venues` | CURATOR/A 可用配置；STAFF 仅分配场地 | 分页、keyword、enabled | `Page<VenueVO>` | 提供者通过展览查看地址，无需获得全部场地配置 |
| A21 | POST `/api/venues` | A | VenueDTO | VenueVO | 名称/地址有效 |
| A22 | GET `/api/venues/{id}` | 同 A20 | id | VenueVO | 不可见 NOT_FOUND |
| A23 | PATCH `/api/venues/{id}` | A | VenueDTO+expectedVersion | VenueVO | 影响已批准业务的停用/配置改动拒绝；BUSINESS_GUARD_FAILED |
| A24 | GET `/api/venues/{id}/slots` | 同 A20 | fromDate?/toDate?、exhibitionId? | SlotVO[] | 日期占用返回 available 及本展关联；不返回其他私有借展；最多按本场地展位集合获取 |
| A25 | POST `/api/venues/{id}/slots` | A | SlotDTO | SlotVO | 场地存在；同场地 code 唯一；DUPLICATE_SUBMISSION |
| A26 | PATCH `/api/slots/{id}` | A | SlotDTO+expectedVersion | SlotVO | 有实际安装或有效占用时不能缩小尺寸/改方式/停用；BUSINESS_GUARD_FAILED |

### 3.5 展览、成员、检查与布局（9 个）

| 编号 | Method / Path | 权限与范围 | 输入 | 返回 | 前提与业务错误 |
|---|---|---|---|---|---|
| A27 | GET `/api/exhibitions` | C 自己；S 分配；P 可征集/自己相关；A | 分页、keyword、status、openingFrom?/openingTo? | `Page<ExhibitionVO>` | 每角色返回裁剪后的字段，P 不获得其他申请人资料 |
| A28 | POST `/api/exhibitions` | CURATOR | ExhibitionDTO | ExhibitionVO | DRAFT，创建者即负责策展人；场地启用、日期合法 |
| A29 | GET `/api/exhibitions/{id}` | 同 A27 | id | ExhibitionVO | P 仅申请所需基础约定/自己的关联，私有成员与完整借展清单不返回 |
| A30 | PATCH `/api/exhibitions/{id}` | C(E) | ExhibitionDTO+expectedVersion | ExhibitionVO | DRAFT/COLLECTING；收到任何申请后场地和日期锁定；BUSINESS_GUARD_FAILED |
| A31 | PUT `/api/exhibitions/{id}/members` | C(E) | MembersDTO | ExhibitionVO | 成员均启用 STAFF；有保管责任的移除拒绝；BUSINESS_GUARD_FAILED |
| A32 | POST `/api/exhibitions/{id}/transitions` | C(E) | TransitionDTO | MutationVO | 仅第 4 节动作与守卫；STATE_CONFLICT、BUSINESS_GUARD_FAILED、RESOURCE_CONFLICT |
| A33 | GET `/api/exhibitions/{id}/readiness` | C(E)/S(E)/A | id | ReadinessVO | 从真实当前数据计算，无状态写入；P 不读取他人单据缺项 |
| A34 | GET `/api/exhibitions/{id}/layout` | C(E)/S(E)/A | id | LayoutVO | 草图坐标和当前分配；提供者可在自己的 loan 中看到本人展位信息 |
| A35 | PUT `/api/exhibitions/{id}/layout` | C(E) | LayoutSaveDTO | LayoutVO | COLLECTING；APPROVED/RECEIVED 可分配移动；INSTALLED 只能原位保留；尺寸/方式/档期校验；VERSION_CONFLICT、RESOURCE_CONFLICT、BUSINESS_GUARD_FAILED |

### 3.6 借展、实际交接与时间线（13 个）

| 编号 | Method / Path | 权限与范围 | 输入 | 返回 | 前提与业务错误 |
|---|---|---|---|---|---|
| A36 | GET `/api/loans` | 按 R(L) 过滤 | 分页、exhibitionId、status、keyword、entryFrom?/entryTo?、overdue? | `Page<LoanListVO>` | 多条件分页 JOIN，统计 total 与列表使用同一权限条件 |
| A37 | POST `/api/loans` | P 自有实体 | LoanCreateDTO | LoanDetailVO | 展览 COLLECTING、物况可借、同意借期、唯一展览+实体；DUPLICATE_SUBMISSION、BUSINESS_GUARD_FAILED |
| A38 | GET `/api/loans/{id}` | R(L) | id | LoanDetailVO | 当前状态、安装/保管、交接及异常摘要；不可见 NOT_FOUND |
| A39 | POST `/api/loans/{id}/decisions` | C(E) | DecisionDTO | LoanDetailVO | SUBMITTED→APPROVED/REJECTED；批准原子占用自然日并记录；RESOURCE_CONFLICT、STATE_CONFLICT |
| A40 | POST `/api/loans/{id}/cancellations` | SUBMITTED 仅物主；APPROVED 物主/C(E) | ActionDTO | LoanDetailVO | 尚未实际接收；撤回/取消原因必填，释放占用和布局；STATE_CONFLICT |
| A41 | POST `/api/loans/{id}/receipts` | C(E)/S(E) | ReceiveDTO | LoanDetailVO | APPROVED，在约定入场区间且无其他实际保管；原子接收、保管锁、交接、日志；RESOURCE_CONFLICT |
| A42 | POST `/api/loans/{id}/installations` | C(E)/S(E) | ActionDTO | LoanDetailVO | RECEIVED、展览 COLLECTING、合法布局且实物正常；记录真实 INSTALL，更新安装事实；BUSINESS_GUARD_FAILED |
| A43 | POST `/api/loans/{id}/removals` | C(E)/S(E) | RemovalDTO | LoanDetailVO | 必须确实已安装；REPOSITION 仅 INSTALLED+COLLECTING，改 RECEIVED；TEARDOWN 仅 RETURN_PENDING/EXCEPTION，保留借展状态；记录 REMOVE 与原位事实，释放未来展位占用 |
| A44 | POST `/api/loans/{id}/withdrawals` | C(E) | WithdrawDTO | LoanDetailVO | RECEIVED/INSTALLED 且开展前；若已安装，确认撤下并同事务记录，然后转 RETURN_PENDING；不直接归还；STATE_CONFLICT |
| A45 | POST `/api/loans/{id}/return-handovers` | C(E)/S(E) | ReturnHandoverDTO | HandoverVO | RETURN_PENDING、无未结异常且未安装；新建未确认 RETURN 交接，loan 仍待归还；重复登记冲突 |
| A46 | POST `/api/loans/{id}/return-confirmations` | P 为该物主 | ReturnConfirmDTO | LoanDetailVO | RETURN_PENDING；handover 属于本单且未确认；无异常/安装；确认后 RETURNED、恢复保管、释放剩余实体占用；BUSINESS_GUARD_FAILED |
| A47 | POST `/api/loans/{id}/custody-transfers` | C(E)，或当前保管的 S(E) | CustodyTransferDTO | LoanDetailVO | 已接收未归还，目标在本展有效；记录 CUSTODY_TRANSFER 和前后责任人；不改变借展状态；BUSINESS_GUARD_FAILED |
| A48 | GET `/api/loans/{id}/timeline` | R(L) | page/pageSize | `Page<TimelineVO>` | 按发生时间与稳定 ID 展示审批、状态、处理、交接与异常，不丢失历史 |

### 3.7 异常处理（5 个）

| 编号 | Method / Path | 权限与范围 | 输入 | 返回 | 前提与业务错误 |
|---|---|---|---|---|---|
| A49 | GET `/api/incidents` | 按相关借展 R(L) | 分页、exhibitionId、status、type | `Page<IncidentVO>` | 归属过滤；管理员审计只读 |
| A50 | POST `/api/loans/{id}/incidents` | C(E)/S(E) | IncidentCreateDTO | IncidentVO | RECEIVED/INSTALLED/ON_DISPLAY/RETURN_PENDING；唯一未关闭异常；保存来源状态、挂起借展并记日志；STATE_CONFLICT、DUPLICATE_SUBMISSION |
| A51 | GET `/api/incidents/{id}` | 对应 R(L) | id | IncidentVO | 返回处理和复核历史及受控附件，不可见 NOT_FOUND |
| A52 | POST `/api/incidents/{id}/records` | C(E)/S(E)；物主仅 NOTE | IncidentRecordDTO | IncidentVO | OPEN 经 ASSIGN→PROCESSING；C 可派给本展有效C/S，S只能认领自己；PROCESSING提交复核时保存结构化拟定物况，不先改实物；NOTE不绕过状态；CLOSED不再追加 |
| A53 | POST `/api/incidents/{id}/reviews` | P 为相关实物物主 | IncidentReviewDTO | IncidentVO+LoanSummary | WAITING_REVIEW；退回→PROCESSING；认可时同事务应用resolutionCondition、关闭异常并按第4节恢复/待归还；非法恢复 BUSINESS_GUARD_FAILED |

### 3.8 文件与统计（5 个）

| 编号 | Method / Path | 权限与范围 | 输入 | 返回 | 前提与业务错误 |
|---|---|---|---|---|---|
| A54 | POST `/api/files` | 已认证且对应业务用途允许 | multipart file、intendedPurpose | FileVO | 暂存 purpose=UNBOUND，仅上传者可见；intendedPurpose仅前置检查，不构成绑定授权；首版 JPEG/PNG/WebP，单图≤10 MiB；按实际内容验证，禁止路径穿越 |
| A55 | GET `/api/files/{id}` | UNBOUND 上传者；BOUND 按父对象读取关系 | id | FileVO | 不通过“知道 ID”获得访问权；父归属变化立即影响读取 |
| A56 | GET `/api/files/{id}/content` | 同 A55 | id | 文件流 | 私有目录不挂到公开静态目录；服务端授权后读取；不暴露磁盘路径 |
| A57 | GET `/api/statistics/loan-states` | 按当前 P/C/S/A 业务范围 | exhibitionId?、entryFrom?/entryTo? | LoanStateStatsVO | 按借展 entryDate 过滤后分组当前 status；缺少的状态补零；不得跨账号汇总泄露 |
| A58 | GET `/api/statistics/operations` | 同 A57 | exhibitionId?、entryFrom?/entryTo? | OperationsStatsVO | 同一借展集合的 total/received/returned/overdue/openIncidents；多张处理记录不得重复计借展 |

第二周交付含认证及公开查询 7 项、用户 3 项、作品实物 9 项、场地展位 7 项、展览布局 9 项、借展流转 13 项、异常 5 项、文件及统计 5 项，共 58 项。此后增加账号调整历史 1 项和策展助手 6 项。

## 4. 关键状态与事务契约

### 4.1 展览动作 A32

| action | 允许来源 → 目标 | 必须在事务中检查/处理 |
|---|---|---|
| PUBLISH | DRAFT → COLLECTING | 主题、场地、日期、合法封面；设置 isPublic=true，写发布日志，才可进入公开征集列表 |
| MARK_READY | COLLECTING → READY | 至少一个参展单据；所有有效参展借展 INSTALLED，展签完整、物况正常、占用合规、无未结异常/待处理申请/提前退展未归还 |
| REOPEN | READY → COLLECTING | 尚未开展；原因必填，之后才允许重新布展 |
| START | READY → ON_DISPLAY | 开展日期有效；重新执行全部准备检查；相关借展 INSTALLED→ON_DISPLAY，每单写日志，任一冲突全部回滚 |
| START_DISMANTLING | ON_DISPLAY → DISMANTLING；已接收后的 COLLECTING/READY → DISMANTLING | 结束/提前终止原因；正常已接收单据转 RETURN_PENDING，EXCEPTION 保留；未接收申请/批准按对应取消处理并记日志；不谎称实物已撤下 |
| END | DISMANTLING → ENDED | 每件实际安装展品都已有匹配撤下事实，异常中的实物同样检查；结束不自动归还，不删除未结异常 |
| CANCEL | DRAFT/COLLECTING → CANCELLED | 从未实际接收实物；有关 SUBMITTED/APPROVED 单据同事务取消并释放资源，isPublic=false；有已接收历史时走撤展/归还 |

批量取消、开展、撤展与借展独立操作共用固定锁顺序和状态版本规则，见数据库设计；不是 Controller 中逐条调用自动提交的循环。

### 4.2 安装、拆下与自然日占用

`loan.status=RETURN_PENDING` 不意味着已撤下。A43 或 A44 必须形成 REMOVE 记录并更新 `isInstalled/installedSlotId`。已经实际使用的当天展位和实体仍按整日占用，提前完成只释放未来日期；未实际使用的方案/接收前取消可按设计释放未使用占用。具体保留、释放字段与数据库设计一致，不能把唯一性删除当作抹除历史。

布局以场地固定展位为范围，位置图是示意；显示日期覆盖入场至计划归还，包含布撤展余量。异常中的实体仍被实际保管，不能仅因计划归还日已过就接收给下一场。

### 4.3 归还与异常复核

- A45 登记出场照片和状况后仍待物主确认；A46 才能归还结单。缺少 RETURN 交接、存在异常或仍安装均拒绝。
- 正常接收 A41 要求当前物况和现场记录均为 NORMAL；若入场即发现损伤，首版拒绝正常接收，由策展人与物主记录原因后在接收前取消/维护。已完成接收后发现的问题走 A50，不用伪造正常物况跳过异常流程。
- 归还确认与异常登记竞争时使用同一借展锁/版本；不能同时“已归还”又生成未结异常。
- A52 SUBMIT_REVIEW 将拟定的 resolution/resultCondition 保存到 incident.resolution_mode/resolution_condition，拟定方案与物况均非空；RESTORE只能拟定NORMAL，RETURN可以拟定NORMAL/MAINTENANCE/RETIRED。此时保持原实物物况；提出方案不等于物主已经认可。处理记录保存该次拟定方案与物况的不可覆盖摘要供审计，实际决策读取结构化字段，不解析自由文本。
- A53 认可时，在同一事务检查并应用 resolution_condition，写 EXHIBIT 物况变更日志、关闭异常并流转借展。若物况未实际改变，不伪造同状态日志。退回只变异常为PROCESSING，保留提案与处理历史，下一次提交复核才更新当前提案。
- 认可 `resolution=RESTORE` 只能恢复 `suspendedFromStatus`，重新校验拟定物况、展位、尺寸、占用与**当前**安装事实。来源INSTALLED/ON_DISPLAY要求当前isInstalled=true；若当前已拆下则转RETURN_PENDING，不能假装重新安装。来源RECEIVED可在阶段允许且未安装时恢复RECEIVED；不能因lastRemovedAt历史非空就禁止。展览已撤展/结束时统一转待归还。
- 认可 `resolution=RETURN` 将拟定物况应用后转待归还，MAINTENANCE/RETIRED仍不可重新借展；异常结单不等于实物修好。实际归还后修复另走 A19，历史占用行只保留排期和审计事实，不永久锁死维护入口。
- 开放异常期间需要拆下实物，使用 A43 TEARDOWN 保留 EXCEPTION；负责人记录处理，物主认可后再进入 RETURN_PENDING。提供者的 NOTE 只补充事实，不允许自行跳过现场处置或修改状态。

### 4.4 文件绑定与公开授权

A54 只上传临时文件，不接受客户端直接指定任意 loanId/磁盘路径作为授权。业务 DTO 提交 attachmentIds 时，在同一业务事务中校验上传者、用途、归属与绑定状态，绑定到该业务。上传可重复产生临时文件，但不得重复产生审批、交接或异常记录；本地未绑定上传保留供重试，超期清理策略在部署阶段配置；已绑定证据保留。

公开访问 A07 必须每次检查实际引用与作品公开授权。展示宣传授权撤销后公开内容和媒体一起停止返回；私有交接图片不能因文件扩展名是 jpg 就进入公开路由。错误返回不暴露服务器路径，文件响应使用正确 Content-Type 和 `X-Content-Type-Options: nosniff`。

## 5. 实现与同步顺序

1. 先实现 A01—A04、Result/异常、当前身份和角色规则；形成最初 Knife4j 与认证集合。
2. 实现主数据、展览、成员和文件权限；先做归属过滤，再扩展查询。
3. 按借展主流程实现 A37—A46 与 A32，事务和占用约束同时落地。
4. 完成异常、布局、准备检查、统计和对照测试；前端按本契约联调。
5. Controller 的路径、DTO 字段、返回 VO 或规则变化时，同步本文件、Knife4j 和 `../api-test/test-plan.md`；不能只改页面按钮。

A29 返回展览和权限内成员 ID；A38 保留原字段并增加 handovers、incidents、photos；A45 返回 handoverId；A24 返回展位与所选区间的 available。创建业务对象返回 200 和实际对象，公开注册返回 201。

## 新增账号调整历史接口

`GET /api/users/{id}/permission-audits`，仅 ADMIN 可用。参数为 `page`（默认 1）和 `pageSize`（默认 10，最大 100）。响应为分页 `UserAuditView`，含目标用户、操作者姓名、调整前后角色与启用状态、原因、时间。非管理员返回 403，目标不存在返回 404，非法分页返回 400。账号 PATCH 成功后可立即查询本次记录。

所有响应附 `X-Correlation-Id`，系统错误可以据此关联服务日志。参数校验响应 `data` 提供字段与错误原因；日志保留异常类型、调用栈和 SQLState，不输出异常消息中的密码、Token 或 SQL 参数。展览列表与详情新增 `coverUrl`，仅指向授权公开且当前可见的封面；详情同时提供 `venueName` 和授权范围内的现场成员姓名。

## 2026-11-09 作品来源字段

`POST /api/artworks`、`PATCH /api/artworks/{id}` 新增可选 `sourceUrl` 与 `sourceCredit`，各最多 500 字符。sourceUrl 只接受 HTTPS 链接或空值；未知类别拒绝，新增 PAINTING 绘画类别。修改请求省略来源字段时保留现值，明确传空字符串可清空。作品管理 VO 与已授权公开作品 VO 返回两个字段。所有权和管理员仅可停用/撤销公开的规则保持不变；管理员不可改写来源。来源、许可、原图与实例见[资料清单](../real-artwork-sources.md)，契约已导出到 `openapi-current.json`。

## 小一策展助理（2026-11-09）

新增 6 个 JWT/CURATOR 接口，完整契约与错误码见[策展助理设计](../curator-assistant.md)。该阶段 OpenAPI 导出为 66 个操作。请求样例见 `../api-test/assistant.postman_collection.json`。

## 小一对话与工具调用（2026-12-17）

| 方法和路径 | 可用身份 | 响应范围 |
|---|---|---|
| POST /api/public/agent/ask | 游客 | 已公开的展览、作品、操作指南。附带令牌也按游客处理 |
| POST /api/agent/ask | 四类已登录账号 | 按当前账号的角色和业务归属查询进度与统计 |

正文由 AgentQuestion 接收。question 必填，最多 500 字。trail 最多带上当前分支最近 4 问，visibleTitles 最多带上 10 个公开标题。exhibitionId 和 loanId 为可选正整数，仅用于定位。localOnly 为 true 时跳过模型。身份取自服务端，未知字段和非法参数返回 400，业务接口缺少有效令牌时返回 401。

成功响应为 Result 包裹的 AgentReply。mode 标记 agent 或 local，steps 列出实际工具与结果卡片数量，cards 使用后端查到的标题、日期和编号。未授权单据与不存在的单据均返回无匹配记录。详见[实现说明](../小一Agent.md)和[测试集合](../api-test/20261217/agent.postman_collection.json)。
