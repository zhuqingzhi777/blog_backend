package tech.blog.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Select;
import tech.blog.domain.entity.Theme;

public interface ThemeMapper extends BaseMapper<Theme> {

  @Select("SELECT COUNT(*) FROM articles WHERE theme_slug = #{slug} AND status <> 'DELETED'")
  long countUsedByArticles(String slug);
}
