package tech.blog.service;

import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.SetBucketPolicyArgs;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import tech.blog.common.BizException;
import tech.blog.common.ErrorCode;
import tech.blog.domain.dto.UploadVO;

import java.io.InputStream;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UploadService {
  private final MinioClient minio;

  @Value("${blog.minio.bucket:blog-media}") private String bucket;
  @Value("${blog.media.base:/media}") private String mediaBase;

  private static final long MAX = 5L * 1024 * 1024;
  private static final Map<String, String> ALLOWED = Map.of(
      "jpg", "image/jpeg", "jpeg", "image/jpeg", "png", "image/png",
      "webp", "image/webp", "gif", "image/gif");
  private static final Set<String> ALLOWED_EXT = Set.of("jpg", "jpeg", "png", "webp", "gif");

  public UploadVO store(MultipartFile file) {
    if (file.isEmpty() || file.getSize() > MAX) {
      throw new BizException(ErrorCode.PAYLOAD_TOO_LARGE, "图片不得超过 5MB");
    }
    String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
    String ext = original.contains(".") ? original.substring(original.lastIndexOf('.') + 1).toLowerCase() : "";
    if (!ALLOWED_EXT.contains(ext)) throw new BizException(ErrorCode.BAD_REQUEST, "不支持的图片类型");

    String contentType = ALLOWED.get(ext);
    try (InputStream probe = file.getInputStream()) {
      if (!magicMatches(ext, probe.readNBytes(12))) {
        throw new BizException(ErrorCode.BAD_REQUEST, "文件内容与扩展名不符");
      }
    } catch (java.io.IOException e) {
      throw new BizException(ErrorCode.BAD_REQUEST, "无法读取图片");
    }

    LocalDate now = LocalDate.now();
    String key = String.format("images/%d/%02d/%s.%s", now.getYear(), now.getMonthValue(),
        UUID.randomUUID().toString().replace("-", ""), ext);

    try {
      ensureBucket();
      try (InputStream in = file.getInputStream()) {
        minio.putObject(PutObjectArgs.builder()
            .bucket(bucket).object(key).stream(in, file.getSize(), -1)
            .contentType(contentType).build());
      }
    } catch (Exception e) {
      throw new BizException(ErrorCode.INTERNAL, "对象存储写入失败");
    }
    return new UploadVO(mediaBase + "/" + bucket + "/" + key, key);
  }

  /** 服务端二次校验魔数，不信 Content-Type（安全设计 R-S3） */
  private boolean magicMatches(String ext, byte[] b) {
    if (b.length < 4) return false;
    int i = 0;
    switch (ext) {
      case "jpg", "jpeg" -> { return (b[0] & 0xff) == 0xff && (b[1] & 0xff) == 0xd8 && (b[2] & 0xff) == 0xff; }
      case "png" -> { return (b[0] & 0xff) == 0x89 && b[1] == 0x50 && b[2] == 0x4e && b[3] == 0x47; }
      case "gif" -> { return b[0] == 'G' && b[1] == 'I' && b[2] == 'F'; }
      case "webp" -> { return b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
          && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P'; }
      default -> { return false; }
    }
  }

  private void ensureBucket() throws Exception {
    if (!minio.bucketExists(BucketExistsArgs.builder().bucket(bucket).build())) {
      minio.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
    }
    // 公开读 / 私有写：写只经后端，nginx 反代 /media/，9000 不暴露公网
    String policy = "{\"Version\":\"2012-10-17\",\"Statement\":[{\"Effect\":\"Allow\","
        + "\"Principal\":{\"AWS\":[\"*\"]},\"Action\":[\"s3:GetObject\"],"
        + "\"Resource\":[\"arn:aws:s3:::" + bucket + "/*\"]}]}";
    minio.setBucketPolicy(SetBucketPolicyArgs.builder().bucket(bucket).config(policy).build());
  }
}
