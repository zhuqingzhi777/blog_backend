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

import java.io.ByteArrayInputStream;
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

  private static final long MAX = 100L * 1024 * 1024;
  /** 图片与视频统一走 store()，视频另存 videos/ 前缀，避免与图片混在一起 */
  private static final Map<String, String> ALLOWED = Map.ofEntries(
      Map.entry("jpg", "image/jpeg"), Map.entry("jpeg", "image/jpeg"),
      Map.entry("png", "image/png"), Map.entry("webp", "image/webp"), Map.entry("gif", "image/gif"),
      Map.entry("mp4", "video/mp4"), Map.entry("m4v", "video/mp4"),
      Map.entry("mov", "video/quicktime"), Map.entry("webm", "video/webm"),
      Map.entry("ogv", "video/ogg"), Map.entry("ogg", "video/ogg"));
  private static final Set<String> VIDEO_EXT = Set.of("mp4", "m4v", "mov", "webm", "ogv", "ogg");
  /** bucket 存在性与公开读策略只需初始化一次，避免每次上传多两次 MinIO 往返 */
  private volatile boolean bucketReady = false;

  /** 函数式流源：MultipartFile 流式读取与 byte[] 内存读取共用同一套校验/写入逻辑 */
  @FunctionalInterface
  private interface StreamSource { InputStream open() throws java.io.IOException; }

  public UploadVO store(MultipartFile file) {
    if (file.isEmpty() || file.getSize() > MAX) {
      throw new BizException(ErrorCode.PAYLOAD_TOO_LARGE, "文件不得超过 100MB");
    }
    String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
    return store(file::getInputStream, file.getSize(), original);
  }

  /** MCP 工具等内部调用方：直接给字节，无需伪造 MultipartFile，复用同一套魔数/大小/类型校验 */
  public UploadVO store(byte[] bytes, String filename) {
    if (bytes == null || bytes.length == 0 || bytes.length > MAX) {
      throw new BizException(ErrorCode.PAYLOAD_TOO_LARGE, "文件不得超过 100MB");
    }
    return store(() -> new ByteArrayInputStream(bytes), bytes.length,
        filename == null || filename.isBlank() ? "" : filename);
  }

  private UploadVO store(StreamSource source, long size, String original) {
    String ext = original.contains(".") ? original.substring(original.lastIndexOf('.') + 1).toLowerCase() : "";
    if (!ALLOWED.containsKey(ext)) throw new BizException(ErrorCode.BAD_REQUEST, "不支持的图片或视频类型");

    String contentType = ALLOWED.get(ext);
    try (InputStream probe = source.open()) {
      if (!magicMatches(ext, probe.readNBytes(12))) {
        throw new BizException(ErrorCode.BAD_REQUEST, "文件内容与扩展名不符");
      }
    } catch (java.io.IOException e) {
      throw new BizException(ErrorCode.BAD_REQUEST, "无法读取图片");
    }

    LocalDate now = LocalDate.now();
    String folder = VIDEO_EXT.contains(ext) ? "videos" : "images";
    String key = String.format("%s/%d/%02d/%s.%s", folder, now.getYear(), now.getMonthValue(),
        UUID.randomUUID().toString().replace("-", ""), ext);

    try {
      ensureBucket();
      try (InputStream in = source.open()) {
        minio.putObject(PutObjectArgs.builder()
            .bucket(bucket).object(key).stream(in, size, -1)
            .contentType(contentType).build());
      }
    } catch (Exception e) {
      throw new BizException(ErrorCode.INTERNAL, "对象存储写入失败");
    }
    return new UploadVO(mediaBase + "/" + bucket + "/" + key, key);
  }

  /** 服务端二次校验魔数，不信 Content-Type（安全设计 R-S3）；视频按容器头识别 */
  private boolean magicMatches(String ext, byte[] b) {
    if (b.length < 4) return false;
    switch (ext) {
      case "jpg", "jpeg" -> { return (b[0] & 0xff) == 0xff && (b[1] & 0xff) == 0xd8 && (b[2] & 0xff) == 0xff; }
      case "png" -> { return (b[0] & 0xff) == 0x89 && b[1] == 0x50 && b[2] == 0x4e && b[3] == 0x47; }
      case "gif" -> { return b[0] == 'G' && b[1] == 'I' && b[2] == 'F'; }
      case "webp" -> { return b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
          && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P'; }
      // MP4/M4V/MOV：4~8 字节是 ftyp 盒；WebM：EBML 魔数；Ogg：OggS
      case "mp4", "m4v", "mov" -> { return b.length >= 8 && b[4] == 'f' && b[5] == 't' && b[6] == 'y' && b[7] == 'p'; }
      case "webm" -> { return (b[0] & 0xff) == 0x1a && (b[1] & 0xff) == 0x45
          && (b[2] & 0xff) == 0xdf && (b[3] & 0xff) == 0xa3; }
      case "ogv", "ogg" -> { return b[0] == 'O' && b[1] == 'g' && b[2] == 'g' && b[3] == 'S'; }
      default -> { return false; }
    }
  }

  private void ensureBucket() throws Exception {
    if (bucketReady) return;
    synchronized (this) {
      if (bucketReady) return;
      if (!minio.bucketExists(BucketExistsArgs.builder().bucket(bucket).build())) {
        minio.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
      }
      // 公开读 / 私有写：写只经后端，nginx 反代 /media/，9000 不暴露公网
      String policy = "{\"Version\":\"2012-10-17\",\"Statement\":[{\"Effect\":\"Allow\","
          + "\"Principal\":{\"AWS\":[\"*\"]},\"Action\":[\"s3:GetObject\"],"
          + "\"Resource\":[\"arn:aws:s3:::" + bucket + "/*\"]}]}";
      minio.setBucketPolicy(SetBucketPolicyArgs.builder().bucket(bucket).config(policy).build());
      bucketReady = true;
    }
  }
}
