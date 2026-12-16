package tech.blog.domain.dto;

/** 风格市场不提供后台编辑：slug 是主题身份，名称/简介/CSS 在创建时随 zip 一次性确定；此处仅用于启停 */
public record ThemeUpdateReq(Boolean enabled) {}
