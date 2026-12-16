package tech.blog.domain.dto;

public record CategoryVO(Long id, String name, String slug, Integer sort, Long articleCount) {}
