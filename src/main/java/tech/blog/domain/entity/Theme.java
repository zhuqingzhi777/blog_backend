package tech.blog.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("themes")
public class Theme {
  @TableId(type = IdType.AUTO)
  private Long id;
  private String slug;
  private String name;
  private String description;
  private String cssText;
  private String assetsPrefix;
  private Integer assetCount;
  private Integer builtin;
  private Integer enabled;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;
}
