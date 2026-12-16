package io.hiwepy.boot.sample.entity;


import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.spring.activerecord.Model;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.Date;

/**
 * 事务日志
 */
@TableName("t_txlog")
@Data
@EqualsAndHashCode(callSuper = true)
public class TxLogEntity extends Model<TxLogEntity> {

    /** 事务日志标识。 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private String txLogId;

    /** 事务日志内容。 */
    private String content;

    /** 日志记录时间。 */
    private Date date;

}