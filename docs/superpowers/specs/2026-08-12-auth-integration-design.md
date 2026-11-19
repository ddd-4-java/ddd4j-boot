# Auth 集成设计

- 日期：2026-08-12
- 状态：已完成
- 作者：AI 代理
- 涉及模块：`ddd4j-boot-auth/ddd4j-boot-auth-satoken`、`ddd4j-boot-auth/ddd4j-boot-auth-security`、
  `ddd4j-boot-auth/ddd4j-boot-auth-shiro`、`ddd4j-boot-auth/ddd4j-boot-auth-license`

## 1. 目标与范围

分别条件装配 Spring Security、Sa-Token、Shiro 的 `SubjectProvider`/`SubjectDataProvider`，保证同一上下文不会隐式产生多个默认
Provider。注册到统一 `SpiKeys`，覆盖登录态、权限、关闭清理及用户自定义 Bean backoff 测试。

## 2. 总体架构

```
ddd4j-boot-auth/
  ddd4j-boot-auth-satoken/   → SaTokenEnhanceAutoConfiguration
  ddd4j-boot-auth-security/  → SecurityEnhanceAutoConfiguration
  ddd4j-boot-auth-shiro/     → ShiroEnhanceAutoConfiguration
  ddd4j-boot-auth-license/   → DefaultLicenseAutoConfiguration
```

每个模块独立 `@AutoConfiguration`，通过 `@ConditionalOnClass` 判断 classpath 中是否存在对应框架。

## 3. 模块结构

| 模块          | 自动配置类                         | 测试                                   |
|---------------|------------------------------------|----------------------------------------|
| auth-satoken  | `SaTokenEnhanceAutoConfiguration`  | `SaTokenEnhanceAutoConfigurationTest`  |
| auth-security | `SecurityEnhanceAutoConfiguration` | `SecurityEnhanceAutoConfigurationTest` |
| auth-shiro    | `ShiroEnhanceAutoConfiguration`    | `ShiroEnhanceAutoConfigurationTest`    |
| auth-license  | `DefaultLicenseAutoConfiguration`  | `DefaultLicenseAutoConfigurationTest`  |

## 4. 核心抽象

| 类                                 | 职责                                       |
|------------------------------------|--------------------------------------------|
| `SaTokenEnhanceAutoConfiguration`  | Sa-Token SubjectProvider 注册、StpKit 扩展 |
| `SecurityEnhanceAutoConfiguration` | Spring Security SubjectProvider 注册       |
| `ShiroEnhanceAutoConfiguration`    | Shiro SubjectProvider 注册                 |
| `DefaultLicenseAutoConfiguration`  | License 校验安装                           |

## 5. 配置结构

| 前缀        | 属性 | 默认值 | 说明                                         |
|-------------|------|--------|----------------------------------------------|
| `license.*` | -    | -      | License 配置（subject/alias/storePass/路径） |

## 6. 测试策略

- ApplicationContextRunner：默认装配、缺类回退、用户覆盖、关闭无残留
- 验证同一上下文不会隐式产生多个默认 Provider

## 7. 文档与示例

- `docs/guides/auth-satoken.md`

## 8. 实施风险与缓解

| 风险               | 缓解                                                     |
|--------------------|----------------------------------------------------------|
| 多个 Provider 冲突 | @ConditionalOnClass + @ConditionalOnMissingBean 保证唯一 |

## 9. 交付物清单

- [x] 4 个 Auth 模块自动配置
- [x] 4 个契约测试

## 10. 未决事项

- 无

## 11. Sa-Token servlet 装配增量

- `ddd4j.auth.satoken.enabled=true` 启用 P0 安全配置绑定。启用后，命名空间、账号体系、TTL 和 JWT 配置由 Ddd4j 属性决定，其余 Sa-Token 原生配置沿用 `sa-token.*`。应用自定义 `StpLogic` 优先。
- 默认将 Spring 提供的 `SubjectDataProvider` 接到 Ddd4j 主体。应用未提供 `StpInterface` 时，用 `SaTokenSubjectDataBridge` 对接原生角色和权限注解。
- Servlet 可通过 `ddd4j.auth.satoken.annotation-interceptor-enabled=true` 启用内置注解拦截器。应用提供 SaInterceptor Bean 时自动装配退让。已有手工拦截器注册时可沿用默认关闭配置。
- 未登录或令牌失效返回 HTTP 401，权限或角色不足返回 HTTP 403，继续使用 `R` 响应体。
- 集成回归通过随机端口 HTTP 请求访问登录、权限、角色、续期和注销端点，使用真实 Redis 检查 Token 映射、会话 TTL 及撤销结果。

## 12. Sa-Token 已鉴权数据上下文与审计

- Servlet 应用通过 `ddd4j.auth.satoken.data-context-enabled=true` 启用。登录服务在完成认证和租户、应用授权后提供 `AuthPrincipal`。租户来自 `profile["tenant_id"]`，应用来自 `appId`，用户来自 `userId`。
- 在配置的默认账号体系中，从 Token-Session 读取登录时固定的租户、应用、用户三个标识。保护数据访问时凭证必须仍有效。缺少完整身份的会话无法获得数据权限。同一账号在不同租户或应用登录时，原会话的数据身份保持不变。
- 请求头 `X-Tenant-Id`、`X-App-Id`、`X-User-Id` 可声明访问目标。已鉴权请求声明的目标与会话不一致时返回 403。缺少凭证的受保护端点沿用 Sa-Token 的 401。数据权限兼容 Bean Validation 约束，DTO 校验失败沿用标准 400。
- 默认 `DataScopeProvider` 仅授权与会话匹配的 `tenant`、`application`、`user` 标识，未知类型拒绝。应用可提供自定义权限策略。存储查询和写入应使用可信标识限制作用范围。
- 同步 Servlet 请求的审计记录三个身份标识、HTTP 方法、可用的路由模板及响应状态。身份来自本次请求已校验的会话。事件与默认日志均省略凭证、请求体、完整主体和异常内容。
- 用真实 HTTP 和 Redis 验证同一账号的跨租户、跨应用会话独立性，并在独立测试库验证同一业务表中的查询隔离。覆盖未登录、已注销和伪造目标拒绝。

```mermaid
flowchart LR
    A["业务认证并授权租户和应用"] --> B["Token-Session 保存主体和数据标识"]
    C["HTTP 请求"] --> D["核对令牌、活跃状态与服务端映射"]
    B --> D
    D --> E["建立可信租户、应用、用户上下文"]
    E -->|"声明的目标不匹配"| F["HTTP 403"]
    E --> G["DataScopeProvider 与业务查询"]
    G --> H["审计投影"]
    F --> H
```
