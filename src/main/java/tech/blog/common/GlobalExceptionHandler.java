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

  /** Spring 层 multipart 超限（图片业务层会先拦 5MB，这里是主题包 20MB 的兜底） */
  @ExceptionHandler(MaxUploadSizeExceededException.class)
  public ResponseEntity<Result<Void>> onTooLarge(MaxUploadSizeExceededException e) {
    return ResponseEntity.status(ErrorCode.THEME_PACKAGE_TOO_LARGE.getHttp())
        .body(Result.fail(ErrorCode.THEME_PACKAGE_TOO_LARGE, "上传内容超过服务器 20MB 上限"));
  }

  /** 响应体不泄露堆栈；详细堆栈只进日志 */
  @ExceptionHandler(Exception.class)
  public ResponseEntity<Result<Void>> onUnexpected(Exception e) {
    return ResponseEntity.internalServerError().body(Result.fail(ErrorCode.INTERNAL, "服务器内部错误"));
  }
}
