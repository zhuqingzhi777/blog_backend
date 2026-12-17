package tech.blog.mcp;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/** 只保护 /mcp：由 SecurityConfig 手动 new 并加入过滤器链，避免被 Boot 重复注册 */
public class McpApiKeyFilter extends OncePerRequestFilter {
    private final String apiKey;

    public McpApiKeyFilter(String apiKey) { this.apiKey = apiKey; }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        if (!request.getRequestURI().startsWith("/mcp")) { chain.doFilter(request, response); return; }
        if (apiKey == null || apiKey.isBlank() || !apiKey.equals(request.getHeader("X-MCP-Key"))) {
            response.setStatus(401);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"code\":40100,\"message\":\"MCP API-Key 无效\"}");
            return;
        }
        chain.doFilter(request, response);
    }
}