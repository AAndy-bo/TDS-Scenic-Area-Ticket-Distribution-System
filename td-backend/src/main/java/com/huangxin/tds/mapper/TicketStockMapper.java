package com.huangxin.tds.mapper;

import com.huangxin.tds.entity.TicketStock;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 日历库存 Mapper
 */
@Mapper
public interface TicketStockMapper extends BaseMapper<TicketStock> {

    /**
     * 乐观锁条件锁定: 仅当可售(total-locked-sold)>=qty 且版本匹配时扣减锁定量.
     * 返回受影响行数(1=成功, 0=并发冲突或库存不足).
     */
    @Update("UPDATE ticket_stock SET locked_qty = locked_qty + #{qty}, version = version + 1 " +
            "WHERE id = #{id} AND (total_qty - locked_qty - sold_qty) >= #{qty} AND version = #{version}")
    int reserveLock(@Param("id") Long id, @Param("qty") int qty, @Param("version") Integer version);

    /** 释放锁定(取消/退款): 仅当 locked_qty >= qty */
    @Update("UPDATE ticket_stock SET locked_qty = locked_qty - #{qty}, version = version + 1 " +
            "WHERE id = #{id} AND locked_qty >= #{qty}")
    int releaseLock(@Param("id") Long id, @Param("qty") int qty);

    /** 支付扣减: 锁定转已售(locked-=qty, sold+=qty), 仅当 locked_qty >= qty */
    @Update("UPDATE ticket_stock SET locked_qty = locked_qty - #{qty}, sold_qty = sold_qty + #{qty}, version = version + 1 " +
            "WHERE id = #{id} AND locked_qty >= #{qty}")
    int deductStock(@Param("id") Long id, @Param("qty") int qty);

    /** 退款释放: 已售转可售(sold-=qty), 仅当 sold_qty >= qty */
    @Update("UPDATE ticket_stock SET sold_qty = sold_qty - #{qty}, version = version + 1 " +
            "WHERE id = #{id} AND sold_qty >= #{qty}")
    int releaseSold(@Param("id") Long id, @Param("qty") int qty);
}
