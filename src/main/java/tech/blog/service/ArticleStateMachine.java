package tech.blog.service;

import org.springframework.stereotype.Component;
import tech.blog.common.BizException;
import tech.blog.common.ErrorCode;
import tech.blog.domain.enums.ArticleStatus;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * 文章状态迁移矩阵（SRS §3.2 / 详细设计 §2.1 的代码化）。
 * 状态必须由独立迁移接口驱动，禁止通用 PUT 修改 status；非法迁移 40900。
 */
@Component
public class ArticleStateMachine {

  private static final Map<String, Set<ArticleStatus>> ALLOWED_FROM = Map.of(
      "publish",      EnumSet.of(ArticleStatus.DRAFT, ArticleStatus.WITHDRAWN),
      "withdraw",     EnumSet.of(ArticleStatus.PUBLISHED),
      "revertDraft",  EnumSet.of(ArticleStatus.PUBLISHED, ArticleStatus.WITHDRAWN),
      "deleteArticle", EnumSet.of(ArticleStatus.DRAFT, ArticleStatus.WITHDRAWN));

  private static final Map<String, ArticleStatus> TARGET = Map.of(
      "publish",      ArticleStatus.PUBLISHED,
      "withdraw",     ArticleStatus.WITHDRAWN,
      "revertDraft",  ArticleStatus.DRAFT,
      "deleteArticle", ArticleStatus.DELETED);

  public ArticleStatus target(String event) {
    ArticleStatus to = TARGET.get(event);
    if (to == null) throw new BizException(ErrorCode.BAD_REQUEST, "未知状态事件: " + event);
    return to;
  }

  public void check(String event, ArticleStatus from) {
    if (!ALLOWED_FROM.getOrDefault(event, Set.of()).contains(from)) {
      throw new BizException(ErrorCode.ILLEGAL_TRANSITION,
          "不允许的迁移: " + from + " --" + event + "--> " + TARGET.get(event));
    }
  }
}
