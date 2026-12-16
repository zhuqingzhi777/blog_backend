package tech.blog.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.blog.common.BizException;
import tech.blog.common.ErrorCode;
import tech.blog.domain.dto.CategorySaveReq;
import tech.blog.domain.dto.CategoryVO;
import tech.blog.domain.entity.Category;
import tech.blog.mapper.ArticleMapper;
import tech.blog.mapper.CategoryMapper;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CategoryService {
  private final CategoryMapper categoryMapper;
  private final ArticleMapper articleMapper;
  private final CacheService cache;

  public List<CategoryVO> listPublic() {
    return categoryMapper.selectList(new LambdaQueryWrapper<Category>()
            .orderByAsc(Category::getSort).orderByAsc(Category::getId))
        .stream()
        .map(c -> new CategoryVO(c.getId(), c.getName(), c.getSlug(), c.getSort(),
            articleMapper.countPublishedByCategory(c.getId())))
        .toList();
  }

  @Transactional
  public CategoryVO create(CategorySaveReq req) {
    if (categoryMapper.selectCount(new LambdaQueryWrapper<Category>()
        .eq(Category::getSlug, req.slug())) > 0) {
      throw new BizException(ErrorCode.BAD_REQUEST, "slug 已存在");
    }
    Category c = new Category();
    c.setName(req.name()); c.setSlug(req.slug()); c.setSort(req.sort() == null ? 0 : req.sort());
    categoryMapper.insert(c);
    cache.evictByPrefix("list:");
    return new CategoryVO(c.getId(), c.getName(), c.getSlug(), c.getSort(), 0L);
  }

  @Transactional
  public CategoryVO update(Long id, CategorySaveReq req) {
    Category c = categoryMapper.selectById(id);
    if (c == null) throw new BizException(ErrorCode.NOT_FOUND, "分类不存在");
    c.setName(req.name()); c.setSlug(req.slug());
    if (req.sort() != null) c.setSort(req.sort());
    categoryMapper.updateById(c);
    cache.evictByPrefix("list:");
    return new CategoryVO(c.getId(), c.getName(), c.getSlug(), c.getSort(),
        articleMapper.countPublishedByCategory(id));
  }

  @Transactional
  public void delete(Long id) {
    if (categoryMapper.selectById(id) == null) throw new BizException(ErrorCode.NOT_FOUND, "分类不存在");
    if (articleMapper.countByCategory(id) > 0) {
      throw new BizException(ErrorCode.BAD_REQUEST, "该分类下仍有文章，不能删除");
    }
    categoryMapper.deleteById(id);
    cache.evictByPrefix("list:");
  }
}
