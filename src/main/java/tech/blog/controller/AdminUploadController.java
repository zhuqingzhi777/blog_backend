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

  @PostMapping("/image")
  public Result<UploadVO> image(@RequestParam("file") MultipartFile file) {
    return Result.ok(uploadService.store(file));
  }
}
