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