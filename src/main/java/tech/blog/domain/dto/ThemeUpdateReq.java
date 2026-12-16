package tech.blog.domain.dto;

/** slug 是主题身份（决定作用域类名），创建后不可修改 */
public record ThemeUpdateReq(String name, String description, Boolean enabled) {}
