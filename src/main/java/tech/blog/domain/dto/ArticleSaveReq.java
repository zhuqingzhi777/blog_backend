package tech.blog.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record ArticleSaveReq(
    @NotBlank @Size(max = 200) String title,
    @Size(max = 200) String slug,
    @Size(max = 500) String summary,
    @NotBlank String contentMd,
    String coverKey,
    String themeSlug,
    @NotNull Long categoryId,
    List<Long> tagIds,
    Integer version
) {}
