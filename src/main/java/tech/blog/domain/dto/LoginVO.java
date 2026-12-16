package tech.blog.domain.dto;

public record LoginVO(String token, long expiresIn, String nickname) {}
