package tech.blog.common;

import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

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

  /** 响应体不泄露堆栈；详细堆栈只进日志 */
  @ExceptionHandler(Exception.class)
  public ResponseEntity<Result<Void>> onUnexpected(Exception e) {
    return ResponseEntity.internalServerError().body(Result.fail(ErrorCode.INTERNAL, "服务器内部错误"));
  }
}
