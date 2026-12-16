package tech.blog.common;

/** 统一响应体：{ code, message, data, traceId }（详细设计 §3.1） */
public record Result<T>(int code, String message, T data, String traceId) {
  public static <T> Result<T> ok(T data) { return new Result<>(0, "ok", data, null); }
  public static <T> Result<T> fail(ErrorCode e, String message) {
    return new Result<>(e.getCode(), message, null, null);
  }
}
