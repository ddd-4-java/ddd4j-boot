# 数据权限依赖迁移

本模块和 Sa-Token 适配器使用 `io.github.easy4j:validation-datascope-api`。
`@RequiresDataPermissions`、`RequiresDataPermissionsValidator` 和 `DataScopeProvider`
的全限定名不变。继续使用原有提供方配置。缺失或存在多个未消歧的提供方时校验失败。

如果应用通过旧传递依赖使用 `@Regexp`、`@Contains` 或文件校验，请在业务模块中显式加入同代的完整校验库。

```xml
<dependency>
    <groupId>io.github.easy4j</groupId>
    <artifactId>validation-api-extension</artifactId>
    <version>2.0.x.20260630-SNAPSHOT</version>
</dependency>
```

完整校验库仍包含正则支持，使用方需同时核对 Apache ORO 等运行依赖的许可。
升级已有应用时同步更新两个快照，避免旧库和独立 API 同时提供数据权限类。

## 从未聚合的旧源码迁移

使用 `io.ddd4j.boot:ddd4j-boot-data-datascope`。如果曾手工复制旧扩展，请移除旧自动配置注册，并将注解、提供方和校验器分别切换到以下 Easy4J 类型。

- `io.github.easy4j.validation.constraints.RequiresDataPermissions`
- `io.github.easy4j.validation.provider.DataScopeProvider`
- `io.github.easy4j.validation.constraintvalidators.RequiresDataPermissionsValidator`

提供方应同时校验数据类型和资源标识，不能仅按非空判断授权。多个候选时用 `@Primary` 明确策略。
`ddd4j.datascope.enabled=false` 仅关闭本模块的校验器 Bean，已声明的校验约束仍会执行。
