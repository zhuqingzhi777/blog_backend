package tech.blog.domain.dto;

import java.time.LocalDateTime;

public record MeVO(Long id, String username, String nickname, LocalDateTime lastLoginAt) {}
