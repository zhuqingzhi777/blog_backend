package tech.blog.task;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tech.blog.service.CacheService;
import tech.blog.service.ThemeService;

import java.nio.charset.StandardCharsets;

/** 内置「掘金风格」：CSS 随镜像发布，首次启动幂等播种到 themes 表 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ThemeInitializer implements ApplicationRunner {
  private final ThemeService themeService;
  private final CacheService cache;

  @Override
  public void run(ApplicationArguments args) {
    try {
      ClassPathResource res = new ClassPathResource("themes/juejin.css");
      String css = new String(res.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
      themeService.seedBuiltin("juejin", "掘金风格",
          "内置 · 掘金阅读页观感，蓝色强调与紧凑代码排版", css);
    } catch (Exception e) {
      log.warn("[stacknote] 内置风格播种失败（不影响站点启动）: {}", e.getMessage());
    }
    // 旧版本镜像可能把「已停用主题」的 slug 写进 article: 缓存（TTL 1h）。
    // 启动时清一次详情/列表缓存，让公开详情立刻按当前 themes.enabled 重新解析，避免部署后仍显示停用风格。
    try {
      cache.evictByPrefix("article:");
      cache.evictByPrefix("list:");
      log.info("[stacknote] 启动时已刷新文章缓存，主题停用状态即时生效");
    } catch (Exception e) {
      log.warn("[stacknote] 启动刷新文章缓存失败（缓存可重建，不影响启动）: {}", e.getMessage());
    }
  }
}
