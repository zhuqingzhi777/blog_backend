package tech.blog.service;

import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import tech.blog.common.BizException;
import tech.blog.common.ErrorCode;
import tech.blog.domain.dto.LoginReq;
import tech.blog.domain.dto.LoginVO;
import tech.blog.domain.dto.MeVO;
import tech.blog.domain.entity.User;
import tech.blog.mapper.UserMapper;
import tech.blog.security.JwtProvider;

import java.time.Duration;

@Service
@RequiredArgsConstructor
public class AuthService {
  private final UserMapper userMapper;
  private final JwtProvider jwtProvider;
  private final StringRedisTemplate redis;
  private final PasswordEncoder passwordEncoder;

  @Value("${blog.jwt.ttl-seconds:604800}") private long ttlSeconds;

  public LoginVO login(LoginReq req, String ip) {
    String failKey = "login:fail:" + ip;
    Long fails = redis.opsForValue().increment(failKey);
    if (fails != null && fails == 1) redis.expire(failKey, Duration.ofMinutes(15));
    if (fails != null && fails >= 5) throw new BizException(ErrorCode.RATE_LIMITED, "登录尝试过多，请 15 分钟后重试");

    User user = userMapper.selectOne(
        new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<User>()
            .eq(User::getUsername, req.username()).last("limit 1"));
    // 失败统一 40100，不区分账号是否存在
    if (user == null || !passwordEncoder.matches(req.password(), user.getPasswordHash())) {
      throw new BizException(ErrorCode.UNAUTHORIZED, "用户名或密码错误");
    }
    redis.delete(failKey);

    String token = jwtProvider.issue(user.getId());
    Claims claims = jwtProvider.parse(token);
    redis.opsForValue().set("jwt:" + claims.getId(), String.valueOf(user.getId()), Duration.ofSeconds(ttlSeconds));
    userMapper.updateById(new User() {{ setId(user.getId()); setLastLoginAt(java.time.LocalDateTime.now()); }});
    return new LoginVO(token, ttlSeconds, user.getNickname());
  }

  public void logout(String token) {
    try {
      Claims claims = jwtProvider.parse(token);
      redis.delete("jwt:" + claims.getId());
    } catch (Exception ignored) { /* 幂等 */ }
  }

  public MeVO me(Long userId) {
    User u = userMapper.selectById(userId);
    if (u == null) throw new BizException(ErrorCode.UNAUTHORIZED, "登录已失效");
    return new MeVO(u.getId(), u.getUsername(), u.getNickname(), u.getLastLoginAt());
  }
}
