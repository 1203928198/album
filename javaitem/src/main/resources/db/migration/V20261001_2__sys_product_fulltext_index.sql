-- 商品关键字检索 FULLTEXT 索引（ngram 分词）
-- 用途：替代 name/description 上的 LIKE 全表扫描（不含货号/条码；按条码/货号精确查走已有的 idx_barcode / idx_product_code）。
-- 注意：低峰期执行（InnoDB 建 FULLTEXT 需构建倒排，无法 LOCK=NONE，767 万行预计数分钟）。
-- 依赖 ngram 解析器（MySQL 5.7+ 内置）；MATCH 的列必须与索引列完全一致。
ALTER TABLE sys_product
  ADD FULLTEXT INDEX ft_product_search (name, description)
  WITH PARSER ngram;