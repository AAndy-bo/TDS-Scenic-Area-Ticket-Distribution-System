package com.huangxin.tds.mapper;

import com.huangxin.tds.entity.StockDailySnapshot;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 库存每日快照(规格书4.3.2 StockSnapshotJob落点, 6.3.4/7.3.4 快照查询数据源) Mapper
 */
@Mapper
public interface StockDailySnapshotMapper extends BaseMapper<StockDailySnapshot> {
}
