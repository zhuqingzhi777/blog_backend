package tech.blog.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import tech.blog.common.Result;
import tech.blog.domain.dto.*;
import tech.blog.service.ArticleService;
import tech.blog.service.CategoryService;
import tech.blog.service.TagService;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PublicController {
  private final CategoryService categoryService;
  private final ArticleService articleService;
  private final TagService tagService;

  @GetMapping("/categories")
  public Result<List<CategoryVO>> categories() {
    return Result.ok(categoryService.listPublic());
  }

  @GetMapping("/tags")
  public Result<List<TagVO>> tags() {
    return Result.ok(tagService.listPublic());
  }

  @GetMapping("/articles")
  public Result<PageVO<ArticleListItemVO>> articles(
      @RequestParam(required = false) String category,
      @RequestParam(required = false) String tag,
      @RequestParam(defaultValue = "1") int page,
      @RequestParam(defaultValue = "10") int size) {
    if (page < 1 || size < 1 || size > 50) {
      throw new tech.blog.common.BizException(tech.blog.common.ErrorCode.BAD_REQUEST, "page>=1 且 1<=size<=50");
    }
    return Result.ok(articleService.listPublic(category, tag, page, size));
  }

  @GetMapping("/articles/{slug}")
  public Result<ArticleDetailVO> detail(@PathVariable String slug) {
    return Result.ok(articleService.detailPublic(slug));
  }
}
