package tech.blog.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tech.blog.domain.dto.TagVO;
import tech.blog.domain.entity.Tag;
import tech.blog.mapper.TagMapper;

import java.util.List;

/** 前台标签聚合：供首页 chips 与归档筛选使用 */
@Service
@RequiredArgsConstructor
public class TagService {
  private final TagMapper tagMapper;

  public List<TagVO> listPublic() {
    return tagMapper.selectList(new LambdaQueryWrapper<Tag>().orderByAsc(Tag::getId))
        .stream()
        .map(t -> new TagVO(t.getId(), t.getName(), t.getSlug()))
        .toList();
  }
}
