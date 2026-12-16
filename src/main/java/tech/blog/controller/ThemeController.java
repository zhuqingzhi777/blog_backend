package tech.blog.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tech.blog.common.Result;
import tech.blog.domain.dto.ThemeVO;
import tech.blog.service.ThemeService;

import java.util.List;
import java.util.concurrent.TimeUnit;

/** 公开：风格列表与已作用域化的 CSS（写作台与前台文章页共用同一份产物） */
@RestController
@RequestMapping("/api/themes")
@RequiredArgsConstructor
public class ThemeController {
  private final ThemeService themeService;

  @GetMapping
  public Result<List<ThemeVO>> list() { return Result.ok(themeService.listEnabled()); }

  @GetMapping(value = "/{slug}/css", produces = "text/css;charset=UTF-8")
  public ResponseEntity<String> css(@PathVariable String slug) {
    return ResponseEntity.ok()
        .contentType(MediaType.valueOf("text/css;charset=UTF-8"))
        .cacheControl(CacheControl.maxAge(10, TimeUnit.MINUTES))
        .body(themeService.css(slug));
  }
}
