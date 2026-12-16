package tech.blog.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import tech.blog.common.Result;
import tech.blog.domain.dto.TagAdminVO;
import tech.blog.domain.dto.TagSaveReq;
import tech.blog.service.TagService;

import java.util.List;

/** 分类管理模块：标签增删改查；创作管理只读取，不再自行新增标签 */
@RestController
@RequestMapping("/api/admin/tags")
@RequiredArgsConstructor
public class AdminTagController {
  private final TagService tagService;

  @GetMapping
  public Result<List<TagAdminVO>> list() { return Result.ok(tagService.listAdmin()); }

  @PostMapping
  public Result<TagAdminVO> create(@RequestBody @Valid TagSaveReq req) {
    return Result.ok(tagService.create(req));
  }

  @PutMapping("/{id}")
  public Result<TagAdminVO> update(@PathVariable Long id, @RequestBody @Valid TagSaveReq req) {
    return Result.ok(tagService.update(id, req));
  }

  @DeleteMapping("/{id}")
  public Result<Void> delete(@PathVariable Long id) {
    tagService.delete(id);
    return Result.ok(null);
  }
}
