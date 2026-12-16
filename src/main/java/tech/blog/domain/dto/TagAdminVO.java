package tech.blog.domain.dto;

/** 分类管理页用：带关联文章数的标签视图 */
public record TagAdminVO(Long id, String name, String slug, Long articleCount) {}
