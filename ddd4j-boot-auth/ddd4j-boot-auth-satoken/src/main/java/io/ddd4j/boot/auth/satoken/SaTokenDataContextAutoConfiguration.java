package io.ddd4j.boot.auth.satoken;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;

/**
 * @deprecated 推荐使用 SaTokenEnhanceAutoConfiguration。保留 3.3.x 的显式导入和旧审计事件。
 */
@Deprecated
@Import(SaTokenEnhanceAutoConfiguration.class)
public class SaTokenDataContextAutoConfiguration {
    static final class AuditBridge {
        private final ApplicationEventPublisher events;

        AuditBridge(ApplicationEventPublisher events) {
            this.events = events;
        }

        @EventListener
        public void publishLegacyAudit(io.ddd4j.auth.satoken.subject.SaTokenDataAccessAudit event) {
            events.publishEvent(new SaTokenDataAccessAudit(new SaTokenDataIdentity(event.getIdentity()),
                    event.getMethod(), event.getStatus(), event.getOperation()));
        }
    }
}
