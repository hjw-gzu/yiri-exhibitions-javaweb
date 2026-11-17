# 小一形象制作记录

用户最终选择：本地 WebGL 三维模型，贝雷帽、绿外套、圆润并拢的手指、手掌托住展览册。模型以本项目代码构建，图像生成仅用于设计参考和回退图。

图像工具：内置 image_gen。参考图均为此次生成的原创形象；网络参考仅观察纸艺和印刷风格，未复用人物。

## 初始纸偶提示词

Original paper doll curator with terracotta beret, sage coat, ochre pocket, cream trousers, charcoal shoes and exhibition catalogue, risograph paper grain; transparent background.

## 阅读姿态提示词

Preserve exactly the same original character identity, cream face, dark bob, terracotta beret with cream paper tab, sage jacket and ochre pocket, cream trousers, charcoal shoes, flat paper-cut grain texture and whole body proportions. Same full-body centered scale and framing. Lower the waving hand and use both hands to hold the same terracotta exhibition catalogue opened at chest height, eyes looking slightly down at its pages, small thoughtful gentle smile. No new objects, no text. Clean alpha transparency, one character only.

## 立体造型提示词

Reimagine this exact original character as a beautifully sculpted THREE-DIMENSIONAL miniature paper-clay doll for an art exhibition journal. Preserve cream warm face, friendly tiny dark eyes, small smile, dark rounded bob haircut, terracotta slouch beret with cream folded ticket tab, sage green work coat with lapels and ochre pocket, cream wide trousers, dark shoes, terracotta exhibition catalogue. Tangible volumetric rounded sculpted forms, physical thickness and soft studio side lighting, matte clay and subtle paper-fibre surface, sophisticated handcrafted collectible. A compact expressive proportion with larger head (one third height), subtly asymmetric beret, tiny button nose and rosy cheeks, full body at three-quarter angle, one hand holding catalogue, one hand waving. Transparent background with no backdrop or text, clean silhouette, one character centered, complete body and feet visible. This is a 3D character concept reference for a real WebGL model.

## 工程文件

- `frontend/src/components/CuratorDoll.vue`：实际三维建模、动作、降级与资源清理。
- `frontend/public/art/assistant/xiaoyi-clay-concept.png`：立体设计参考与低性能设备回退图。
- `frontend/public/art/assistant/xiaoyi-greeting.png`、`xiaoyi-reading.png`：初始概念归档。
- `frontend/public/art/assistant/manifest.json`：来源、用途、文件大小与 SHA-256。
- `docs/evidence/assistant/xiaoyi-motion.mp4`：实际网页动作录像。


2026-11-09 入口调整：根据用户要求，将小一移到顶部导航下方的独立专区。桌面形象高 270px，手机形象高 190px；保留原立体模型与动作。专区参与正常页面布局，打开面板时保留占位。
