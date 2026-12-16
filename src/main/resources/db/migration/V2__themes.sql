-- V2：风格市场（Typora 主题压缩包上传 + 内置掘金风格）与文章主题绑定
-- V1 已执行且不可修改，此处只做增量，避免 checksum 冲突。

CREATE TABLE themes (
  id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  slug         VARCHAR(64)  NOT NULL COMMENT '主题标识，决定作用域类名 sn-theme-<slug>',
  name         VARCHAR(64)  NOT NULL,
  description  VARCHAR(255) NOT NULL DEFAULT '',
  css_text     LONGTEXT     NULL COMMENT '已作用域化、url 已重写为 /media/ 的 CSS',
  assets_prefix VARCHAR(255) NULL COMMENT 'MinIO 内资源前缀 themes/<slug>/',
  asset_count  INT          NOT NULL DEFAULT 0,
  builtin      TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '内置主题不可删除',
  enabled      TINYINT(1)   NOT NULL DEFAULT 1,
  created_at   DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at   DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uk_themes_slug (slug)
) ENGINE=InnoDB COMMENT='风格市场：上传即上架，暂不设发布审核';

ALTER TABLE articles
  ADD COLUMN theme_slug VARCHAR(64) NULL COMMENT '应用的风格市场主题 slug，NULL 用站点默认样式',
  ADD KEY idx_articles_theme (theme_slug);
