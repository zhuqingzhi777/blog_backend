package tech.blog.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TagSaveReq(@NotBlank @Size(max = 32) String name, @NotBlank @Size(max = 32) String slug) {}
