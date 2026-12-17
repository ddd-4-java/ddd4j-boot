# COLA 组件迁移

`ddd4j-boot-extension-cola` 默认保留 CatchLog 代理、DTO 和异常组件。使用
`@CatchAndLog` 的应用仍可将业务异常映射为 DDD4J 的 `R`。保留用户自定义响应处理器的优先级。

升级前检查应用是否使用 `DomainFactory`、`@Extension` 或 `StateMachine`。
这些能力原先由本模块传递引入。应用需要哪些组件，就将对应依赖加入自己的 Maven 模块。
使用当前维护线的依赖管理时，下面的版本由 BOM 提供。单独管理版本时，本线使用 4.3.2。

```xml
<dependencies>
    <!-- 领域工厂 -->
    <dependency>
        <groupId>com.alibaba.cola</groupId>
        <artifactId>cola-component-domain-starter</artifactId>
    </dependency>
    <!-- 扩展点 -->
    <dependency>
        <groupId>com.alibaba.cola</groupId>
        <artifactId>cola-component-extension-starter</artifactId>
    </dependency>
    <!-- 状态机 -->
    <dependency>
        <groupId>com.alibaba.cola</groupId>
        <artifactId>cola-component-statemachine</artifactId>
    </dependency>
</dependencies>
```

启动后复核原业务中的扩展点选择、领域对象注入和状态机流转。显式加入的组件也应进入应用自身的 SBOM 和许可证检查。
