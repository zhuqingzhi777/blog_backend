package tech.blog.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import tech.blog.common.Result;
import tech.blog.domain.dto.LoginReq;
import tech.blog.domain.dto.LoginVO;
import tech.blog.domain.dto.MeVO;
import tech.blog.service.AuthService;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminAuthController {
  private final AuthService authService;

  @PostMapping("/login")
  public Result<LoginVO> login(@RequestBody @Valid LoginReq req, HttpServletRequest request) {
    String ip = request.getHeader("X-Real-IP");
    if (ip == null || ip.isBlank()) ip = request.getRemoteAddr();
    return Result.ok(authService.login(req, ip));
  }

  @PostMapping("/logout")
  public Result<Void> logout(@RequestHeader(value = "Authorization", required = false) String header) {
    if (header != null && header.startsWith("Bearer ")) authService.logout(header.substring(7));
    return Result.ok(null);
  }

  @GetMapping("/me")
  public Result<MeVO> me(Authentication auth) {
    return Result.ok(authService.me(Long.valueOf(auth.getName())));
  }
}
