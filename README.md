# 栈记 StackNote · 博客后端

Spring Boot 3.4 + Java 21 + MyBatis-Plus + Flyway + Spring Security(JWT) + MySQL + Redis + MinIO。

- 前端仓库：[zhuqingzhi777/blog_front](https://github.com/zhuqingzhi777/blog_front)
- 设计基线：`docs/03-架构设计说明书.md`、`docs/04-详细设计-数据库设计与API契约.md`（项目工作区）

## 本机无需 JDK 与 Maven

后端一律走**多阶段 Docker 构建**（`Dockerfile`），构建发生在容器内，满足 NFR-07。

```bash
cp .env.example .env      # 填写口令 hash、JWT 密钥、MinIO 凭证
docker compose up -d --build
docker compose logs -f blog-api
```

## 分层

```
config/      Security / MinIO / Redis 配置
security/    JwtProvider、JwtAuthFilter（Redis 中 jti 可主动失效）
common/      Result<T>、ErrorCode、全局异常处理
domain/      实体与枚举（ArticleStatus）
service/     状态机与业务（ArticleStateMachine）
mapper/      MyBatis-Plus Mapper
```
表结构由 `src/main/resources/db/migration/V1__init.sql` 版本化管理，禁止自动建表。

## 本地 MCP 开发（连本机 Docker 中间件）

后端已内置 Spring AI 1.1.8 的 `spring-ai-starter-mcp-server-webmvc`，
用 Streamable HTTP 在 `/mcp` 暴露 `@McpTool` 工具，供 AI agent 维护与发布文章。

- 本地开发：`application-local.yml`（`--spring.profiles.active=local`），
  连本机 `mysql:3306` / `minio:9000` / `redis:6379`，并放行 `/mcp`。
- 生产：不设置 `blog.mcp.enabled`，`SecurityConfig` 对 `/mcp` 保持 `denyAll`；
  上线前按教程补 API-Key 过滤器并只绑定内网。
- 分步编码教程、完整参考代码、curl 调试与排错：
  `docs/08-MCP服务端适配教程.md`（项目工作区）。
