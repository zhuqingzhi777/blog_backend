package tech.blog.domain.dto;

import java.time.LocalDateTime;

/** 风格市场列表项；不返回 cssText，避免列表被大段 CSS/内嵌字体撑爆 */
public record ThemeVO(Long id, String slug, String name, String description,
                      Boolean builtin, Boolean enabled, Integer assetCount,
                      Integer cssBytes, Long usedByArticles, LocalDateTime createdAt) {}
