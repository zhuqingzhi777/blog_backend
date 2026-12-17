package tech.blog.mcp;

import lombok.RequiredArgsConstructor;
import org.springaicommunity.mcp.annotation.McpTool;
import org.springaicommunity.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;
import tech.blog.domain.dto.ArticleDetailVO;
import tech.blog.domain.dto.ArticleSaveReq;
import tech.blog.domain.dto.TagVO;
import tech.blog.domain.dto.UploadVO;
import tech.blog.service.ArticleService;
import tech.blog.service.UploadService;

import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class ArticleTools {
    private final ArticleService articleService;
    private final UploadService uploadService;
    private final McpSupport support;

    @McpTool(name = "create_draft", description = "创建草稿并返回详情。必须先 list_categories 取 categoryId；封面可随后用 set_cover 设置")
    public String createDraft(
            @McpToolParam(description = "文章标题，最多 200 字", required = true) String title,
            @McpToolParam(description = "Markdown 正文，图片用 /media/ 开头的地址", required = true) String contentMd,
            @McpToolParam(description = "分类 id", required = true) Long categoryId,
            @McpToolParam(description = "摘要，最多 500 字", required = false) String summary,
            @McpToolParam(description = "标签 id，多个用英文逗号分隔，如 1,2", required = false) String tagIds,
            @McpToolParam(description = "封面对象键（upload_media_from_url 返回的 objectKey）", required = false) String coverKey,
            @McpToolParam(description = "风格 slug，留空用站点默认风格", required = false) String themeSlug) {
        return support.call(() -> {
            ArticleSaveReq req = new ArticleSaveReq(title, null,
                    summary == null ? "" : summary, contentMd,
                    blankToNull(coverKey), blankToNull(themeSlug), categoryId, parseIds(tagIds), null);
            return support.ok(articleService.create(req, support.authorId()));
        });
    }

    @McpTool(name = "patch_article", description = "增量修改文章：只传要改的字段，其余保持原值。已删除文章不可编辑；version 用于并发校验")
    public String patchArticle(
            @McpToolParam(description = "文章 id", required = true) Long id,
            @McpToolParam(description = "新标题", required = false) String title,
            @McpToolParam(description = "新 Markdown 正文", required = false) String contentMd,
            @McpToolParam(description = "新摘要", required = false) String summary,
            @McpToolParam(description = "新分类 id", required = false) Long categoryId,
            @McpToolParam(description = "新标签 id 列表（逗号分隔），传空字符串表示清空标签", required = false) String tagIds,
            @McpToolParam(description = "封面对象键", required = false) String coverKey,
            @McpToolParam(description = "风格 slug，传空字符串表示取消风格", required = false) String themeSlug,
            @McpToolParam(description = "期望的当前 version，来自 get_article；不传则不校验", required = false) Integer version) {
        return support.call(() -> support.ok(applyPatch(id, title, contentMd, summary,
                categoryId, tagIds, coverKey, themeSlug, version)));
    }

    @McpTool(name = "set_cover", description = "把已上传的对象键设为文章封面；发布前必须设置封面")
    public String setCover(
            @McpToolParam(description = "文章 id", required = true) Long id,
            @McpToolParam(description = "upload_media_from_url 返回的 objectKey", required = true) String objectKey) {
        return support.call(() -> support.ok(applyPatch(id, null, null, null,
                null, null, objectKey, null, null)));
    }

    @McpTool(name = "set_cover_from_base64",
            description = "通过 MCP 会话直接上传封面图并一步设为文章封面：传文章 id + 图片 base64 + 文件名，返回文章详情。无需公网 URL；发布前必须用它或 set_cover 设置封面。图片最大 10MB")
    public String setCoverFromBase64(
            @McpToolParam(description = "文章 id", required = true) Long id,
            @McpToolParam(description = "图片内容 base64 编码，可带 data:image/png;base64, 前缀", required = true) String imageBase64,
            @McpToolParam(description = "图片文件名（含正确扩展名），如 cover.png", required = true) String filename) {
        return support.call(() -> {
            UploadVO vo = uploadService.store(support.decodeBase64(imageBase64), filename);
            return support.ok(applyPatch(id, null, null, null,
                    null, null, vo.objectKey(), null, null));
        });
    }

    @McpTool(name = "publish_article", description = "发布草稿/历史撤回文章；需已设置封面，否则返回 42201")
    public String publishArticle(@McpToolParam(description = "文章 id", required = true) Long id) {
        return support.call(() -> support.ok(articleService.transition(id, "publish")));
    }

    @McpTool(name = "withdraw_article", description = "撤回已发布文章，回到草稿箱")
    public String withdrawArticle(@McpToolParam(description = "文章 id", required = true) Long id) {
        return support.call(() -> support.ok(articleService.transition(id, "withdraw")));
    }

    @McpTool(name = "delete_article", description = "标记删除文章，进入已删除台账（软删除，可恢复）")
    public String deleteArticle(@McpToolParam(description = "文章 id", required = true) Long id) {
        return support.call(() -> support.ok(articleService.transition(id, "deleteArticle")));
    }

    @McpTool(name = "restore_article", description = "把已删除的文章恢复到草稿箱")
    public String restoreArticle(@McpToolParam(description = "文章 id", required = true) Long id) {
        return support.call(() -> support.ok(articleService.transition(id, "restore")));
    }

    /** 先读后写：把「补丁」补全成 ArticleSaveReq 要求的全量字段 */
    private ArticleDetailVO applyPatch(Long id, String title, String contentMd, String summary,
                                       Long categoryId, String tagIds, String coverKey,
                                       String themeSlug, Integer version) {
        ArticleDetailVO cur = articleService.detailAdmin(id);
        List<Long> tags = tagIds == null
                ? (cur.tags() == null ? List.of() : cur.tags().stream().map(TagVO::id).toList())
                : parseIds(tagIds);
        ArticleSaveReq req = new ArticleSaveReq(
                title == null ? cur.title() : title,
                null,
                summary == null ? cur.summary() : summary,
                contentMd == null ? cur.contentMd() : contentMd,
                coverKey == null ? cur.coverKey() : blankToNull(coverKey),
                themeSlug == null ? cur.themeSlug() : blankToNull(themeSlug),
                categoryId == null ? (cur.category() == null ? null : cur.category().id()) : categoryId,
                tags, version);
        return articleService.update(id, req);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static List<Long> parseIds(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        List<Long> out = new ArrayList<>();
        for (String p : raw.split(",")) {
            if (!p.isBlank()) out.add(Long.valueOf(p.trim()));
        }
        return out;
    }
}