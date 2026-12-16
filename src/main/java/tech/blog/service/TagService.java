package tech.blog.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.blog.common.BizException;
import tech.blog.common.ErrorCode;
import tech.blog.domain.dto.TagAdminVO;
import tech.blog.domain.dto.TagSaveReq;
import tech.blog.domain.dto.TagVO;
import tech.blog.domain.entity.Tag;
import tech.blog.mapper.ArticleMapper;
import tech.blog.mapper.TagMapper;

import java.util.List;

/** 标签：前台聚合 + 分类管理模块的增删改查 */
@Service
@RequiredArgsConstructor
public class TagService {
  private final TagMapper tagMapper;
  private final ArticleMapper articleMapper;
  private final CacheService cache;

  public List<TagVO> listPublic() {
    return tagMapper.selectList(new LambdaQueryWrapper<Tag>().orderByAsc(Tag::getId))
        .stream().map(t -> new TagVO(t.getId(), t.getName(), t.getSlug())).toList();
  }

  public List<TagAdminVO> listAdmin() {
    return tagMapper.selectList(new LambdaQueryWrapper<Tag>().orderByAsc(Tag::getId))
        .stream()
        .map(t -> new TagAdminVO(t.getId(), t.getName(), t.getSlug(), articleMapper.countByTag(t.getId())))
        .toList();
  }

  @Transactional
  public TagAdminVO create(TagSaveReq req) {
    checkConflict(req.name(), req.slug(), null);
    Tag t = new Tag();
    t.setName(req.name().trim()); t.setSlug(req.slug().trim());
    tagMapper.insert(t);
    evict();
    return new TagAdminVO(t.getId(), t.getName(), t.getSlug(), 0L);
  }

  @Transactional
  public TagAdminVO update(Long id, TagSaveReq req) {
    Tag t = require(id);
    checkConflict(req.name(), req.slug(), id);
    t.setName(req.name().trim()); t.setSlug(req.slug().trim());
    tagMapper.updateById(t);
    evict();
    return new TagAdminVO(t.getId(), t.getName(), t.getSlug(), articleMapper.countByTag(id));
  }

  /** 删除标签时先摘除 article_tags 关联（文章本身不动），避免 FK 约束导致 500 */
  @Transactional
  public void delete(Long id) {
    require(id);
    articleMapper.deleteTagLinks(id);
    tagMapper.deleteById(id);
    evict();
  }

  private void checkConflict(String name, String slug, Long selfId) {
    Tag byName = tagMapper.selectOne(new LambdaQueryWrapper<Tag>().eq(Tag::getName, name.trim()).last("limit 1"));
    if (byName != null && !byName.getId().equals(selfId)) throw new BizException(ErrorCode.BAD_REQUEST, "标签名已存在");
    Tag bySlug = tagMapper.selectOne(new LambdaQueryWrapper<Tag>().eq(Tag::getSlug, slug.trim()).last("limit 1"));
    if (bySlug != null && !bySlug.getId().equals(selfId)) throw new BizException(ErrorCode.BAD_REQUEST, "标签 slug 已存在");
  }

  private Tag require(Long id) {
    Tag t = tagMapper.selectById(id);
    if (t == null) throw new BizException(ErrorCode.NOT_FOUND, "标签不存在");
    return t;
  }

  private void evict() { cache.evictByPrefix("list:"); cache.evictByPrefix("article:"); }
}
