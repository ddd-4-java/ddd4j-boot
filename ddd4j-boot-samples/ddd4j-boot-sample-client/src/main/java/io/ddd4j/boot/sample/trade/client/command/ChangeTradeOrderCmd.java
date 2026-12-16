package io.ddd4j.boot.sample.trade.client.command;

import io.ddd4j.core.cqrs.command.Command;
import lombok.Value;

/**
 * 交易订单已有状态的变更命令。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 * @since 2.0.x
 */
@Value
public class ChangeTradeOrderCmd implements Command {
    /**
     * 业务所属租户标识。
     */
    String tenantId;
    /**
     * 租户内唯一的业务订单号。
     */
    String orderNo;
    /**
     * 取消或完成履约的状态变更动作。
     */
    Action action;

    /**
     * 指定订单及本次状态变更操作。
     *
     * @param tenantId 租户标识
     * @param orderNo 业务订单号
     * @param action 订单状态变更操作
     */
    public ChangeTradeOrderCmd(final String tenantId, final String orderNo, final Action action) {
        this.tenantId = tenantId;
        this.orderNo = orderNo;
        this.action = action;
    }

    /**
     * 允许执行的订单状态迁移。
     *
     * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
     * @since 2.0.x
     */
    public enum Action {
        /**
         * 取消尚未支付的订单。
         */
        CANCEL,
        /**
         * 完成已确认订单的履约。
         */
        FULFILL
    }
}
