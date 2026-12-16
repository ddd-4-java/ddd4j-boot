package io.ddd4j.boot.sample.order.domain.model.vo;

import lombok.Value;
import lombok.experimental.Accessors;
import org.apache.commons.lang3.StringUtils;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * 金额值对象
 */
@Value
@Accessors(fluent = true)
public class Money {

    BigDecimal amount;
    String currency;

    /**
     * 创建金额。
     * @param amount 金额
     * @param currency 币种
     */
    public Money(BigDecimal amount, String currency) {
        if (Objects.isNull(amount) || amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("金额不能为负数");
        }
        if (StringUtils.isBlank(currency)) {
            throw new IllegalArgumentException("货币类型不能为空");
        }
        this.amount = amount;
        this.currency = currency;
    }

    /**
     * @param other 参与运算的金额
     * @return 两个金额的和
     */
    public Money add(Money other) {
        if (!this.currency.equals(other.currency)) {
            throw new IllegalArgumentException("不同货币类型不能相加");
        }
        return new Money(this.amount.add(other.amount), this.currency);
    }

    /**
     * @param other 参与运算的金额
     * @return 扣减后的金额
     */
    public Money subtract(Money other) {
        if (!this.currency.equals(other.currency)) {
            throw new IllegalArgumentException("不同货币类型不能相减");
        }
        return new Money(this.amount.subtract(other.amount), this.currency);
    }

    /**
     * @param multiplier 乘数
     * @return 乘以指定倍数的金额
     */
    public Money multiply(BigDecimal multiplier) {
        return new Money(this.amount.multiply(multiplier), this.currency);
    }

}
