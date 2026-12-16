package tech.blog.common;

import lombok.Getter;

@Getter
public enum ErrorCode {
  OK(0, 200),
  BAD_REQUEST(40001, 400),
  UNAUTHORIZED(40100, 401),
  TOKEN_INVALID(40101, 401),
  FORBIDDEN(40300, 403),
  NOT_FOUND(40400, 404),
  ILLEGAL_TRANSITION(40900, 409),
  CONCURRENT_MODIFICATION(40901, 409),
  PAYLOAD_TOO_LARGE(41300, 413),
  THEME_PACKAGE_TOO_LARGE(41301, 413),
  COVER_REQUIRED(42201, 422),
  INVALID_THEME_PACKAGE(42202, 422),
  RATE_LIMITED(42900, 429),
  INTERNAL(50000, 500);

  private final int code;
  private final int http;
  ErrorCode(int code, int http) { this.code = code; this.http = http; }
}
