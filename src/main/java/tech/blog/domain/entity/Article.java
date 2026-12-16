package tech.blog.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * status 用 String 承载，避免 MyBatis 枚举 TypeHandler 差异；
 * 取值合法性由 V1 DDL 的 CHECK 约束 + ArticleStateMachine 双重保证。
 */
@Data
@TableName("articles")
public class Article {
  @TableId(type = IdType.AUTO)
  private Long id;
  private String title;
  private String slug;
  private String summary;
  private String contentMd;
  private String coverKey;
  private String themeSlug;
  private Long categoryId;
  private Long authorId;
  private String status;
  private Integer version;
  private LocalDateTime publishedAt;
  private LocalDateTime withdrawnAt;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;
}
