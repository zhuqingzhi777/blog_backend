package tech.blog.domain.dto;

import java.time.LocalDateTime;
import java.util.List;

public record ArticleDetailVO(Long id, String title, String slug, String summary,
                              String coverKey, CategoryVO category, List<TagVO> tags,
                              String contentMd, String status, Integer version, String themeSlug,
                              LocalDateTime publishedAt, LocalDateTime updatedAt) {}
