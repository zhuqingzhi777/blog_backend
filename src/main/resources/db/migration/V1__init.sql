CREATE TABLE users (
  id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  username       VARCHAR(64)  NOT NULL COMMENT '登录名，唯一',
  password_hash  VARCHAR(100) NOT NULL COMMENT 'BCrypt(12)，60字符',
  nickname       VARCHAR(64)  NOT NULL DEFAULT '',
  created_at     DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  last_login_at  DATETIME(3)  NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_users_username (username)
) ENGINE=InnoDB COMMENT='用户表：保留扩展能力，当前仅一条作者记录';

CREATE TABLE categories (
  id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  name       VARCHAR(64)  NOT NULL,
  slug       VARCHAR(64)  NOT NULL,
  sort       INT          NOT NULL DEFAULT 0,
  created_at DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uk_categories_slug (slug),
  UNIQUE KEY uk_categories_name (name)
) ENGINE=InnoDB;

CREATE TABLE tags (
  id    BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  name  VARCHAR(32) NOT NULL,
  slug  VARCHAR(32) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_tags_slug (slug),
  UNIQUE KEY uk_tags_name (name)
) ENGINE=InnoDB;

CREATE TABLE articles (
  id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  title        VARCHAR(200) NOT NULL,
  slug         VARCHAR(200) NOT NULL,
  summary      VARCHAR(500) NOT NULL DEFAULT '',
  content_md   LONGTEXT     NOT NULL COMMENT '唯一正文源（Markdown）',
  cover_key    VARCHAR(255) NULL,
  category_id  BIGINT UNSIGNED NOT NULL,
  author_id    BIGINT UNSIGNED NOT NULL,
  status       VARCHAR(16)  NOT NULL DEFAULT 'DRAFT',
  version      INT          NOT NULL DEFAULT 0 COMMENT '乐观锁',
  published_at DATETIME(3)  NULL,
  withdrawn_at DATETIME(3)  NULL,
  created_at   DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at   DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uk_articles_slug (slug),
  KEY idx_status_published (status, published_at DESC),
  KEY idx_cat_status_pub   (category_id, status, published_at DESC),
  KEY idx_author           (author_id),
  CONSTRAINT chk_articles_status CHECK (status IN ('DRAFT','PUBLISHED','WITHDRAWN','DELETED')),
  CONSTRAINT fk_articles_category FOREIGN KEY (category_id) REFERENCES categories(id),
  CONSTRAINT fk_articles_author   FOREIGN KEY (author_id)   REFERENCES users(id)
) ENGINE=InnoDB COMMENT='文章主表：软删除走 DELETED 状态';

CREATE TABLE article_tags (
  article_id BIGINT UNSIGNED NOT NULL,
  tag_id     BIGINT UNSIGNED NOT NULL,
  PRIMARY KEY (article_id, tag_id),
  KEY idx_tag (tag_id),
  CONSTRAINT fk_at_article FOREIGN KEY (article_id) REFERENCES articles(id),
  CONSTRAINT fk_at_tag     FOREIGN KEY (tag_id)     REFERENCES tags(id)
) ENGINE=InnoDB;
