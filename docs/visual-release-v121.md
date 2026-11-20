# 一日策展 v1.2.1 界面验收

2026 年 11 月 20 日，在本机演示数据库上使用 Edge 验证。首页与展览长卷使用数据库中的展览封面，小一的入口位于首页标题旁。桌面滚轮可展开多层画框，手机可滑动或按展名选展。开启系统“减少动态效果”后，仍可用按钮阅读。

| 操作 | 实际观察 |
| --- | --- |
| 在首页打开小一，再按 Esc | 助手关闭，键盘焦点回到原入口 |
| 进入长卷，依次点末场、第三场、首场的展名 | 画框和当前展名同步切换，桌面和手机均可完成 |
| 在目录中搜索一个展名，再点「清除」 | 第一页恢复六场展览 |
| 打开《枝上有声 · 花鸟里的小世界》，选择「查看 5 件公开作品」 | 跳至图录，可打开作品大图并返回查看作者及馆藏来源 |
| 策展人登录，在「工作概览」选择「异常处理中」 | 本次演示库有 7 单，列表状态与概览数量一致。打开《旧站的时钟》后返回，仍显示原来的 7 单。清除筛选后显示全部 68 单 |

借展数量来自测试时账户可见的数据。新增、归还或处理异常后，工作台将显示最新统计。

| 页面 | 电脑 | 手机 |
| --- | --- | --- |
| 首页 | [电脑首屏](evidence/visual-v121/desktop-home.png) | [手机首屏](evidence/visual-v121/phone-home.png) |
| 展览长卷 | [电脑展墙](evidence/visual-v121/desktop-gallery.png) | [手机展墙](evidence/visual-v121/phone-gallery.png) |
| 展览详情 | [电脑跨页](evidence/visual-v121/desktop-detail.png) | [手机详情](evidence/visual-v121/phone-detail.png) |

展册与页面导航回归 61 项通过，长卷与减少动态模式回归 32 项通过，工作台筛选专项 10 项通过。桌面和手机公开页实测均未记录脚本错误或外部 HTTP 资源请求。[展册结果](api-test/visual-v121/editorial-motion-results.json) · [长卷结果](api-test/visual-v121/promenade-motion-results.json) · [公开页交互记录](api-test/visual-v121/public-pages.json) · [工作台结果](api-test/visual-v121/workspace-filter.json) · [筛选画面](evidence/visual-v121/workspace-filtered.png)
