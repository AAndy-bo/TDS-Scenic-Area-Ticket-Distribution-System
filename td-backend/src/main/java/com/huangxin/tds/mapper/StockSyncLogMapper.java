package com.huangxin.tds.mapper;

import com.huangxin.tds.entity.StockSyncLog;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 库存变更流水 Mapper
 */
@Mapper
public interface StockSyncLogMapper extends BaseMapper<StockSyncLog> {
}
