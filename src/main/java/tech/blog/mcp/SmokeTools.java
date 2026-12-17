package tech.blog.mcp;

import lombok.RequiredArgsConstructor;
import org.springaicommunity.mcp.annotation.McpTool;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class SmokeTools {
    private final McpSupport support;

    @McpTool(name = "ping", description = "检查 StackNote MCP Server 是否可用，返回服务名与版本")
    public String ping() {
        return support.ok(Map.of("service", "stacknote-mcp", "version", "1.0.0"));
    }
}