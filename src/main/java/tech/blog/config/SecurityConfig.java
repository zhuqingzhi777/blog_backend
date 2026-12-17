package tech.blog.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import tech.blog.common.ErrorCode;
import tech.blog.common.Result;
import tech.blog.mcp.McpApiKeyFilter;
import tech.blog.security.JwtAuthFilter;

@Configuration
@RequiredArgsConstructor
public class SecurityConfig {
    private final JwtAuthFilter jwtAuthFilter;
    private final ObjectMapper mapper;

    @Value("${blog.mcp.enabled:false}") private boolean mcpEnabled;
    @Value("${blog.mcp.api-key:}") private String mcpApiKey;

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        HttpSecurity secured = http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> {
                    a.requestMatchers(HttpMethod.POST, "/api/admin/login").permitAll()
                            .requestMatchers("/api/admin/**").authenticated()
                            .requestMatchers(HttpMethod.GET, "/api/**").permitAll();
                    if (mcpEnabled) a.requestMatchers("/mcp", "/mcp/**").permitAll();
                    a.anyRequest().denyAll();
                })
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((req, res, ex) -> write(res, ErrorCode.UNAUTHORIZED))
                        .accessDeniedHandler((req, res, ex) -> write(res, ErrorCode.FORBIDDEN)))
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
        if (mcpEnabled) {
            secured.addFilterBefore(new McpApiKeyFilter(mcpApiKey), UsernamePasswordAuthenticationFilter.class);
        }
        return secured.build();
    }

    private void write(jakarta.servlet.http.HttpServletResponse res, ErrorCode code) throws java.io.IOException {
        res.setStatus(code.getHttp());
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding("UTF-8");
        res.getWriter().write(mapper.writeValueAsString(Result.fail(code, code.name())));
    }

    @Bean
    PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(12); }
}