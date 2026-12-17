package tech.blog.mcp;

import lombok.RequiredArgsConstructor;
import org.springaicommunity.mcp.annotation.McpTool;
import org.springaicommunity.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;
import tech.blog.common.BizException;
import tech.blog.common.ErrorCode;
import tech.blog.service.UploadService;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Component
@RequiredArgsConstructor
public class MediaTools {
    private final UploadService uploadService;
    private final McpSupport support;
    private static final long MAX = 100L * 1024 * 1024;

    @McpTool(name = "upload_media_from_url",
            description = "从 http(s) URL 拉取图片/视频转存到 MinIO，返回 {url, objectKey}；支持 jpg/png/webp/gif/mp4/m4v/mov/webm/ogv/ogg，最大 100MB")
    public String uploadFromUrl(
            @McpToolParam(description = "图片或视频的 http/https 地址", required = true) String url,
            @McpToolParam(description = "文件名（含正确扩展名），如 cover.png；留空则从 URL 推断", required = false) String filename) {
        return support.call(() -> {
            URI uri;
            try { uri = URI.create(url); }
            catch (IllegalArgumentException e) { throw new BizException(ErrorCode.BAD_REQUEST, "URL 不合法"); }
            String host = uri.getHost();
            if (host == null || !(url.startsWith("http://") || url.startsWith("https://"))) {
                throw new BizException(ErrorCode.BAD_REQUEST, "只支持 http/https 地址");
            }
            // SSRF 最小防护：本地开发禁止环回与私有网段；生产应改白名单
            if (host.equals("localhost") || host.equals("127.0.0.1") || host.startsWith("10.")
                    || host.startsWith("192.168.") || host.startsWith("172.16.")) {
                throw new BizException(ErrorCode.BAD_REQUEST, "不允许访问内网地址");
            }
            byte[] bytes;
            try {
                HttpClient client = HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(5))
                        .followRedirects(HttpClient.Redirect.NORMAL).build();
                HttpRequest req = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(30)).GET().build();
                HttpResponse<byte[]> resp = client.send(req, HttpResponse.BodyHandlers.ofByteArray());
                if (resp.statusCode() / 100 != 2) {
                    throw new BizException(ErrorCode.BAD_REQUEST, "远端返回 HTTP " + resp.statusCode());
                }
                bytes = resp.body();
            } catch (java.io.IOException | InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new BizException(ErrorCode.BAD_REQUEST, "拉取远端图片失败: " + e.getMessage());
            }
            if (bytes.length == 0 || bytes.length > MAX) {
                throw new BizException(ErrorCode.PAYLOAD_TOO_LARGE, "文件不得超过 100MB");
            }
            String name = filename == null || filename.isBlank() ? guessName(uri.getPath()) : filename;
            return support.ok(uploadService.store(bytes, name));
        });
    }

    @McpTool(name = "upload_media_base64",
            description = "在 MCP 会话里直接上传图片/视频：传文件内容的 base64 与文件名（含扩展名），无需公网 URL，返回 {url, objectKey}；可直接把 url 写进 Markdown 正文，或用 set_cover 设为封面。最大 10MB，类型与魔数校验同 upload_media_from_url")
    public String uploadBase64(
            @McpToolParam(description = "文件内容 base64 编码，可带 data:image/png;base64, 前缀", required = true) String contentBase64,
            @McpToolParam(description = "文件名（含正确扩展名），如 cover.png", required = true) String filename) {
        return support.call(() -> support.ok(
                uploadService.store(support.decodeBase64(contentBase64), filename)));
    }

    private static String guessName(String path) {
        String tail = path == null ? "" : path.substring(path.lastIndexOf('/') + 1);
        int dot = tail.lastIndexOf('.');
        return (dot > 0 && dot < tail.length() - 1 && tail.length() - dot <= 6) ? tail : "image.png";
    }
}