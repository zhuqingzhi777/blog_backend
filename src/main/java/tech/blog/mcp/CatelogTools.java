package tech.blog.mcp;

import lombok.RequiredArgsConstructor;
import org.springaicommunity.mcp.annotation.McpTool;
import org.springaicommunity.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;
import tech.blog.service.ArticleService;
import tech.blog.service.CategoryService;
import tech.blog.service.TagService;

@Component
@RequiredArgsConstructor
public class CatelogTools {
    private final CategoryService categoryService;
    private final TagService tagService;
    private final ArticleService articleService;
    private final McpSupport support;

    @McpTool(name = "list_categories", description = "列出全部分类：id、name、slug、已发布文章数。创建文章前先调用它取 categoryId")
    public String listCategories() {
        return support.call(() -> support.ok(categoryService.listPublic()));
    }

    @McpTool(name = "list_tags", description = "列出全部标签：id、name、slug、文章数")
    public String listTags() {
        return support.call(() -> support.ok(tagService.listAdmin()));
    }

    @McpTool(name = "list_articles", description = "文章台账：支持状态、标题关键词与分页，返回 id/title/slug/status/分类/标签/时间")
    public String listArticles(
            @McpToolParam(description = "状态：DRAFT、PUBLISHED、DELETED、WITHDRAWN，多个用英文逗号；留空查全部", required = false) String status,
            @McpToolParam(description = "标题关键词，留空不过滤", required = false) String keyword,
            @McpToolParam(description = "页码，默认 1", required = false) Integer page,
            @McpToolParam(description = "每页条数，默认 10，上限 50", required = false) Integer size) {
        return support.call(() -> support.ok(articleService.listLedger(
                status, keyword, null, null,
                page == null ? 1 : Math.max(page, 1),
                size == null ? 10 : Math.min(Math.max(size, 1), 50))));
    }

    @McpTool(name = "get_article", description = "按 id 读取文章详情，含 Markdown 正文、封面对象键、分类、标签与 version")
    public String getArticle(
            @McpToolParam(description = "文章 id", required = true) Long id) {
        return support.call(() -> support.ok(articleService.detailAdmin(id)));
    }
}