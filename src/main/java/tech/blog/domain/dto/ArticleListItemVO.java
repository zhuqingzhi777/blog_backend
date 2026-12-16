package tech.blog.domain.dto;

import java.time.LocalDateTime;
import java.util.List;

public record ArticleListItemVO(Long id, String title, String slug, String summary,
                                String coverKey, CategoryVO category, List<TagVO> tags,
                                LocalDateTime publishedAt, LocalDateTime updatedAt) {}
