package tech.blog.common;

import lombok.Getter;

@Getter
public class BizException extends RuntimeException {
  private final ErrorCode errorCode;
  public BizException(ErrorCode errorCode) { super(errorCode.name()); this.errorCode = errorCode; }
  public BizException(ErrorCode errorCode, String message) { super(message); this.errorCode = errorCode; }
}
