# 一日策展 数据库设计

更新日期：2026-11-17。当前源码共有 **18 张表**。schema.sql 与 seed.sql 在全新 MySQL 8 数据库一次执行成功，初始业务数据共 2363 行，17 张主要业务及审计表每表至少 10 条；辅助表 assistant_draft 初始为空，仅记录真实发起的助理请求；data.sql 与 seed.sql 一致。当前验证器已补入权限审计表并检查所有表的分类，34 项一致性检查通过，详见[本轮隔离验证](api-test/backend-fix-20261117.json)。

已有 v1.0.3 数据库按顺序执行尚未执行的 `database/migrations/V104__user_permission_audit.sql`、`V105__artwork_sources.sql`，不要再次运行完整种子。新增案例的可选导入见[来源与升级说明](real-artwork-sources.md)。首周 16 表的约束检查保留在历史测试记录中。

## 1. 通用约定

| 项目 | 约定 |
|---|---|
| 数据库 | MySQL 8.0.16 及以上的 MySQL 8，InnoDB；本机实际验证版本 8.0.45 |
| 字符集 | `utf8mb4`，普通文案采用 `utf8mb4_0900_ai_ci`；状态、编号、存储键使用 ASCII 二进制排序规则 |
| 主键 | `BIGINT UNSIGNED AUTO_INCREMENT`；应用只使用 Java Long 可表达的非负范围，JSON 中 ID 输出字符串，避免前端数值精度损失 |
| 账号 | `username` 按不区分大小写的唯一索引约束；服务层去除首尾空白、校验允许字符，不允许通过大小写注册近似重复账号 |
| 时间 | 业务日期为 `DATE`，含开始日和结束日；操作时间为 `DATETIME(3)`，约定北京时间，应用与 JDBC 配置一致 |
| 尺寸与位置 | 整数毫米；宽高必须大于零，位置是场地平面示意的非负坐标；不支持旋转展品 |
| 版本 | `version` 用于状态/数据条件更新；`exhibition.layout_version` 专门用于完整布局方案更新 |
| 外键 | 使用真实外键；不级联删除历史，不关闭外键校验；主数据有业务引用时只允许符合规则的停用 |
| 创建与更新 | 主数据保留 `created_at/updated_at`；历史处理/日志记录按追加方式保存，不覆盖原操作 |
| 敏感信息 | 用户表仅保存 BCrypt 哈希；无明文口令、JWT 或数据库/服务器密钥字段 |
| 生成列 | 以活跃资源 ID 或 NULL 构造唯一索引；Entity 中声明不可插入/更新这些生成列，由数据库计算 |

MySQL 8.0.16 起才实际执行本脚本使用的 CHECK 约束；在更早版本上不能仅凭脚本被解析就认定约束生效。[MySQL CHECK 官方说明](https://dev.mysql.com/doc/refman/8.0/en/create-table-check-constraints.html)

## 2. 关系总图

[可编辑物理 E-R 模型](一日策展数据库与业务模型.drawio)使用 diagrams.net 制作。该模型以 MySQL 8.0.45 空库执行 `schema.sql` 后读取的信息模式为依据，包含 18 张实体属性图、4 张正文物理关系图和 56 条外键的逐条核对页。[建库元数据](api-test/report-schema-model-20261124.json)记录外键列、引用列、可空性及唯一键。

[SVG 概念关系图](er-diagram.svg)与下方 Mermaid 模型展示业务主线。复合外键可在可编辑模型中按约束名查找。

```mermaid
erDiagram
    sys_user ||--o{ assistant_draft : creates
    exhibition ||--o{ assistant_draft : has_drafts
    assistant_draft {
        BIGINT id PK
        BIGINT creator_id FK
        BIGINT exhibition_id FK
        CHAR request_key UK
        VARCHAR kind
        JSON context_json
        JSON content_json
        JSON accepted_json
        VARCHAR status
    }
    sys_user ||--o{ user_permission_audit : target
    sys_user ||--o{ user_permission_audit : operator
    user_permission_audit {
        BIGINT id PK
        BIGINT target_user_id FK
        BIGINT actor_id FK
        VARCHAR before_role
        TINYINT before_enabled
        VARCHAR after_role
        TINYINT after_enabled
        VARCHAR reason
        DATETIME occurred_at
    }
    sys_user ||--o{ artwork : owns
    artwork ||--o{ exhibit : has_copies
    sys_user ||--o{ exhibit : owns_and_custodies
    venue ||--o{ display_slot : contains
    venue ||--o{ exhibition : hosts
    sys_user ||--o{ exhibition : curates
    exhibition ||--o{ exhibition_member : assigns
    sys_user ||--o{ exhibition_member : joins
    exhibition ||--o{ loan_order : collects
    exhibit ||--o{ loan_order : participates
    loan_order o|--o| exhibit : current_custody
    exhibition ||--o{ layout_assignment : has_layout_history
    loan_order ||--o{ layout_assignment : placed
    display_slot ||--o{ layout_assignment : assigned
    loan_order ||--o{ resource_reservation : reserves_days
    exhibit o|--o{ resource_reservation : exhibit_days
    display_slot o|--o{ resource_reservation : slot_days
    loan_order ||--o{ handover_record : hands_over
    loan_order ||--o{ processing_record : processes
    loan_order ||--o{ incident : has_incidents
    incident ||--o{ incident_record : records_actions
    sys_user ||--o{ state_change_log : acts
    exhibition o|--o{ state_change_log : changes
    loan_order o|--o{ state_change_log : changes
    incident o|--o{ state_change_log : changes
    exhibit o|--o{ state_change_log : changes_condition
    sys_user ||--o{ attachment : uploads
    artwork o|--o{ attachment : promo_media
    exhibition o|--o{ attachment : cover_media
    loan_order o|--o{ attachment : private_media
    handover_record o|--o{ attachment : handover_evidence
    incident_record o|--o{ attachment : incident_evidence

    sys_user {
        BIGINT id PK
        VARCHAR username UK
        VARCHAR role
        TINYINT enabled
    }
    artwork {
        BIGINT id PK
        BIGINT owner_id FK
        VARCHAR title
    }
    exhibit {
        BIGINT id PK
        BIGINT artwork_id FK
        BIGINT owner_id FK
        VARCHAR code UK
        VARCHAR condition_status
        BIGINT current_loan_id FK
        BIGINT custodian_user_id FK
    }
    venue {
        BIGINT id PK
        VARCHAR name
    }
    display_slot {
        BIGINT id PK
        BIGINT venue_id FK
        VARCHAR code
        INT max_width_mm
        INT max_height_mm
    }
    exhibition {
        BIGINT id PK
        BIGINT curator_id FK
        BIGINT venue_id FK
        VARCHAR status
        INT layout_version
    }
    exhibition_member {
        BIGINT id PK
        BIGINT exhibition_id FK
        BIGINT user_id FK
    }
    loan_order {
        BIGINT id PK
        BIGINT exhibition_id FK
        BIGINT exhibit_id FK
        BIGINT provider_id FK
        VARCHAR status
        TINYINT is_installed
        BIGINT installed_slot_id FK
    }
    layout_assignment {
        BIGINT id PK
        BIGINT loan_id FK
        BIGINT slot_id FK
        INT plan_version
        DATETIME released_at
    }
    resource_reservation {
        BIGINT id PK
        BIGINT loan_id FK
        BIGINT exhibit_id FK
        BIGINT slot_id FK
        DATE reserved_date
        DATETIME released_at
    }
    handover_record {
        BIGINT id PK
        BIGINT loan_id FK
        VARCHAR kind
        BIGINT confirmed_by FK
    }
    processing_record {
        BIGINT id PK
        BIGINT loan_id FK
        VARCHAR action
        BIGINT slot_id FK
    }
    incident {
        BIGINT id PK
        BIGINT loan_id FK
        VARCHAR status
    }
    incident_record {
        BIGINT id PK
        BIGINT incident_id FK
        BIGINT loan_id FK
        VARCHAR action
    }
    state_change_log {
        BIGINT id PK
        VARCHAR object_type
        VARCHAR from_status
        VARCHAR to_status
        BIGINT actor_id FK
    }
    attachment {
        BIGINT id PK
        VARCHAR purpose
        VARCHAR storage_key UK
        BIGINT uploaded_by FK
    }
```

作品是内容，实体展品是具体打印件；同一作品不同份数分别预约。展览、借展、物况各自有状态。预约计划、实际保管和实际安装分别记录，不能用一个“可用”字段代替。

## 3. 表与字段说明

除历史表的追加规则外，通用主键、版本和时间字段按第 1 节处理。完整类型、长度、NULL、默认值和约束均写在 `schema.sql`，本节解释主要业务含义。

### 3.1 sys_user 用户

| 字段 | 类型 | 含义与约束 |
|---|---|---|
| username | VARCHAR(64) | 唯一登录名，不区分大小写 |
| password_hash | VARCHAR(60) | BCrypt 哈希；CHECK 只校验长度，必须通过 BCrypt 实际生成和验证，不能使用占位串 |
| display_name | VARCHAR(80) | 展示名，不作为登录或授权凭据 |
| role | VARCHAR(16) | PROVIDER、CURATOR、STAFF、ADMIN，单账号一个角色；公开注册固定 PROVIDER |
| enabled / version | TINYINT / INT | 启停及更新版本；停用和角色变更前检查未结责任 |

角色不是客户传入值的信任来源；身份读取后仍校验数据库中当前启用状态和角色。生产 VO 不返回密码哈希。

### 3.2 venue 场地与 3.3 display_slot 固定展位

| 表.字段 | 类型 | 含义 |
|---|---|---|
| venue.name/city/address | VARCHAR | 场地信息；同名不一定为同一场地，不强行全局唯一 |
| venue.description | VARCHAR(2000) | 介绍 |
| venue.plan_width_mm/plan_height_mm | INT | 平面示意的尺寸边界 |
| display_slot.venue_id | BIGINT FK | 所属场地 |
| display_slot.code/name | VARCHAR | 场地内编号唯一，名称用于页面展示 |
| display_slot.x_mm/y_mm | INT | 示意坐标，服务层还检查不越过所属场地边界 |
| display_slot.max_width_mm/max_height_mm | INT | 可容纳的装裱实物尺寸 |
| display_slot.display_method | VARCHAR(16) | WALL 壁挂或 EASEL 展架；首版一展位一种方式 |
| 两表 enabled/version | TINYINT/INT | 停用和乐观锁；已实际安装时不允许改变影响安全的尺寸或启用条件 |

### 3.4 artwork 作品与 3.5 exhibit 实体展品

| 表.字段 | 类型 | 含义 |
|---|---|---|
| artwork.owner_id | BIGINT FK | 资料管理者，须为提供者；author_name 是署名，不用于授权 |
| artwork.title/author_name/category | VARCHAR | 标题、作者、PHOTOGRAPHY / ILLUSTRATION / PAINTING |
| artwork.description | VARCHAR(3000) | 内容介绍 |
| artwork.source_url | VARCHAR(500) | 可选 HTTPS 来源；空字符串表示未填写，服务端校验格式和长度 |
| artwork.source_credit | VARCHAR(500) | 可选署名、原题、年代与图片许可说明 |
| exhibit.artwork_id/owner_id | BIGINT FK | 复合外键保证实物所有者与所属作品所有者一致 |
| exhibit.code | VARCHAR(48) | 唯一实物编号，同一作品多份实物编号不同 |
| exhibit.width_mm/height_mm/display_method | INT/VARCHAR | 装裱后尺寸与展示方式 |
| exhibit.condition_status/condition_note | VARCHAR | NORMAL、MAINTENANCE、RETIRED 及物况说明，与预约状态独立 |
| exhibit.current_loan_id | BIGINT 可空 FK | 当前实际保管所属借展；为空表示已回到物主，不代表未来未预约 |
| exhibit.custodian_user_id | BIGINT FK | 当前具体保管人；无当前借展时必须为 owner_id |
| 两表 enabled/version | TINYINT/INT | 业务启停与更新版本，不能以停用删除历史 |

`exhibit.current_loan_id` 与 `loan_order` 形成有意的循环关系：先建立主数据和借展表，最后添加此外键；初始化先写空 current_loan_id，再写借展并更新保管。复合外键 `(current_loan_id,id) → loan_order(id,exhibit_id)` 防止把另一件实物的借展当成当前保管单。

### 3.6 exhibition 展览与 3.7 exhibition_member 工作人员

| 表.字段 | 类型 | 含义 |
|---|---|---|
| exhibition.code/title/introduction | VARCHAR | 唯一编号、主题和介绍 |
| exhibition.curator_id/venue_id | BIGINT FK | 唯一负责策展人和合作场地，角色规则由 Service 检查 |
| exhibition.entry_date/opening_date/closing_date/return_due_date | DATE | 入场、开展、闭展、计划归还；顺序不得逆转 |
| exhibition.status | VARCHAR(20) | DRAFT、COLLECTING、READY、ON_DISPLAY、DISMANTLING、ENDED、CANCELLED |
| exhibition.is_public | TINYINT | 发布可见性；即使为 1，也按公开接口允许阶段和内容授权筛选 |
| exhibition.layout_version/version | INT | 分别用于布局更新与展览状态/其他更新 |
| exhibition_member.exhibition_id/user_id | BIGINT FK | 展览与工作人员唯一组合，保留分配记录 |
| exhibition_member.assigned_by/assigned_at/enabled | BIGINT/DATETIME/TINYINT | 分配操作者、时间和当前资格；移除先检查保管责任 |

一旦有借展申请，就锁定展览场地与日期，不悄悄改动物主已接受的借期。成员表只存工作人员；负责策展人由 curator_id 确定，不需要重复伪造一个 STAFF 成员。

### 3.8 loan_order 借展单

| 字段 | 类型 | 含义 |
|---|---|---|
| order_no | VARCHAR(48) | 唯一业务单号 |
| exhibition_id/exhibit_id/provider_id | BIGINT FK | 参与展览、实物、物主；复合外键保证 provider_id 等于实物所有者 |
| entry_date/return_due_date | DATE | 提交时约定借期快照，服务层保证与展览约定一致 |
| status | VARCHAR(20) | SUBMITTED、APPROVED、RECEIVED、INSTALLED、ON_DISPLAY、RETURN_PENDING、RETURNED；分支 REJECTED/CANCELLED/EXCEPTION |
| suspended_from_status | VARCHAR(20) 可空 | 异常前状态；仅 EXCEPTION 可非空，解决时按规则清空 |
| application_note | VARCHAR(1000) | 申请说明 |
| is_installed/installed_slot_id/installed_at | TINYINT/BIGINT/DATETIME | 当前实际安装事实，独立于业务状态；撤展开始或异常挂起不会自动清除 |
| last_removed_at | DATETIME 可空 | 最近撤下时间的查询摘要；全部安装/撤下证据在 processing_record |
| received_at/returned_at | DATETIME 可空 | 入场和物主确认归还时间 |
| version | INT | 状态条件更新；冲突时受影响行数必须为 0 并回滚 |
| active_installed_slot_id | 生成列 | 有实际安装时等于展位 ID，否则 NULL；全局唯一，阻止两个实物同时实际安装同一展位 |

`(exhibition_id,exhibit_id)` 唯一且不随状态释放：同一展览同一实物最多一张单，拒绝/取消后也不能重新提交。课程版重新征集或改期新建展览，保留旧单历史。

实际已撤下与“待归还”不是一回事。开始撤展只批量修改状态，逐件撤下时清空安装字段、写 REMOVE 处理事实；结束展览时须确认所有当前安装标记为 0。异常中实物也适用，不能跳过。

### 3.9 layout_assignment 布展分配历史

| 字段 | 类型 | 含义 |
|---|---|---|
| exhibition_id/loan_id/slot_id | BIGINT FK | 布局归属；loan/exhibition 复合外键保证属于同一展览 |
| label_text | VARCHAR(1000) | 展签文字，开展前必须完整 |
| plan_version | INT | 创建该条分配时的 layout_version；不以这个字段决定全部当前项 |
| assigned_by/assigned_at | BIGINT/DATETIME | 分配操作者和时间 |
| released_at/release_reason | DATETIME/VARCHAR 可空 | 未释放即当前方案项；调整/撤下保留旧记录和原因 |
| active_loan_id/active_slot_id | 生成列 | 当前借展只能一个分配；同一展览同一展位只能一件当前分配 |

保存完整方案时锁定展览并检查 layout_version；有变化的项释放旧行、创建新行，未变项保留。查当前布局使用 `released_at IS NULL`，不能误写为 `plan_version = 最新版本` 而漏掉未变化项目。历史图可按分配/释放时间重建；当前版本不是历史版本快照服务。

### 3.10 resource_reservation 资源日期占用

| 字段 | 类型 | 含义 |
|---|---|---|
| loan_id | BIGINT FK | 该占用来自哪张借展单 |
| resource_type/exhibit_id/slot_id | VARCHAR/BIGINT | EXHIBIT 时仅 exhibit_id 有值；SLOT 时仅 slot_id 有值，各有真实外键 |
| reserved_date | DATE | 被占用的一个自然日 |
| created_by/created_at | BIGINT/DATETIME | 预约创建事实 |
| released_at/released_by/release_reason | 可空 | 释放事实，三者同时为空或同时有值；不删除历史行 |
| active_exhibit_id/active_slot_id | 生成列 | 未释放时为实际资源 ID，释放后为 NULL |

两个唯一索引分别为 `(active_exhibit_id,reserved_date)` 和 `(active_slot_id,reserved_date)`。同一时间多个历史释放行可以保留；同一资源同一天最多一个未释放占用。MySQL 唯一索引允许多个 NULL，生成列可索引，正好用于表达此规则。[唯一索引说明](https://dev.mysql.com/doc/refman/8.0/en/create-index.html)、[生成列说明](https://dev.mysql.com/doc/refman/8.0/en/create-table-generated-columns.html)

复合外键 `(loan_id,exhibit_id)` 进一步保证 EXHIBIT 类型预约属于这张单据的实际实物；SLOT 类型预约与当前布局、场地及日期的一致性由事务内 Service 检查。

### 3.11 handover_record 交接与 3.12 processing_record 处理事实

| 表.字段 | 类型 | 含义 |
|---|---|---|
| handover_record.loan_id/kind | BIGINT/VARCHAR | RECEIVE 入场或 RETURN 归还；同单同类型唯一 |
| handover_record.from_user_id/to_user_id/recorded_by | BIGINT FK | 交出、接收、登记人；由服务层按真实操作填入 |
| handover_record.condition_status/note/happened_at | VARCHAR/DATETIME | 此次交接的物况、备注与发生时间 |
| handover_record.confirmed_by/confirmed_at | 可空 FK/DATETIME | 入场由授权接收人确认；归还由物主确认，不能仅登记出场就结单 |
| processing_record.loan_id/action/actor_id | BIGINT/VARCHAR | SUBMIT、APPROVE、REJECT、CANCEL、INSTALL、REMOVE、WITHDRAW、CUSTODY_TRANSFER、RECEIVE、RETURN_PREPARE、RETURN_CONFIRM |
| processing_record.slot_id | BIGINT 可空 FK | INSTALL/REMOVE 必填，为当时实际展位，撤下后不丢失原位置 |
| processing_record.from_user_id/to_user_id | BIGINT 可空 FK | 保管责任转交前后用户，转交动作必填且不能相同 |
| processing_record.note/request_id/happened_at | VARCHAR/DATETIME | 事实说明、操作幂等键和时间；同 actor/request 唯一 |

两种交接限制是首版范围：没有借出后再次入场的循环，异常修复或提前退展仍留在原单据处理；如后续扩展再次入场，须同时扩展状态与交接序号，不能直接删唯一键。

### 3.13 incident 异常与 3.14 incident_record 处理记录

| 表.字段 | 类型 | 含义 |
|---|---|---|
| incident.incident_no/loan_id/incident_type | VARCHAR/BIGINT | 异常编号、所属借展；DAMAGE、MISSING_PART 或 OTHER |
| incident.description/status | VARCHAR | 描述；OPEN、PROCESSING、WAITING_REVIEW、CLOSED |
| incident.reported_by/assigned_to | BIGINT FK | 登记人与获授权处理人，分配资格需动态检查 |
| incident.resolution_mode/resolution_condition/resolution_note | VARCHAR 可空 | RESTORE 修复后恢复或 RETURN 认可现状归还；拟定物况 NORMAL/MAINTENANCE/RETIRED 及处置说明 |
| incident.reviewed_by/closed_at/version | BIGINT/DATETIME/INT | 物主复核、结案和状态版本 |
| incident.active_loan_id | 生成列 | 未结时为 loan_id；唯一保证每借展最多一张未结异常 |
| incident_record.incident_id/loan_id | BIGINT 复合 FK | 保证处理记录确属该异常和借展 |
| incident_record.action/actor_id/note/request_id | VARCHAR/BIGINT | REPORT、ASSIGN、NOTE、SUBMIT_REVIEW、REVIEW_ACCEPT、REVIEW_REJECT；每次复核保留原意见 |

异常挂起时原状态保存在 loan_order，不在 incident 中创建两套可不一致的“原状态”。提交复核必须结构化保存 resolution_mode 和 resolution_condition，不能从自由文本猜测“已经修好”。WAITING_REVIEW/CLOSED 均要求两者非空；RESTORE 的目标物况必须为 NORMAL，RETURN 可认可维护中或停用状态归还。提交复核只保存拟定物况，不立即改实物；物主通过后才在同一事务应用到 exhibit.condition_status、关闭异常、更新借展及日志。复核退回保留处理历史，再报审时重新提交方案。当前展览阶段、实际安装、保管、尺寸及占用也须重新校验。

### 3.15 state_change_log 状态审计

| 字段 | 类型 | 含义 |
|---|---|---|
| object_type | VARCHAR(16) | EXHIBITION、LOAN、INCIDENT、EXHIBIT |
| exhibition_id/loan_id/incident_id/exhibit_id | 可空 BIGINT FK | 按类型只有一个对象 ID 非空，CHECK 保证类型与对象一致 |
| from_status/to_status | VARCHAR(24) | 创建时原状态可空；正式变更不能新旧状态相同 |
| actor_id/occurred_at/remark | BIGINT/DATETIME/VARCHAR | 当前认证操作者、时间和备注；与业务状态同事务写入 |

这里不用无法加真实外键的“任意 object_id”。数据库 FK 只证明对象和用户存在，具体状态集合、合法边与授权仍由 Service 校验。保管转交、照片补充等未变状态的事实写处理记录，不伪造同状态变更日志。

### 3.16 attachment 受控图片附件

| 字段 | 类型 | 含义 |
|---|---|---|
| uploaded_by | BIGINT FK | 上传者；未绑定文件只允许上传者读取/绑定 |
| purpose | VARCHAR(24) | UNBOUND、ARTWORK_PROMO、EXHIBITION_COVER、HANDOVER、INCIDENT、LOAN_NOTE |
| artwork_id/exhibition_id/loan_id | 可空 BIGINT FK | 宣传图归作品、封面归展览、私有证据归借展；CHECK 严格限制组合 |
| handover_id/incident_record_id | 可空 BIGINT 复合 FK | 交接/异常证据更细归属，与 loan_id 一致，防止跨单错绑 |
| original_name/storage_key | VARCHAR | 原显示名与随机服务器存储键；存储键唯一且不作为公开下载地址 |
| content_type/size_bytes/sha256 | VARCHAR/BIGINT/CHAR | 只允许 JPEG/PNG/WebP，单文件最大 10 MiB；还需检查实际内容，不能只信请求头 |
| public_authorized | TINYINT | 只允许宣传图/封面授权公开，默认 0；不是绕过发布条件的总开关 |
| created_at/bound_at | DATETIME | 上传和业务绑定时间 |

未绑定上传与最终业务绑定分开：上传成功并不自动公开，提交业务时检查上传者和父对象归属，事务内绑定。绑定后不任意改归属；真实损坏或归还图片不允许改为宣传图来绕过授权。未绑定孤立文件可按保留期清理，业务证据不可因普通停用而删除。

公开图片接口必须同时满足：用途允许、public_authorized=1、相关展览已发布且处于可公开阶段、作品/实物未被停用，并通过有效参展关系筛选。HANDOVER、INCIDENT、LOAN_NOTE 逐次检查物主/负责策展人/已分配工作人员，不能用静态服务器目录裸露文件。管理员仅按审计权限访问，不冒充业务确认人。

## 4. 核心索引与查询设计

| 索引或约束 | 解决的问题 |
|---|---|
| username、exhibit.code、exhibition.code、loan.order_no 唯一 | 登录名与业务编号重复 |
| loan(exhibition_id,exhibit_id) 唯一 | 同一展览同一实物重复提交，终态也保留约束 |
| loan(provider_id,status,created_at,id) | 物主多条件列表；无状态条件时可能需要排序，结合 EXPLAIN 决定是否增补索引 |
| loan(exhibition_id,status,id) | 策展工作台、开展批量检查、按状态聚合 |
| loan(return_due_date,status) | 超期和待归还查询，必须再应用当前用户可见范围 |
| reservation 活跃资源+日期唯一 | 真实数据库竞争约束，查询后再插入不再是唯一保护 |
| layout.active_loan_id、exhibition+active_slot_id 唯一 | 当前布局一件一位，同展不重复占位 |
| loan.active_installed_slot_id 唯一 | 实际现场安装排他，预约日期过期也不能覆盖未撤下实物 |
| incident.active_loan_id 唯一 | 同一借展只保留一个未结异常 |
| processing/incident_record(actor_id,request_id) 唯一 | 同类处理写入重试，不生成重复事实 |
| 状态日志对象+时间+ID | 按业务对象稳定显示时间线 |
| FK 关联索引 | JOIN 与外键检查；名称和字段以 DDL 为准，不给所有长文本盲目加索引 |

借展列表计划以 loan_order JOIN exhibition、exhibit、artwork、sys_user 一次返回 `LoanListVO`；分页总数查询复用同样权限与条件，不逐行查询作品/物主。物主按 provider_id 过滤，策展人按 exhibition.curator_id，工作人员使用启用成员关系；动态条件与排序字段使用参数绑定和白名单。

统计使用 `GROUP BY loan_order.status`、异常类型和超期条件等；用户范围先限制后聚合。`LIKE '%关键字%'` 不能宣称有效使用普通 B-tree 全文匹配索引，数据规模扩大再按实际需求优化。

## 5. 日期、事务、锁与幂等

### 5.1 日期占用与释放

- 实物批准后逐日写入 entry_date 到 return_due_date；固定展位同样保守预留这段日期，包含布展与撤展余量。两个日期都包含在内。
- 未批准申请不占用。未实际接收取消可释放本单全部实物和未实际使用的展位占用，保留 released_at/by/reason。
- 实际归还或已安装后的撤下，只释放 `reserved_date > 当日` 的剩余日期；当日及历史已使用日期保留，首版不在同一自然日安排跨展快速周转。未实际安装过的方案调整可释放全部未使用占用再重排。
- 释放布局当前项与释放日期预约不同：撤下后布局行记录 released_at，历史版本和处理事实保留；当日预约仍可能占用。提前换位至新位置时需检查新展位全借期占用，不承诺同日重复利用刚使用过的展位。
- 计划日期到期不清空 exhibit.current_loan_id，也不清空实际安装。超期未归还或未撤下时，后续实际接收/安装还受独立保管/安装约束。

每次请求限制合理借期与预约行数，避免一次无上限日期区间产生大量行；具体上限随接口契约统一，不在此虚构已实现的限制。

### 5.2 事务边界

| 事务 | 同时成功或同时回滚的内容 |
|---|---|
| 提交 | 授权/征集日期检查、借展单、SUBMIT 处理记录、初始状态日志 |
| 批准 | 复核状态/物况/超期、按日实物预约、APPROVED 条件更新、审批处理与日志 |
| 布局保存 | 展览 layout_version 比对、尺寸/场地检查、旧分配与占用释放、新分配/占用、layout_version 增加 |
| 接收 | APPROVED 校验、实物 current_loan_id 从 NULL 条件更新、保管人、入场交接、处理事实、状态日志 |
| 安装/撤下 | 实物与展位事实校验、loan 安装字段、INSTALL/REMOVE 记录、布局/未来占用处理、发生状态变化时的日志 |
| 开展/撤展 | 锁定展览及全部相关借展、重新准备检查或状态校验、批量状态传播、每条变更日志；部分失败全部回滚 |
| 异常登记/复核 | 异常单与处理、原状态挂起或合法恢复、物况更新、各对象状态日志 |
| 保管转交 | 资格检查、当前保管人条件更新、from/to 处理事实；有责任人员移除须在转交后 |
| 归还确认 | 物主授权、无安装/未结异常、归还交接确认、RETURNED、保管回物主、未来占用释放、处理与日志 |

使用 Service 的事务边界；文件已落盘不自动属于数据库事务。上传先进入受控临时区，绑定失败文件不公开并由清理策略处理；不能声称 SQL 回滚自动回滚磁盘。

### 5.3 统一锁顺序与失败策略

所有会改业务状态、布局或资源的操作遵循：展览行 → 关联 loan_order 按 ID 升序 → exhibit 按 ID 升序 → display_slot 按 ID 升序 → 预约、交接、异常、日志。批量操作先确定集合再按同一顺序加锁，不在循环中临时以不同顺序抢锁。涉及维护或停用的主数据操作也须遵守相同规则，或在存在未结业务时拒绝修改。

同一展览的开展与交接通过共同的展览锁串行；跨展竞争同一实物通过实物锁与日期唯一约束兜底。现有未归还实物的超期判断应在取得实物锁后重新读取当前保管快照；不能只使用加锁前的查询结果。不要在取得实物锁后再反向锁另一展览/借展，以免破坏统一顺序。

状态修改执行 `UPDATE ... SET status=?,version=version+1 WHERE id=? AND status=? AND version=?`，影响行数必须为 1，否则抛业务冲突回滚。SQL 唯一键冲突映射为明确资源冲突，不能将底层 SQL 原文返回前端。数据库死锁/锁超时按系统错误或可重试冲突处理；有重试时必须幂等且次数受限，不能吞掉异常后继续提交。

客户端每次用户意图生成 UUID 形式的 `X-Request-Id`，网络重试复用；服务端用“原 UUID、动作、loanId”生成固定 SHA-256 摘要，64 位十六进制写入处理表 `request_id`。批量命令对每个单据/动作派生不同记录键，保证重试仍派生相同值。唯一范围为操作者及该业务动作/单据，不宣称 UUID 在所有接口中全局唯一。重复操作按接口契约返回 409 并提示刷新确认，不将旧记录冒充一次新的成功；数据库唯一约束、合法状态和版本约束共同防重复。跨处理表的作用域由接口契约明确，不能只依赖前端禁用按钮。

## 6. 初始化与验收计划

### 6.1 执行方式和当前边界

1. 在独立开发/验收环境创建空库并明确选中它，字符集使用 utf8mb4。
2. 先执行 `database/schema.sql`；脚本不带 DROP、CREATE DATABASE、用户管理、关闭 FK 或凭据，不能直接对用户已有业务库运行。
3. 执行已交付的 `seed.sql`，随后执行 `verify-seed.sql`；每条检查的违规数预期为 0。配套图片位于 `backend/storage/demo`。
4. 第四周用全新空库重新执行相同顺序，保留命令结果、版本和数据计数。

DDL 不是可重复迁移脚本，没有 `IF NOT EXISTS` 掩盖不一致；重复运行到非空同名库应失败。MySQL DDL 不与整个脚本组成一个可整体回滚事务，若中途失败，在确认是独立验收库后重新建空库验证，不对既有项目数据执行自动清理。

### 6.2 当前种子数据

以下为新空库一次导入后的实测数量。17 张主要业务与审计表各不少于 10 条，辅助表 `assistant_draft` 初始为空。

| 表 | 行数 |
|---|---:|
| `artwork` | 50 |
| `assistant_draft` | 0 |
| `attachment` | 117 |
| `display_slot` | 130 |
| `exhibit` | 70 |
| `exhibition` | 16 |
| `exhibition_member` | 16 |
| `handover_record` | 38 |
| `incident` | 13 |
| `incident_record` | 49 |
| `layout_assignment` | 33 |
| `loan_order` | 70 |
| `processing_record` | 223 |
| `resource_reservation` | 1078 |
| `state_change_log` | 422 |
| `sys_user` | 12 |
| `user_permission_audit` | 10 |
| `venue` | 16 |

合计 2363 行。原有城市案例保留状态与异常覆盖；三十件真实馆藏作品组成六场复制展件课程案例。所有附件有本地文件，交接与异常资料仍须鉴权读取。新案例初始化到借展已批准。来源、尺寸口径与导入说明见[真实作品来源](real-artwork-sources.md)，逐文件信息见 `backend/storage/demo/manifest.json`。

### 6.3 第一周历史验收（当前结果见本页开头）

- [x] 最新 schema 在 MySQL 8.0.45 全新空库一次执行成功，文件 hash、表与约束数量已记录。
- [x] schema + seed 一次初始化成功，16 表各不少于 10 条；81 个图片路径、字节数、哈希和解码通过。
- [x] 账号重复、零尺寸、物主/预约实物错绑的数据库反例被拒绝。
- [x] 补齐实物编号/借展组合、日期顺序及其他外键/CHECK 边界验证。
- [x] 实物和展位同日预约串行冲突被拒绝；释放后可复用且旧行保留。
- [x] 两个真实并发客户端竞争同一实物日期，一成一败、活跃占用一条。
- [x] 展位双客户端并发以及完整资源释放业务规则的 Service 验证。
- [x] 实际安装展位唯一、安装状态必须具备安装事实的数据库约束生效。
- [x] 实物实际保管条件更新及日历到期后禁止绕过实际占用的接口验证。
- [x] 同单未结异常唯一；缺少结构化处置物况或错误 RESTORE 物况被数据库拒绝。
- [x] 附件错绑、异常复核物主授权及与实物/借展的服务层联动验证。
- [x] 数据库单事务先写状态/日志，再触发占用冲突，显式 ROLLBACK 后无本次残留。
- [x] Service 的自动回滚与批量开展/撤展事务验证。
- [x] 多条件分页与 JOIN 无 N+1；统计值与明细核对一致。
- [x] 角色、归属、状态前置条件在 Service/API 中通过真实测试；数据库约束测试不能替代授权测试。

结构约束见[数据库专项](api-test/database-constraint-result.md)。服务层联动、权限、分页、统计及事务分别见[HTTP 实测](api-test/final/http.json)、[身份权限](api-test/final/auth-newman.json)及[15 项日志、并发与回滚检查](api-test/final/transactions.json)。

## 账号权限审计表

`user_permission_audit` 的 `id` 为自增主键；`target_user_id` 与 `actor_id` 均以外键关联 `sys_user.id`。`before_role`、`after_role` 保存四种角色之一，`before_enabled`、`after_enabled` 保存 0/1。`reason` 为不可空的 500 字符调整原因，`occurred_at` 由数据库记录毫秒时间。CHECK 约束拒绝空原因、无实际变更和非法角色、开关值。

`idx_user_audit_target_time(target_user_id, occurred_at, id)` 支持按用户追踪历史，`idx_user_audit_actor_time(actor_id, occurred_at)` 支持按操作者核对。账号更新与审计插入位于同一个 Service 事务；审计写入失败时，角色、启停状态和版本号一起回滚。历史仅追加，接口不提供修改和删除。

## 策展助理扩展表

`assistant_draft` 的字段、外键、索引、状态、并发及采用事务见[助理设计说明](curator-assistant.md)。现有数据库追加执行一次 `V106__assistant_drafts.sql`；空库 schema 已包含该表。助理历史属于辅助执行记录，不填充虚构模型调用。
