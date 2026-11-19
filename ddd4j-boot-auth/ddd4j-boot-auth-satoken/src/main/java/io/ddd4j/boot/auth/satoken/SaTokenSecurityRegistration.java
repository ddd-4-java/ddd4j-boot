package io.ddd4j.boot.auth.satoken;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.config.SaTokenConfig;
import cn.dev33.satoken.stp.StpLogic;
import cn.dev33.satoken.stp.StpUtil;
import io.ddd4j.auth.satoken.config.SaTokenSecurityConfigurer;
import io.ddd4j.auth.satoken.config.SaTokenSecurityProperties;
import java.util.Objects;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.SmartInitializingSingleton;

/**
 * 安装 Ddd4j 的 Sa-Token 配置，并恢复本容器拥有的全局设置。
 */
final class SaTokenSecurityRegistration implements SmartInitializingSingleton, DisposableBean {

    private final SaTokenSecurityProperties properties;
    private StpLogic installedLogic;
    private StpLogic previousLogic;
    private StpLogic previousRealmLogic;
    private SaTokenConfig config;
    private String previousTokenName;
    private long previousTimeout;
    private long previousActiveTimeout;
    private Boolean previousTokenSessionCheckLogin;

    SaTokenSecurityRegistration(SaTokenSecurityProperties properties) {
        this.properties = properties;
    }

    @Override
    public void afterSingletonsInstantiated() {
        // 官方 Starter 已完成 SaTokenConfig、StpInterface 和 DAO 的注入。
        previousLogic = StpUtil.stpLogic;
        String realm = properties.getLoginType();
        previousRealmLogic = Objects.isNull(realm) ? null : SaManager.stpLogicMap.get(realm);
        config = SaManager.getConfig();
        previousTokenName = config.getTokenName();
        previousTimeout = config.getTimeout();
        previousActiveTimeout = config.getActiveTimeout();
        previousTokenSessionCheckLogin = config.getTokenSessionCheckLogin();
        installedLogic = SaTokenSecurityConfigurer.configure(properties);
    }

    @Override
    public void destroy() {
        if (Objects.isNull(installedLogic)) {
            return;
        }
        String realm = installedLogic.getLoginType();
        if (SaManager.stpLogicMap.get(realm) == installedLogic) {
            if (Objects.isNull(previousRealmLogic)) {
                SaManager.removeStpLogic(realm);
            } else {
                SaManager.putStpLogic(previousRealmLogic);
            }
        }
        if (StpUtil.stpLogic == installedLogic) {
            if (SaManager.getConfig() == config) {
                config.setTokenName(previousTokenName);
                config.setTimeout(previousTimeout);
                config.setActiveTimeout(previousActiveTimeout);
                config.setTokenSessionCheckLogin(previousTokenSessionCheckLogin);
            }
            StpUtil.setStpLogic(previousLogic);
        }
    }
}
