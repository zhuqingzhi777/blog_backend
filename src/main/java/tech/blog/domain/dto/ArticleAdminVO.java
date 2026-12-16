package tech.blog.domain.dto;

import java.time.LocalDateTime;

/** 后台列表行：含状态与乐观锁版本，供状态筛选与冲突检测 */
public record ArticleAdminVO(Long id, String title, String slug, String status,
                             Integer version, Long categoryId,
                             LocalDateTime publishedAt, LocalDateTime updatedAt) {}
