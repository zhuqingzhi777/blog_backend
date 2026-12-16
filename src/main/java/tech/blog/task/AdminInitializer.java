package tech.blog.task;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import tech.blog.domain.entity.User;
import tech.blog.mapper.UserMapper;

/** 作者记录由环境变量注入，禁止把口令 hash 写进 SQL（安全设计 R-S1） */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminInitializer implements ApplicationRunner {
  private final UserMapper userMapper;

  @Value("${blog.admin.username:admin}") private String username;
  @Value("${blog.admin.password-hash:}") private String passwordHash;
  @Value("${blog.admin.nickname:栈记作者}") private String nickname;

  @Override
  public void run(ApplicationArguments args) {
    if (userMapper.selectCount(null) > 0) return;
    if (passwordHash == null || passwordHash.isBlank()) {
      log.warn("[stacknote] BLOG_ADMIN_PASSWORD_HASH 未配置，跳过作者账号初始化");
      return;
    }
    User u = new User();
    u.setUsername(username);
    u.setPasswordHash(passwordHash);
    u.setNickname(nickname);
    userMapper.insert(u);
    log.info("[stacknote] 已初始化唯一作者账号: {}", username);
  }
}
