package io.ddd4j.boot.sample.trade.client.command;

import lombok.Getter;
import lombok.Setter;

/**
 * 权限资料修改。权限标识和编码由服务端定位。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 * @since 2.0.x
 */
@Getter
@Setter
public class UpdatePermissionCmd {
    /**
     * 权限的新展示名称，不改变授权使用的权限编码。
     */
    private String displayName;
    /**
     * 权限的新说明，缺省时保留原说明。
     */
    private String description;

    /** 创建尚未指定变更字段的权限修改请求。 */
    public UpdatePermissionCmd() {
    }
}
