package tech.blog.domain.dto;

import jakarta.validation.constraints.NotBlank;

public record CategorySaveReq(@NotBlank String name, @NotBlank String slug, Integer sort) {}
