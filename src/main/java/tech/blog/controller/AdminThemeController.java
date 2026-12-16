package tech.blog.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import tech.blog.common.Result;
import tech.blog.domain.dto.ThemeUpdateReq;
import tech.blog.domain.dto.ThemeVO;
import tech.blog.service.ThemeService;

import java.util.List;

/** 风格市场管理：上传即上架，暂不设发布审核（SRS 约束） */
@RestController
@RequestMapping("/api/admin/themes")
@RequiredArgsConstructor
public class AdminThemeController {
  private final ThemeService themeService;

  @GetMapping
  public Result<List<ThemeVO>> list() { return Result.ok(themeService.listAll()); }

  @PostMapping
  public Result<ThemeVO> install(@RequestParam("file") MultipartFile file,
                                 @RequestParam("name") String name,
                                 @RequestParam("slug") String slug,
                                 @RequestParam(value = "description", required = false) String description) {
    return Result.ok(themeService.install(file, name, slug, description));
  }

  @PutMapping("/{id}")
  public Result<ThemeVO> update(@PathVariable Long id, @RequestBody ThemeUpdateReq req) {
    return Result.ok(themeService.update(id, req));
  }

  @DeleteMapping("/{id}")
  public Result<Void> delete(@PathVariable Long id) {
    themeService.delete(id);
    return Result.ok(null);
  }
}
