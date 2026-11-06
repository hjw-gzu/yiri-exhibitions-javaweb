# 第二周测试指南

## 亲自走一遍

本机演示入口是 [展览协作](http://127.0.0.1:18087/studio)。四个专用演示账号统一使用 `Cezhan2026!`。若本机已重启，按 [启动说明](../local-startup.md) 启动服务并使用相应端口。

1. 以 `demo_curator` 新建展览，选择南栖书房。为当天测试，将入场和开幕设为今天、闭展和归还期限设为今天或之后。选一张本地展览封面，保存展览，分配 `demo_staff` 对应的工作人员，执行“开放征集”。
2. 以 `demo_provider` 在“作品与实物”登记一件作品和一份实物。选择 WALL、尺寸如 100 × 120 mm。打开“征集与参展”，选择刚才创建的展览，核对借期后提交。
3. 策展人在该展览的借展记录中打开单据，批准借展。在“展位与展签”选择一个可用且尺寸/方式匹配的展位，填写展签并保存。如果发生冲突，刷新后改用其他合适展位。
4. 现场工作人员办理入场交接，可上传现场图，然后确认实际安装。策展人检查开幕缺项，依次标记就绪、正式开展、开始撤展。
5. 现场工作人员实际撤下实物，再登记归还交接。作品提供者确认后查看 RETURNED 和时间线。展览结束与物主收件各有单独记录。
6. 若要走异常分支，在实际接收后报告损伤，工作人员认领并提交修复/归还方案，物主退回或认可；依据已认可的物况办理下一步。可以从“现场附件”查看有权访问的图片。
7. 用 `other_provider` 打开该单据应被拒绝。记录测试账号、访问对象、预期、实际结果和截图。不要在报告截图中放登录 Token 或签名密钥。

## 重跑自动验收

准备独立的本地空库，依次执行 schema 与 seed，按照项目 README 启动后端并指向该库。下面的脚本创建测试记录。使用 E 盘的临时与缓存目录。

```powershell
$env:TEMP = 'E:/CodexData/temp'
$env:TMP = $env:TEMP
$env:PYTHONDONTWRITEBYTECODE = '1'
$env:API_BASE_URL = 'http://127.0.0.1:8080'
$env:DEMO_PASSWORD = Read-Host '输入种子演示密码' -MaskInput
python ./scripts/check-week2.py
```

针对开幕与归还的中途失败、真实并发和直接 SQL 核对，运行 `scripts/check-week2-transactions.py`。该脚本要求专门创建、以 `yiri_w2_数字时间` 命名的测试库，先完成上面的业务测试。设置 `TEST_DB` 为测试库名、`MYSQL_CLIENT` 为本机 mysql 客户端路径、`MYSQL_TEST_OPTIONS` 为仅本机可读的客户端配置文件，`API_BASE_URL` 须连接同一专用库。数据库账号需要该专用库的测试触发器权限。脚本只针对新建测试单据，在 finally 中移除自己创建的触发器；超期场景会调整新测试展览的日期。结果分别保存到 week2-http-results.json 与 week2-transaction-results.json。

## Postman / Apifox

导入 [第二周集合](week2.postman_collection.json)，选择与本地测试后端一致的 base_url，在本机环境填写 demo_password。按顺序运行整套集合，登录步骤保存各角色 Token，后续请求自动传递对象 ID 和版本。文件上传步骤使用项目里 `backend/storage/demo` 下的 PNG。目录作为 Newman workingDir 时可自动定位；若桌面客户端要求重新选文件，选择该步骤引用的同名 PNG。

本轮集合由 Postman Collection SDK 导出并由 Newman 6.2.3 实际执行。可将 Newman 单独安装在 E 盘，命令与课程第一周工具准备相同。将 `NEWMAN_MODULE_DIR` 指定到安装前缀，再执行 `node scripts/export-week2-postman.cjs` 可重新导出。独立执行 Newman 时工作目录选择 G01-project，在环境中提供演示密码和 base_url。[第一周工具安装方法](week1-api-test-result.md)

记录中的 18090 和 18091 是专项验收端口。供本人使用的演示站为 18087 / 18088。测试账号、假设日期及用例生成的数据都属于课程演示。

## 如何判断结果

- 在本轮业务脚本结果中，151 项执行记录全部通过。专项检查 14/14。
- 在导出的 Postman 集合中，133 次请求、266 条断言全部通过。并发竞争另由同时起跑的请求验证。
- 一周认证集合在第二周 JAR 上回归，60 次请求、196 条断言全部通过。
- 开展/确认归还两处故障注入预期得到系统错误。判断回滚是否成功要比较调用前后的业务数据，详见 [专项结果](week2-transaction-results.json)。
