"""Extend the established 16-table layout with the current two auxiliary entities.

The full 18-table Mermaid model and all FK columns remain in database-design.md/DDL.
Only Python's standard library is needed to regenerate this offline SVG.
"""
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
FILE = ROOT / 'docs/er-diagram.svg'
NS = 'http://www.w3.org/2000/svg'
ET.register_namespace('', NS)
tree = ET.parse(FILE)
svg = tree.getroot()
for child in list(svg):
    if child.get('id', '').startswith('er-current-'):
        svg.remove(child)
svg.set('height', '1065pt')
svg.set('viewBox', '0.00 0.00 896.00 1065.00')

def element(parent, tag, **attrs):
    return ET.SubElement(parent, '{' + NS + '}' + tag, {k.replace('_', '-'): str(v) for k, v in attrs.items()})

def text(parent, x, y, value, size=12, color='#2d3a32', weight='400'):
    item = element(parent, 'text', x=x, y=y, fill=color, font_family='Microsoft YaHei, sans-serif', font_size=size, font_weight=weight)
    item.text = value
    return item

background = ET.Element('{' + NS + '}rect', {'id': 'er-current-background', 'width': '896', 'height': '1065', 'fill': '#faf8f2'})
svg.insert(0, background)
title = ET.Element('{' + NS + '}title', {'id': 'er-current-title'})
title.text = '一日策展：18 表关系图'
svg.insert(0, title)
defs = element(svg, 'defs', id='er-current-defs')
marker = element(defs, 'marker', id='er-current-arrow', viewBox='0 0 10 10', refX=9, refY=5, markerWidth=6, markerHeight=6, orient='auto-start-reverse')
element(marker, 'path', d='M 0 1 L 9 5 L 0 9', fill='none', stroke='#476358', stroke_width=1.4)
links = element(svg, 'g', id='er-current-links', fill='none', stroke='#476358', stroke_width=1.2)
element(links, 'path', d='M18 438 H8 V839 H290 V858', marker_end='url(#er-current-arrow)')
element(links, 'path', d='M18 438 H4 V847 H620 V858', marker_end='url(#er-current-arrow)')
element(links, 'path', d='M291 577 H310 V780 H800 V858', marker_end='url(#er-current-arrow)')
labels = element(svg, 'g', id='er-current-labels')
text(labels, 140, 815, '当前扩展关系：权限审计与助理请求记录', 16, weight='600')
text(labels, 72, 831, 'target_user_id / actor_id', 10)
text(labels, 475, 841, 'creator_id', 10)
text(labels, 692, 774, 'exhibition_id', 10)

def node(identifier, x, y, width, name, caption, rows):
    group = element(svg, 'g', id='er-current-' + identifier, **{'class': 'node'})
    element(group, 'title').text = name
    element(group, 'rect', x=x, y=y, width=width, height=146, rx=5, fill='#e4eadb', stroke='#476358')
    text(group, x+16, y+25, caption, 14, weight='600')
    text(group, x+16, y+47, name, 13, weight='600')
    element(group, 'path', d=f'M{x+14} {y+59} H{x+width-14}', fill='none', stroke='#aab7a3')
    for i, row in enumerate(rows):
        text(group, x+16, y+81+i*18, row, 11)

node('audit', 140, 860, 300, 'user_permission_audit', '账号权限变更审计',
     ['PK id', 'FK target_user_id / actor_id → sys_user.id', 'before_role / after_role / enabled', 'reason / occurred_at'])
node('assistant', 520, 860, 330, 'assistant_draft', '助理请求与采用记录（运行时辅助表）',
     ['PK id；UK creator_id + request_key', 'FK creator_id → sys_user.id', 'FK exhibition_id → exhibition.id', 'context / content / accepted / status'])
text(labels, 140, 1035, '图示主要关系；完整字段、56 条外键及索引以 schema.sql 和数据库设计说明为准。', 11)
assert len(svg.findall('.//{' + NS + '}g[@class="node"]')) == 18
tree.write(FILE, encoding='utf-8', xml_declaration=True)
print('Updated offline ER diagram: 18 tables.')
