package tech.blog.domain.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 文章台账行：给后台列表展示标题、分类、标签与操作栏，供状态流转按钮使用 */
public record ArticleLedgerVO(Long id, String title, String slug, String status,
                              Integer version, CategoryVO category, List<TagVO> tags,
                              LocalDateTime publishedAt, LocalDateTime createdAt,
                              LocalDateTime updatedAt) {}
