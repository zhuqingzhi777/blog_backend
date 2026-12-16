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

  /** Tomcat/Spring 层 multipart 超限，避免被兜底成 50000，统一归到 41300 */
  @ExceptionHandler(MaxUploadSizeExceededException.class)
  public ResponseEntity<Result<Void>> onTooLarge(MaxUploadSizeExceededException e) {
    return ResponseEntity.status(ErrorCode.PAYLOAD_TOO_LARGE.getHttp())
        .body(Result.fail(ErrorCode.PAYLOAD_TOO_LARGE, "图片不得超过 5MB"));
  }

  /** 响应体不泄露堆栈；详细堆栈只进日志 */
  @ExceptionHandler(Exception.class)
  public ResponseEntity<Result<Void>> onUnexpected(Exception e) {
    return ResponseEntity.internalServerError().body(Result.fail(ErrorCode.INTERNAL, "服务器内部错误"));
  }
}
