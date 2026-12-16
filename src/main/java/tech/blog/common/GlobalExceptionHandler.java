package tech.blog.common;

import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestControllerAdvice
public class GlobalExceptionHandler {

  @ExceptionHandler(BizException.class)
  public ResponseEntity<Result<Void>> onBiz(BizException e) {
    ErrorCode c = e.getErrorCode();
    return ResponseEntity.status(c.getHttp()).body(Result.fail(c, e.getMessage()));
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<Result<Void>> onInvalid(MethodArgumentNotValidException e) {
    FieldError f = e.getBindingResult().getFieldError();
    String msg = f == null ? "参数校验失败" : f.getField() + ": " + f.getDefaultMessage();
    return ResponseEntity.badRequest().body(Result.fail(ErrorCode.BAD_REQUEST, msg));
  }

  /** Spring 层 multipart 兜底超限（媒体业务层先拦 100MB，主题包超 20MB 由 ThemeService 拦 41301） */
  @ExceptionHandler(MaxUploadSizeExceededException.class)
  public ResponseEntity<Result<Void>> onTooLarge(MaxUploadSizeExceededException e) {
    return ResponseEntity.status(ErrorCode.PAYLOAD_TOO_LARGE.getHttp())
        .body(Result.fail(ErrorCode.PAYLOAD_TOO_LARGE, "上传内容超过服务器 100MB 上限"));
  }

  /** 响应体不泄露堆栈；详细堆栈只进日志 */
  @ExceptionHandler(Exception.class)
  public ResponseEntity<Result<Void>> onUnexpected(Exception e) {
    return ResponseEntity.internalServerError().body(Result.fail(ErrorCode.INTERNAL, "服务器内部错误"));
  }
}
