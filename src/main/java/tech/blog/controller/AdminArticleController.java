package tech.blog.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import tech.blog.common.BizException;
import tech.blog.common.ErrorCode;
import tech.blog.common.Result;
import tech.blog.domain.dto.*;
import tech.blog.service.ArticleService;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/articles")
@RequiredArgsConstructor
public class AdminArticleController {
  private final ArticleService articleService;
  private final ObjectMapper mapper;
  private final Validator validator;

  @GetMapping
  public Result<PageVO<ArticleAdminVO>> list(
      @RequestParam(required = false) String status,
      @RequestParam(defaultValue = "1") int page,
      @RequestParam(defaultValue = "10") int size) {
    return Result.ok(articleService.listAdmin(status, page, size));
  }

  @PostMapping
  public Result<ArticleDetailVO> create(@RequestBody @jakarta.validation.Valid ArticleSaveReq req,
                                      Authentication auth) {
    return Result.ok(articleService.create(req, Long.valueOf(auth.getName())));
  }

  @GetMapping("/{id}")
  public Result<ArticleDetailVO> detail(@PathVariable Long id) {
    return Result.ok(articleService.detailAdmin(id));
  }

  /** 只改内容：请求体出现 status 直接 40001（详细设计 §3.4） */
  @PutMapping("/{id}")
  public Result<ArticleDetailVO> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
    if (body.containsKey("status")) {
      throw new BizException(ErrorCode.BAD_REQUEST, "status 只能通过状态迁移接口修改");
    }
    ArticleSaveReq req = mapper.convertValue(body, ArticleSaveReq.class);
    for (ConstraintViolation<ArticleSaveReq> v : validator.validate(req)) {
      throw new BizException(ErrorCode.BAD_REQUEST, v.getPropertyPath() + ": " + v.getMessage());
    }
    return Result.ok(articleService.update(id, req));
  }

  @PostMapping("/{id}/publish")
  public Result<ArticleDetailVO> publish(@PathVariable Long id) {
    return Result.ok(articleService.transition(id, "publish"));
  }

  @PostMapping("/{id}/withdraw")
  public Result<ArticleDetailVO> withdraw(@PathVariable Long id) {
    return Result.ok(articleService.transition(id, "withdraw"));
  }

  @PostMapping("/{id}/revert-draft")
  public Result<ArticleDetailVO> revertDraft(@PathVariable Long id) {
    return Result.ok(articleService.transition(id, "revertDraft"));
  }

  @PostMapping("/{id}/restore")
  public Result<ArticleDetailVO> restore(@PathVariable Long id) {
    return Result.ok(articleService.transition(id, "restore"));
  }

  /** 标记删除（软删除，进入「已删除」台账） */
  @DeleteMapping("/{id}")
  public Result<ArticleDetailVO> delete(@PathVariable Long id) {
    return Result.ok(articleService.transition(id, "deleteArticle"));
  }

  /** 彻底删除：仅限已删除台账，物理移除主表行与标签关联 */
  @DeleteMapping("/{id}/purge")
  public Result<Void> purge(@PathVariable Long id) {
    articleService.purge(id);
    return Result.ok(null);
  }
}
