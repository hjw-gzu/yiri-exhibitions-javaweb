# 第二周课程方法与代码入口

本项目沿用用户指定的 JavaWeb 教学设计与教学资料。24 节对应关系和第一周学习记录可在项目总计划与课程映射中查阅。[课程网站](https://my-xr.github.io/javaweb/index.html)

| 课程方法 | 第二周落点 | 可复述的问题 |
|---|---|---|
| HTTP、REST、路径/请求体/头部、参数校验 | 明确方法和路径，DTO 使用 @Valid，业务命令使用 X-Request-Id。控制器返回 Result 并保持有意义的 HTTP 状态 | 为什么重复或过期的业务操作返回 409？ [业务控制器](../backend/src/main/java/cn/yiricezhan/controller/WorkflowController.java) |
| Mapper、参数绑定、多条件分页 | 授权范围进入查询条件。条件值用 MyBatis 参数绑定，选取 VO 所需字段，数据列表与总数按同一范围计算 | 为什么知道另一个用户的单号也不能查到它？ [主数据 Mapper](../backend/src/main/java/cn/yiricezhan/mapper/StudioMapper.java) |
| Controller / Service / Mapper、Entity / DTO / VO | 控制器处理输入，Service 管守卫和事务，Mapper 管 SQL。第一周的用户 Entity/MyBatis-Plus 与本周的业务查询投影共同使用 | 谁能确认归还？为什么界面隐藏按钮后，服务仍需检查？ [借展服务](../backend/src/main/java/cn/yiricezhan/service/LoanService.java) |
| Spring 事务、MySQL 外键及唯一约束 | 在同一事务内锁展览、单据与实物，更新占用、保管和状态日志。自然日唯一约束排他，版本号拒绝过期提交 | 已批准但占用写入失败时，为什么审批不会残留？ [规则与占用](../backend/src/main/java/cn/yiricezhan/service/WorkflowRules.java) |
| 多表业务、异常与日志 | 每次真实状态变化写入 actor、前后状态、发生时间和备注。异常单的拟定处置与物主认可分开 | 展品需要维护时，物主确认的究竟是什么？ [异常服务](../backend/src/main/java/cn/yiricezhan/service/IncidentService.java) |
| 复杂查询与统计 | 借展列表做 JOIN，工作台按用户可见范围分组。时间线合并状态、操作、异常、交接记录并稳定分页 | “已归还”和“曾接收”能否相加？ [统计与查询 Mapper](../backend/src/main/resources/mapper/CatalogMapper.xml) |
| 文件接收与受控资源 | MultipartFile 接收，解码图片、验证尺寸与内容，数据库记录摘要。私有内容通过带身份的接口读取 | 扩展名为何不足以判断是一张图片？ [上传服务](../backend/src/main/java/cn/yiricezhan/service/UploadService.java) |
| 前后端分离、构建与联调 | Vue 使用同域 /api，前端表单随角色与状态变化，后端再次校验。Maven 打包、Knife4j/OpenAPI、Postman 集合与 Newman 实测 | 表单显示成功后，如何在数据库和时间线上找到对应操作？ [协作台](../frontend/src/views/Studio.vue) |

图片内容验证使用 JDK ImageIO。WebP 通过 TwelveMonkeys 的 ImageIO 读取插件解码。这是被 Maven 打入 JAR 的图片解码依赖，页面使用本地素材和本应用接口。[插件官方说明](https://github.com/haraldk/TwelveMonkeys)

建议本人选一张借展单，在详情、时间线和接口文档中找到同一个对象，再把一次 409 的原因写进自己的复盘记录。
