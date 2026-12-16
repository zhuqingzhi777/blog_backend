package tech.blog.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import tech.blog.domain.entity.Article;

import java.util.List;

public interface ArticleMapper extends BaseMapper<Article> {

  @Select("SELECT tag_id FROM article_tags WHERE article_id = #{articleId}")
  List<Long> selectTagIds(@Param("articleId") Long articleId);

  @Select("SELECT article_id FROM article_tags WHERE tag_id = #{tagId}")
  List<Long> selectArticleIdsByTag(@Param("tagId") Long tagId);

  @Insert("<script>" +
      "INSERT INTO article_tags(article_id, tag_id) VALUES " +
      "<foreach collection='tagIds' item='t' separator=','>(#{articleId}, #{t})</foreach>" +
      "</script>")
  int insertTags(@Param("articleId") Long articleId, @Param("tagIds") List<Long> tagIds);

  @Delete("DELETE FROM article_tags WHERE article_id = #{articleId}")
  int deleteTags(@Param("articleId") Long articleId);

  /** 标签删除时先摘除关联，避免 FK 约束；文章本身不受影响 */
  @Delete("DELETE FROM article_tags WHERE tag_id = #{tagId}")
  int deleteTagLinks(@Param("tagId") Long tagId);

  /** 主题删除时把引用它的文章回退到站点默认样式 */
  @org.apache.ibatis.annotations.Update("UPDATE articles SET theme_slug = NULL WHERE theme_slug = #{slug}")
  int clearTheme(@Param("slug") String slug);

  @Select("SELECT COUNT(*) FROM articles WHERE category_id = #{categoryId} AND status <> 'DELETED'")
  long countByCategory(@Param("categoryId") Long categoryId);

  @Select("SELECT COUNT(*) FROM articles WHERE status = 'PUBLISHED' AND category_id = #{categoryId}")
  long countPublishedByCategory(@Param("categoryId") Long categoryId);

  @Select("SELECT COUNT(*) FROM article_tags WHERE tag_id = #{tagId}")
  long countByTag(@Param("tagId") Long tagId);
}
