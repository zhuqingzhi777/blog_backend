package tech.blog.domain.dto;

import java.util.List;

public record PageVO<T>(List<T> list, long total, int page, int size) {}
