package tech.blog.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import tech.blog.common.Result;
import tech.blog.domain.dto.CategorySaveReq;
import tech.blog.domain.dto.CategoryVO;
import tech.blog.service.CategoryService;

import java.util.List;

@RestController
@RequestMapping("/api/admin/categories")
@RequiredArgsConstructor
public class AdminCategoryController {
  private final CategoryService categoryService;

  @GetMapping
  public Result<List<CategoryVO>> list() { return Result.ok(categoryService.listPublic()); }

  @PostMapping
  public Result<CategoryVO> create(@RequestBody @Valid CategorySaveReq req) {
    return Result.ok(categoryService.create(req));
  }

  @PutMapping("/{id}")
  public Result<CategoryVO> update(@PathVariable Long id, @RequestBody @Valid CategorySaveReq req) {
    return Result.ok(categoryService.update(id, req));
  }

  @DeleteMapping("/{id}")
  public Result<Void> delete(@PathVariable Long id) {
    categoryService.delete(id);
    return Result.ok(null);
  }
}
