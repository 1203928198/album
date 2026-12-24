# -*- coding: utf-8 -*-
from docx import Document

path = r'd:\codelsi\my-shop\javaitem-9.10websock\11111(5).docx'
doc = Document(path)

replacements = [
    ('开发自提点管理', '开发自提点管理：列表、编辑，维护仓库名称、核销码，已修复'),
    ('用户下单选择自提', '用户下单选择自提：订单页面展示自提点名称、地址、地图、取货人信息，提供勾选，已修复'),
    ('买家订单页面展示核销码', '买家订单页面展示核销码；卖家订单页面支持核销操作，已修复'),
]

updated = 0
for p in doc.paragraphs:
    text = (p.text or '').strip()
    if not text:
        continue
    for key, new_text in replacements:
        if text.startswith(key) or key in text:
            if p.runs:
                p.runs[0].text = new_text
                for r in p.runs[1:]:
                    r.text = ''
            else:
                p.add_run(new_text)
            updated += 1
            break

doc.save(path)
print('updated', updated)
