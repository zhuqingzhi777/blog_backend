package tech.blog.task;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tech.blog.service.ThemeService;

import java.nio.charset.StandardCharsets;

/** 内置「掘金风格」：CSS 随镜像发布，首次启动幂等播种到 themes 表 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ThemeInitializer implements ApplicationRunner {
  private final ThemeService themeService;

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
  }
}
