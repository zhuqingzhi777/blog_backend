package tech.blog.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import io.minio.*;
import io.minio.messages.Item;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import tech.blog.common.BizException;
import tech.blog.common.ErrorCode;
import tech.blog.domain.dto.ThemeUpdateReq;
import tech.blog.domain.dto.ThemeVO;
import tech.blog.domain.entity.Theme;
import tech.blog.mapper.ArticleMapper;
import tech.blog.mapper.ThemeMapper;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** 风格市场：上传即上架（暂不设发布审核），内置主题由 ThemeInitializer 播种 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ThemeService {
  private final ThemeMapper themeMapper;
  private final ArticleMapper articleMapper;
  private final MinioClient minio;
  private final CacheService cache;

  @Value("${blog.minio.bucket:blog-media}") private String bucket;
  @Value("${blog.media.base:/media}") private String mediaBase;

  private static final long MAX_ZIP = 20L * 1024 * 1024;
  private static final long MAX_UNCOMPRESSED = 30L * 1024 * 1024;
  private static final int MAX_ENTRIES = 200;
  private static final int MAX_CSS_BYTES = 512 * 1024;
  private static final Pattern SLUG = Pattern.compile("^[a-z0-9][a-z0-9_-]{1,63}$");
  private static final Set<String> ALLOWED_EXT = Set.of(
      "css", "png", "jpg", "jpeg", "gif", "webp", "svg", "ico",
      "woff", "woff2", "ttf", "eot", "otf");

  private record ZipItem(String path, byte[] data) {}

  public List<ThemeVO> listEnabled() {
    return themeMapper.selectList(new LambdaQueryWrapper<Theme>()
            .eq(Theme::getEnabled, 1).orderByDesc(Theme::getBuiltin).orderByAsc(Theme::getId))
        .stream().map(this::toVO).toList();
  }

  public List<ThemeVO> listAll() {
    return themeMapper.selectList(new LambdaQueryWrapper<Theme>()
            .orderByDesc(Theme::getBuiltin).orderByAsc(Theme::getId))
        .stream().map(this::toVO).toList();
  }

  /** 返回已作用域化的 CSS，供 <style> 注入；禁用/不存在的主题返回 40400 */
  public String css(String slug) {
    Theme t = bySlug(slug);
    if (t.getEnabled() == null || t.getEnabled() != 1) {
      throw new BizException(ErrorCode.NOT_FOUND, "风格未启用");
    }
    return t.getCssText() == null ? "" : t.getCssText();
  }

  public ThemeVO install(MultipartFile file, String name, String slug, String description) {
    String s = slug == null ? "" : slug.trim().toLowerCase(Locale.ROOT);
    String n = name == null ? "" : name.trim();
    if (!SLUG.matcher(s).matches()) {
      throw new BizException(ErrorCode.INVALID_THEME_PACKAGE, "slug 需为 2-64 位小写字母/数字/-/_，且以字母或数字开头");
    }
    if (n.isBlank() || n.length() > 64) {
      throw new BizException(ErrorCode.INVALID_THEME_PACKAGE, "风格名称需为 1-64 个字符");
    }
    if (themeMapper.selectCount(new LambdaQueryWrapper<Theme>().eq(Theme::getSlug, s)) > 0) {
      throw new BizException(ErrorCode.BAD_REQUEST, "slug 已存在，请换一个标识");
    }
    if (file == null || file.isEmpty()) throw new BizException(ErrorCode.INVALID_THEME_PACKAGE, "请上传 zip 压缩包");
    if (file.getSize() > MAX_ZIP) throw new BizException(ErrorCode.THEME_PACKAGE_TOO_LARGE, "主题压缩包不得超过 20MB");
    String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
    if (!original.endsWith(".zip")) throw new BizException(ErrorCode.INVALID_THEME_PACKAGE, "仅支持 .zip 压缩包");

    List<ZipItem> items;
    try (InputStream in = file.getInputStream()) { items = unzip(in); }
    catch (BizException e) { throw e; }
    catch (Exception e) { throw new BizException(ErrorCode.INVALID_THEME_PACKAGE, "压缩包无法读取"); }

    ZipItem main = pickMainCss(items, s);
    String rawCss = new String(main.data(), StandardCharsets.UTF_8);
    validateCss(rawCss);

    Set<String> assets = new HashSet<>();
    items.forEach(i -> assets.add(i.path()));
    String prefix = "themes/" + s + "/";
    String mediaPrefix = mediaBase + "/" + bucket + "/" + prefix.replaceAll("/$", "");
    String cssDir = parentDir(main.path());
    String rewritten = ThemeCssProcessor.rewriteUrls(rawCss, cssDir, mediaPrefix, assets);
    String scoped = ThemeCssProcessor.scope(rewritten, s);

    try {
      ensureBucket();
      for (ZipItem i : items) {
        minio.putObject(PutObjectArgs.builder().bucket(bucket).object(prefix + i.path())
            .stream(new ByteArrayInputStream(i.data()), i.data().length, -1)
            .contentType(contentType(i.path())).build());
      }
    } catch (Exception e) {
      log.error("[stacknote] 主题资源写入 MinIO 失败: {}", s, e);
      throw new BizException(ErrorCode.INTERNAL, "主题资源写入对象存储失败");
    }

    Theme t = new Theme();
    t.setSlug(s); t.setName(n);
    t.setDescription(description == null ? "" : description.trim());
    t.setCssText(scoped); t.setAssetsPrefix(prefix);
    t.setAssetCount(items.size()); t.setBuiltin(0); t.setEnabled(1);
    t.setCreatedAt(java.time.LocalDateTime.now());
    themeMapper.insert(t);
    log.info("[stacknote] 风格市场上架: {} ({} 个资源, CSS {} 字节)", s, items.size(), scoped.length());
    return toVO(t);
  }

  @Transactional
  public ThemeVO update(Long id, ThemeUpdateReq req) {
    Theme t = require(id);
    if (req.name() != null && !req.name().isBlank()) {
      if (req.name().length() > 64) throw new BizException(ErrorCode.BAD_REQUEST, "名称过长");
      if (t.getBuiltin() != null && t.getBuiltin() == 1 && !req.name().equals(t.getName())) {
        throw new BizException(ErrorCode.BAD_REQUEST, "内置风格名称不可修改");
      }
      t.setName(req.name().trim());
    }
    if (req.description() != null) t.setDescription(req.description().trim());
    if (req.enabled() != null) t.setEnabled(req.enabled() ? 1 : 0);
    themeMapper.updateById(t);
    evictArticleCaches();
    return toVO(t);
  }

  @Transactional
  public void delete(Long id) {
    Theme t = require(id);
    if (t.getBuiltin() != null && t.getBuiltin() == 1) {
      throw new BizException(ErrorCode.BAD_REQUEST, "内置风格不可删除，可改为停用");
    }
    articleMapper.clearTheme(t.getSlug());
    themeMapper.deleteById(id);
    evictArticleCaches();
    try {
      List<RemoveObjectArgs> args = new ArrayList<>();
      for (Result<Item> r : minio.listObjects(ListObjectsArgs.builder()
          .bucket(bucket).prefix(t.getAssetsPrefix()).recursive(true).build())) {
        args.add(RemoveObjectArgs.builder().bucket(bucket).object(r.get().objectName()).build());
      }
      for (RemoveObjectArgs a : args) minio.removeObject(a);
    } catch (Exception e) {
      log.warn("[stacknote] 主题 {} 的 MinIO 资源清理未完全成功: {}", t.getSlug(), e.getMessage());
    }
  }

  /** 内置掘金风格：幂等播种（首次启动或新库）；CSS 已在 classpath 内，无需 MinIO */
  @Transactional
  public void seedBuiltin(String slug, String name, String description, String rawCss) {
    if (themeMapper.selectCount(new LambdaQueryWrapper<Theme>().eq(Theme::getSlug, slug)) > 0) return;
    Theme t = new Theme();
    t.setSlug(slug); t.setName(name); t.setDescription(description);
    t.setCssText(ThemeCssProcessor.scope(rawCss, slug));
    t.setAssetCount(0); t.setBuiltin(1); t.setEnabled(1);
    themeMapper.insert(t);
    log.info("[stacknote] 已播种内置风格: {}", slug);
  }

  private Theme bySlug(String slug) {
    Theme t = themeMapper.selectOne(new LambdaQueryWrapper<Theme>().eq(Theme::getSlug, slug).last("limit 1"));
    if (t == null) throw new BizException(ErrorCode.NOT_FOUND, "风格不存在");
    return t;
  }

  private Theme require(Long id) {
    Theme t = themeMapper.selectById(id);
    if (t == null) throw new BizException(ErrorCode.NOT_FOUND, "风格不存在");
    return t;
  }

  private ThemeVO toVO(Theme t) {
    int cssBytes = t.getCssText() == null ? 0 : t.getCssText().length();
    return new ThemeVO(t.getId(), t.getSlug(), t.getName(), t.getDescription(),
        t.getBuiltin() != null && t.getBuiltin() == 1,
        t.getEnabled() != null && t.getEnabled() == 1,
        t.getAssetCount() == null ? 0 : t.getAssetCount(), cssBytes,
        themeMapper.countUsedByArticles(t.getSlug()), t.getCreatedAt());
  }

  private void evictArticleCaches() {
    cache.evictByPrefix("article:");
    cache.evictByPrefix("list:");
  }

  // ---------------- zip 解析与安全校验 ----------------

  private List<ZipItem> unzip(InputStream in) throws Exception {
    List<ZipItem> items = new ArrayList<>();
    long total = 0;
    try (ZipInputStream zis = new ZipInputStream(in)) {
      ZipEntry e;
      while ((e = zis.getNextEntry()) != null) {
        if (e.isDirectory()) continue;
        String path = e.getName().replace('\\', '/');
        if (path.startsWith("/") || path.contains("..") || path.contains(":")) {
          throw new BizException(ErrorCode.INVALID_THEME_PACKAGE, "压缩包包含非法路径: " + path);
        }
        if (items.size() >= MAX_ENTRIES) {
          throw new BizException(ErrorCode.INVALID_THEME_PACKAGE, "压缩包文件数不得超过 " + MAX_ENTRIES);
        }
        String ext = ext(path);
        if (!ALLOWED_EXT.contains(ext)) continue;   // 忽略 README / __MACOSX 等无关文件
        byte[] data = zis.readAllBytes();
        total += data.length;
        if (total > MAX_UNCOMPRESSED) {
          throw new BizException(ErrorCode.THEME_PACKAGE_TOO_LARGE, "解压后内容不得超过 30MB");
        }
        items.add(new ZipItem(ThemeCssProcessor.normalize(path), data));
      }
    }
    if (items.isEmpty()) throw new BizException(ErrorCode.INVALID_THEME_PACKAGE, "压缩包内没有可用资源");
    // Typora 主题包常见一层根目录，去掉公共前缀后 CSS 的 url() 才能正确解析
    String common = commonRoot(items.stream().map(ZipItem::path).toList());
    if (!common.isEmpty()) {
      int len = common.length() + 1;
      return items.stream().map(i -> new ZipItem(i.path().substring(Math.min(len, i.path().length())), i.data())).toList();
    }
    return items;
  }

  private ZipItem pickMainCss(List<ZipItem> items, String slug) {
    List<ZipItem> css = items.stream().filter(i -> i.path().endsWith(".css")).toList();
    if (css.isEmpty()) throw new BizException(ErrorCode.INVALID_THEME_PACKAGE, "压缩包内没有 .css 文件");
    return css.stream().filter(i -> i.path().equalsIgnoreCase(slug + ".css")).findFirst()
        .orElse(css.stream().max(Comparator.comparingInt(i -> i.data().length)).orElseThrow());
  }

  private void validateCss(String css) {
    if (css.length() > MAX_CSS_BYTES) throw new BizException(ErrorCode.INVALID_THEME_PACKAGE, "CSS 不得超过 512KB");
    String low = css.toLowerCase(Locale.ROOT);
    for (String bad : List.of("</style", "<script", "javascript:", "@import", "expression(")) {
      if (low.contains(bad)) {
        throw new BizException(ErrorCode.INVALID_THEME_PACKAGE, "CSS 含不被支持的语句: " + bad);
      }
    }
  }

  private String ext(String path) {
    int i = path.lastIndexOf('.');
    return i < 0 ? "" : path.substring(i + 1).toLowerCase(Locale.ROOT);
  }

  private String parentDir(String path) {
    int i = path.lastIndexOf('/');
    return i < 0 ? "" : path.substring(0, i);
  }

  private String commonRoot(List<String> paths) {
    if (paths.isEmpty()) return "";
    List<String> segs = Arrays.asList(paths.get(0).split("/"));
    String common = "";
    for (int i = 0; i < segs.size() - 1; i++) {
      final int idx = i;
      final String cand = segs.get(i);
      boolean all = paths.stream().allMatch(p -> {
        String[] a = p.split("/");
        return a.length > idx + 1 && a[idx].equals(cand);
      });
      if (!all) break;
      common = common.isEmpty() ? cand : common + "/" + cand;
    }
    return common;
  }

  private String contentType(String path) {
    String ext = ext(path);
    return switch (ext) {
      case "css" -> "text/css; charset=utf-8";
      case "svg" -> "image/svg+xml";
      case "woff" -> "font/woff"; case "woff2" -> "font/woff2";
      case "ttf" -> "font/ttf"; case "eot" -> "application/vnd.ms-fontobject";
      case "otf" -> "font/otf";
      case "png", "jpg", "jpeg", "gif", "webp", "ico" -> "image/" + (ext.equals("jpg") ? "jpeg" : ext);
      default -> "application/octet-stream";
    };
  }

  private void ensureBucket() throws Exception {
    if (!minio.bucketExists(BucketExistsArgs.builder().bucket(bucket).build())) {
      minio.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
      String policy = "{\"Version\":\"2012-10-17\",\"Statement\":[{\"Effect\":\"Allow\","
          + "\"Principal\":{\"AWS\":[\"*\"]},\"Action\":[\"s3:GetObject\"],"
          + "\"Resource\":[\"arn:aws:s3:::" + bucket + "/*\"]}]}";
      minio.setBucketPolicy(SetBucketPolicyArgs.builder().bucket(bucket).config(policy).build());
    }
  }
}
