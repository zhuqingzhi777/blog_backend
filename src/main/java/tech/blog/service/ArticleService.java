package tech.blog.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.DigestUtils;
import tech.blog.common.BizException;
import tech.blog.common.ErrorCode;
import tech.blog.domain.dto.*;
import tech.blog.domain.entity.Article;
import tech.blog.domain.entity.Category;
import tech.blog.domain.entity.Tag;
import tech.blog.domain.entity.Theme;
import tech.blog.domain.enums.ArticleStatus;
import tech.blog.mapper.ArticleMapper;
import tech.blog.mapper.CategoryMapper;
import tech.blog.mapper.TagMapper;
import tech.blog.mapper.ThemeMapper;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ArticleService {
  private final ArticleMapper articleMapper;
  private final CategoryMapper categoryMapper;
  private final TagMapper tagMapper;
  private final ThemeMapper themeMapper;
  private final ArticleStateMachine stateMachine;
  private final CacheService cache;

  // ---------------- 前台只读 ----------------

  public PageVO<ArticleListItemVO> listPublic(String categorySlug, String tagSlug, int page, int size) {
    String cacheKey = "list:" + DigestUtils.md5DigestAsHex(
        (categorySlug + "|" + tagSlug + "|" + page + "|" + size).getBytes(StandardCharsets.UTF_8));
    return cache.getOrLoad(cacheKey, new TypeReference<PageVO<ArticleListItemVO>>() {},
        Duration.ofMinutes(5), () -> doListPublic(categorySlug, tagSlug, page, size));
  }

  private PageVO<ArticleListItemVO> doListPublic(String categorySlug, String tagSlug, int page, int size) {
    LambdaQueryWrapper<Article> w = new LambdaQueryWrapper<Article>()
        .eq(Article::getStatus, ArticleStatus.PUBLISHED.name())
        .orderByDesc(Article::getPublishedAt);
    if (categorySlug != null && !categorySlug.isBlank()) {
      Category c = categoryMapper.selectOne(new LambdaQueryWrapper<Category>()
          .eq(Category::getSlug, categorySlug).last("limit 1"));
      if (c == null) return new PageVO<>(List.of(), 0, page, size);
      w.eq(Article::getCategoryId, c.getId());
    }
    if (tagSlug != null && !tagSlug.isBlank()) {
      Tag t = tagMapper.selectOne(new LambdaQueryWrapper<Tag>()
          .eq(Tag::getSlug, tagSlug).last("limit 1"));
      if (t == null) return new PageVO<>(List.of(), 0, page, size);
      List<Long> ids = articleMapper.selectArticleIdsByTag(t.getId());
      if (ids.isEmpty()) return new PageVO<>(List.of(), 0, page, size);
      w.in(Article::getId, ids);
    }
    IPage<Article> p = articleMapper.selectPage(new Page<>(page, size), w);
    return new PageVO<>(p.getRecords().stream().map(this::toListItem).toList(),
        p.getTotal(), page, size);
  }

  public ArticleDetailVO detailPublic(String slug) {
    return cache.getOrLoad("article:" + slug, new TypeReference<ArticleDetailVO>() {},
        Duration.ofHours(1), () -> {
          Article a = articleMapper.selectOne(new LambdaQueryWrapper<Article>()
              .eq(Article::getSlug, slug).last("limit 1"));
          // 非 PUBLISHED 对外一律 404，避免草稿/撤回内容泄露
          if (a == null || !ArticleStatus.PUBLISHED.name().equals(a.getStatus())) {
            throw new BizException(ErrorCode.NOT_FOUND, "文章不存在");
          }
          return toDetail(a);
        });
  }

  // ---------------- 后台 ----------------

  public PageVO<ArticleAdminVO> listAdmin(String status, int page, int size) {
    LambdaQueryWrapper<Article> w = new LambdaQueryWrapper<Article>()
        .orderByDesc(Article::getUpdatedAt);
    if (status != null && !status.isBlank()) {
      try { w.eq(Article::getStatus, ArticleStatus.valueOf(status.toUpperCase()).name()); }
      catch (IllegalArgumentException e) { throw new BizException(ErrorCode.BAD_REQUEST, "未知状态: " + status); }
    }
    IPage<Article> p = articleMapper.selectPage(new Page<>(page, size), w);
    return new PageVO<>(p.getRecords().stream()
        .map(a -> new ArticleAdminVO(a.getId(), a.getTitle(), a.getSlug(), a.getStatus(),
            a.getVersion(), a.getCategoryId(), a.getPublishedAt(), a.getUpdatedAt()))
        .toList(), p.getTotal(), page, size);
  }

  /** 文章台账：标题关键词 + 更新时间范围 + 状态（逗号分隔多值，草稿箱纳入历史 WITHDRAWN） */
  public PageVO<ArticleLedgerVO> listLedger(String status, String keyword, String from, String to,
                                            int page, int size) {
    LambdaQueryWrapper<Article> w = new LambdaQueryWrapper<Article>()
        .orderByDesc(Article::getUpdatedAt);
    List<String> statuses = parseStatuses(status);
    if (!statuses.isEmpty()) w.in(Article::getStatus, statuses);
    if (keyword != null && !keyword.isBlank()) w.like(Article::getTitle, keyword.trim());
    LocalDateTime fromDt = parseDateBound(from, false);
    LocalDateTime toDt = parseDateBound(to, true);
    if (fromDt != null) w.ge(Article::getUpdatedAt, fromDt);
    if (toDt != null) w.le(Article::getUpdatedAt, toDt);
    IPage<Article> p = articleMapper.selectPage(new Page<>(page, size), w);
    return new PageVO<>(p.getRecords().stream().map(this::toLedger).toList(),
        p.getTotal(), page, size);
  }

  private List<String> parseStatuses(String raw) {
    if (raw == null || raw.isBlank()) return List.of();
    List<String> out = new ArrayList<>();
    for (String s : raw.split(",")) {
      if (s.isBlank()) continue;
      try { out.add(ArticleStatus.valueOf(s.trim().toUpperCase(Locale.ROOT)).name()); }
      catch (IllegalArgumentException e) { throw new BizException(ErrorCode.BAD_REQUEST, "未知状态: " + s); }
    }
    return out;
  }

  private LocalDateTime parseDateBound(String s, boolean endOfDay) {
    if (s == null || s.isBlank()) return null;
    try {
      LocalDate d = LocalDate.parse(s.trim());
      return endOfDay ? d.atTime(23, 59, 59, 999_000_000) : d.atStartOfDay();
    } catch (java.time.format.DateTimeParseException e) {
      throw new BizException(ErrorCode.BAD_REQUEST, "日期格式应为 yyyy-MM-dd");
    }
  }

  public ArticleDetailVO detailAdmin(Long id) {
    return toDetail(require(id));
  }

  @Transactional
  public ArticleDetailVO create(ArticleSaveReq req, Long authorId) {
    if (categoryMapper.selectById(req.categoryId()) == null) {
      throw new BizException(ErrorCode.BAD_REQUEST, "分类不存在");
    }
    Article a = new Article();
    a.setSlug(uniqueSlug(slugify(req.title()), null));
    applyContent(a, req);
    a.setAuthorId(authorId);
    a.setStatus(ArticleStatus.DRAFT.name());
    a.setVersion(0);
    articleMapper.insert(a);
    replaceTags(a.getId(), req.tagIds());
    invalidateAll(a.getSlug());
    return toDetail(a);
  }

  /** 只改内容；status 由独立迁移接口驱动（SRS §3.2），Controller 层拦截 status 字段 */
  @Transactional
  public ArticleDetailVO update(Long id, ArticleSaveReq req) {
    Article a = require(id);
    if (ArticleStatus.DELETED.name().equals(a.getStatus())) {
      throw new BizException(ErrorCode.ILLEGAL_TRANSITION, "已删除文章不可编辑");
    }
    if (req.version() != null && !req.version().equals(a.getVersion())) {
      throw new BizException(ErrorCode.CONCURRENT_MODIFICATION, "文章已被其他编辑修改，请刷新");
    }
    if (categoryMapper.selectById(req.categoryId()) == null) {
      throw new BizException(ErrorCode.BAD_REQUEST, "分类不存在");
    }
    String oldSlug = a.getSlug();
    applyContent(a, req);
    a.setVersion(a.getVersion() == null ? 1 : a.getVersion() + 1);
    articleMapper.updateById(a);
    replaceTags(a.getId(), req.tagIds());
    invalidateAll(oldSlug);
    invalidateAll(a.getSlug());
    return toDetail(a);
  }

  @Transactional
  public ArticleDetailVO transition(Long id, String event) {
    Article a = require(id);
    ArticleStatus from = ArticleStatus.valueOf(a.getStatus());
    stateMachine.check(event, from);
    ArticleStatus to = stateMachine.target(event);
    // 封面必填：发布前必须上传（草稿/撤回阶段允许空，避免写作被卡在第一步）
    if (to == ArticleStatus.PUBLISHED && (a.getCoverKey() == null || a.getCoverKey().isBlank())) {
      throw new BizException(ErrorCode.COVER_REQUIRED, "发布前必须上传封面图");
    }
    a.setStatus(to.name());
    if (to == ArticleStatus.PUBLISHED) a.setPublishedAt(LocalDateTime.now());
    if (to == ArticleStatus.WITHDRAWN) a.setWithdrawnAt(LocalDateTime.now());
    a.setVersion(a.getVersion() == null ? 1 : a.getVersion() + 1);
    articleMapper.updateById(a);
    invalidateAll(a.getSlug());
    return toDetail(a);
  }

  /** 彻底删除：仅已删除状态的记录可执行，先摘除标签关联再删主表行 */
  @Transactional
  public void purge(Long id) {
    Article a = require(id);
    if (!ArticleStatus.DELETED.name().equals(a.getStatus())) {
      throw new BizException(ErrorCode.ILLEGAL_TRANSITION, "仅已删除的文章可彻底删除");
    }
    articleMapper.deleteTags(id);
    articleMapper.deleteById(id);
    invalidateAll(a.getSlug());
  }

  private void applyContent(Article a, ArticleSaveReq req) {
    a.setTitle(req.title());
    a.setSummary(req.summary() == null ? "" : req.summary());
    a.setContentMd(req.contentMd());
    a.setCoverKey(req.coverKey());
    String ts = req.themeSlug() == null ? null : req.themeSlug().trim();
    if (ts != null && !ts.isEmpty()) {
      Theme t = themeMapper.selectOne(new LambdaQueryWrapper<Theme>()
          .eq(Theme::getSlug, ts).last("limit 1"));
      if (t == null || t.getEnabled() == null || t.getEnabled() != 1) {
        throw new BizException(ErrorCode.BAD_REQUEST, "所选风格不存在或已停用");
      }
    }
    a.setThemeSlug(ts == null || ts.isEmpty() ? null : ts);
    a.setCategoryId(req.categoryId());
  }

  private void replaceTags(Long articleId, List<Long> tagIds) {
    articleMapper.deleteTags(articleId);
    if (tagIds == null || tagIds.isEmpty()) return;
    List<Long> valid = tagMapper.selectBatchIds(tagIds).stream().map(Tag::getId).toList();
    if (!valid.isEmpty()) articleMapper.insertTags(articleId, valid);
  }

  private Article require(Long id) {
    Article a = articleMapper.selectById(id);
    if (a == null) throw new BizException(ErrorCode.NOT_FOUND, "文章不存在");
    return a;
  }

  private void invalidateAll(String slug) {
    cache.evict("article:" + slug);
    cache.evictByPrefix("list:");
  }

  private String slugify(String title) {
    String s = title.toLowerCase(Locale.ROOT).trim()
        .replaceAll("[^\\p{L}\\p{N}]+", "-").replaceAll("^-+|-+$", "");
    return s.isEmpty() ? "article-" + UUID.randomUUID().toString().substring(0, 8) : s;
  }

  private String uniqueSlug(String base, Long selfId) {
    String candidate = base;
    int n = 1;
    while (true) {
      Long id = selfId;
      Article exists = articleMapper.selectOne(new LambdaQueryWrapper<Article>()
          .eq(Article::getSlug, candidate).last("limit 1"));
      if (exists == null || (id != null && exists.getId().equals(id))) return candidate;
      candidate = base + "-" + (++n);
    }
  }

  // ---------------- VO 组装 ----------------

  private ArticleListItemVO toListItem(Article a) {
    return new ArticleListItemVO(a.getId(), a.getTitle(), a.getSlug(), a.getSummary(),
        a.getCoverKey(), toCategoryVO(a.getCategoryId()), toTagVOs(a.getId()),
        a.getPublishedAt(), a.getUpdatedAt());
  }

  private ArticleLedgerVO toLedger(Article a) {
    return new ArticleLedgerVO(a.getId(), a.getTitle(), a.getSlug(), a.getStatus(),
        a.getVersion(), toCategoryVO(a.getCategoryId()), toTagVOs(a.getId()),
        a.getPublishedAt(), a.getCreatedAt(), a.getUpdatedAt());
  }

  private ArticleDetailVO toDetail(Article a) {
    return new ArticleDetailVO(a.getId(), a.getTitle(), a.getSlug(), a.getSummary(),
        a.getCoverKey(), toCategoryVO(a.getCategoryId()), toTagVOs(a.getId()),
        a.getContentMd(), a.getStatus(), a.getVersion(), enabledThemeSlug(a.getThemeSlug()),
        a.getPublishedAt(), a.getUpdatedAt());
  }

  /** 主题被停用/删除后，公开详情不再返回该 slug，前端直接按站点默认风格渲染 */
  private String enabledThemeSlug(String slug) {
    if (slug == null || slug.isBlank()) return null;
    Theme t = themeMapper.selectOne(new LambdaQueryWrapper<Theme>()
        .eq(Theme::getSlug, slug).last("limit 1"));
    return (t != null && t.getEnabled() != null && t.getEnabled() == 1) ? slug : null;
  }

  private CategoryVO toCategoryVO(Long id) {
    Category c = categoryMapper.selectById(id);
    return c == null ? null
        : new CategoryVO(c.getId(), c.getName(), c.getSlug(), c.getSort(), null);
  }

  private List<TagVO> toTagVOs(Long articleId) {
    List<Long> ids = articleMapper.selectTagIds(articleId);
    if (ids.isEmpty()) return List.of();
    return tagMapper.selectBatchIds(ids).stream()
        .map(t -> new TagVO(t.getId(), t.getName(), t.getSlug())).toList();
  }
}
