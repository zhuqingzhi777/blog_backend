package tech.blog.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import tech.blog.common.Result;
import tech.blog.domain.dto.UploadVO;
import tech.blog.service.UploadService;

@RestController
@RequestMapping("/api/admin/uploads")
@RequiredArgsConstructor
public class AdminUploadController {
  private final UploadService uploadService;

  /** 编辑器插图/视频统一入口；图片与视频共用业务层校验，按扩展名分流到 images/ 与 videos/ */
  @PostMapping("/media")
  public Result<UploadVO> media(@RequestParam("file") MultipartFile file) {
    return Result.ok(uploadService.store(file));
  }

  /** 封面上传与 Vditor 外链转存仍走旧路径，保持兼容 */
  @PostMapping("/image")
  public Result<UploadVO> image(@RequestParam("file") MultipartFile file) {
    return Result.ok(uploadService.store(file));
  }
}
