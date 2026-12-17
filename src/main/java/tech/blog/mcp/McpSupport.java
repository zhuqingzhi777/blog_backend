package tech.blog.mcp;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tech.blog.common.BizException;
import tech.blog.common.ErrorCode;
import tech.blog.common.Result;
import tech.blog.domain.entity.User;
import tech.blog.mapper.UserMapper;

import java.util.Base64;
import java.util.List;
import java.util.function.Supplier;

/** MCP 工具共用：统一 JSON 返回、业务异常翻译、作者账号解析 */
@Component
@RequiredArgsConstructor
public class McpSupport {
    private final ObjectMapper mapper;
    private final UserMapper userMapper;

    /** 统一包 Result.ok，模型读到的是 {code:0,message:"ok",data:...} */
    public String ok(Object data) { return write(Result.ok(data)); }

    /** BizException 翻成可读错误码，而不是把 500 堆栈丢给模型 */
    public String fail(BizException e) {
        return write(Result.fail(e.getErrorCode(), e.getMessage()));
    }

    /** 所有工具的统一入口：业务异常转成 JSON，不要往外抛 */
    public String call(Supplier<String> action) {
        try { return action.get(); }
        catch (BizException e) { return fail(e); }
    }

    /** 会话内上传上限 10MiB（base64 后约 13.3MiB，nginx /mcp 放行 16m） */
    public static final long MAX_SESSION_BYTES = 10L * 1024 * 1024;
    private static final int MAX_BASE64_CHARS = 14 * 1024 * 1024;

    /**
     * MCP 会话里传来的文件内容解码：兼容 data URI 前缀与换行空白，超限时抛业务 41300。
     * 二进制不能进 JSON-RPC arguments，所以封面/插图走 base64 文本参数。
     */
    public byte[] decodeBase64(String raw) {
        if (raw == null || raw.isBlank()) throw new BizException(ErrorCode.BAD_REQUEST, "文件内容为空");
        String s = raw.trim();
        int comma = s.indexOf(',');
        if (s.startsWith("data:") && comma > 0 && comma < 100) s = s.substring(comma + 1);
        s = s.replaceAll("\\s", "");
        if (s.length() > MAX_BASE64_CHARS) {
            throw new BizException(ErrorCode.PAYLOAD_TOO_LARGE, "会话上传不得超过 10MB");
        }
        final String payload = s;
        byte[] bytes;
        try { bytes = Base64.getDecoder().decode(payload); }
        catch (IllegalArgumentException e) { throw new BizException(ErrorCode.BAD_REQUEST, "base64 编码不合法"); }
        if (bytes.length == 0 || bytes.length > MAX_SESSION_BYTES) {
            throw new BizException(ErrorCode.PAYLOAD_TOO_LARGE, "会话上传不得超过 10MB");
        }
        return bytes;
    }

    /** 单账户博客：取唯一作者 id，供 create() 使用 */
    public Long authorId() {
        List<User> users = userMapper.selectList(null);
        if (users.isEmpty()) {
            throw new BizException(ErrorCode.INTERNAL, "本地库尚无作者账号，请执行教程第 0 步的 INSERT");
        }
        return users.get(0).getId();
    }

    private String write(Object value) {
        try { return mapper.writeValueAsString(value); }
        catch (JsonProcessingException e) { throw new IllegalStateException(e); }
    }
}