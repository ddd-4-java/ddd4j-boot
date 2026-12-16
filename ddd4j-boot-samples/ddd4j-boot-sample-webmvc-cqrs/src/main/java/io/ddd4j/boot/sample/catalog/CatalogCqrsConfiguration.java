package io.ddd4j.boot.sample.catalog;

import io.ddd4j.boot.sample.trade.adapter.http.endpoint.CatalogCqrs;
import io.ddd4j.boot.sample.trade.app.CatalogService;
import io.ddd4j.boot.sample.trade.app.executor.CatalogCommands;
import io.ddd4j.boot.sample.trade.bootstrap.CatalogRuntime;
import io.ddd4j.core.cqrs.command.CommandBus;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/** 命令写入交易表，读模型由显式投影请求更新。鉴权入口复用同一组权限标记。 */
@Configuration(proxyBeanMethods = false)
@Import(CatalogCqrsController.class)
public class CatalogCqrsConfiguration {

    /** 装配交易命令处理和订单投影所需的组件。 */
    public CatalogCqrsConfiguration() {
    }
    @Bean
    CatalogCommands catalogCommands(CatalogService service) {
        return new CatalogCommands(service);
    }

    /** CommandBus 由 Boot 汇集执行器。普通查询与投影读取共用同一个服务。 */
    @Bean(destroyMethod = "")
    CatalogCqrs catalogCqrs(CatalogService service, CommandBus bus) {
        return CatalogRuntime.cqrs(CatalogRuntime.fromService(service), bus);
    }
}
