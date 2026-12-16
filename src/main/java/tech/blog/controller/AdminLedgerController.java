package tech.blog.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tech.blog.common.Result;
import tech.blog.domain.dto.ArticleLedgerVO;
import tech.blog.domain.dto.PageVO;
import tech.blog.service.ArticleService;

/** 文章台账：把写作台里的状态筛选与列表抽成独立查询，支持关键词、时间范围与状态过滤 */
@RestController
@RequestMapping("/api/admin/ledger")
@RequiredArgsConstructor
public class AdminLedgerController {
  private final ArticleService articleService;

  @GetMapping
  public Result<PageVO<ArticleLedgerVO>> ledger(
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String keyword,
      @RequestParam(required = false) String from,
      @RequestParam(required = false) String to,
      @RequestParam(defaultValue = "1") int page,
      @RequestParam(defaultValue = "10") int size) {
    return Result.ok(articleService.listLedger(status, keyword, from, to, page, size));
  }
}
