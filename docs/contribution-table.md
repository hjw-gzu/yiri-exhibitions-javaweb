# 个人项目参与记录

软工 2401 班　黄静雯　个人项目《一日策展》

| 范围 | 参与与依据 |
|---|---|
| 选题与交付 | 黄静雯确定选题及展示重点，提供个人项目评分要求与模板，反馈报告排版和演示效果，安排仓库授权。 |
| 业务与实现 | 早期技术基线保留原有提交。作品、实物、展位、借展、损伤和签收规则分别见 StudioService、ExhibitionService、LoanService、IncidentService 与 WorkflowRules。 |
| 本次增量 | Codex 协助编写 StudioController、StudioService、StudioMapper、InventoryDesk.vue 中的删除与保护逻辑，以及 ArtworkDeletionIntegrationTest，运行自动化验证。 |
| 材料与版本 | WorkBuddy 参与此前交付核查。本次 Codex 辅助整理录屏、中文合成配音、字幕、报告、演示文稿、接口测试材料及本地版本。 |

12 月 13 日基线为 v1.2.4-final-20261213。12 月 15 日将进阶功能并入主视频，并附后端代码讲解。Codex 协助修正策展助理界面显示的模型名，并运行录制、核对模型输出与数据库结果。12 月 15 日源码标签为 v1.2.6-source-20261215，含报告、视频和 PPT 的本地课程版本为 v1.2.7-final-20261215。Git 作者记录与自动化步骤分开保留。本轮工具生成的提交使用 Codex 署名，不计入个人手工提交。

[AI 使用说明](ai-usage-statement.md) · [本轮验证](api-test/20261215/README.md) · [早期阶段记录](week1-completion-record.md)

12 月 16 日更新前端样式、交互和录制素材，替换报告中的界面截图，调整演示文稿的配色与版面。12 月 16 日版本的本地标签为 v1.2.9-final-20261216，公开源码为 v1.2.9-mist-20261216。后端与数据库未变更，本次自动化提交沿用 Codex 署名。

## 12 月 17 日策展室

黄静雯提出让首次策展的用户找到入口、看懂步骤、保留增删改查并同步答辩材料。Codex 辅助开发前端流程、修订启动脚本、运行验证和整理材料。公开分支在小一版本之上更新，提交作者为 Codex。核验依据见[源码差异清单](evidence/curation/public-source.json)和[实测目录](evidence/curation/README.md)。

## 终版交付

黄静雯确定提交版本、署名与交付范围，授权以个人项目名义提交。Codex 协助核对课程要求、测试、打包并执行本次 Git 操作。应用源码沿用 `decda56`，本次交付只更新材料与核验记录。

按 [终版标签](https://github.com/hjw-gzu/yiri-exhibitions-javaweb/tree/v1.3.0-final-20261217) 可达的 Git 作者统计，共 29 条记录。黄静雯署名 5 条（含本次交付），Codex 署名 6 条，Codex (AI assistance) 署名 18 条。合并和材料提交计入 Git 记录，单独交付材料不计入后端核心代码开发。可用 `git shortlog -s v1.3.0-final-20261217` 核对。原作者与提交时间均保留。
