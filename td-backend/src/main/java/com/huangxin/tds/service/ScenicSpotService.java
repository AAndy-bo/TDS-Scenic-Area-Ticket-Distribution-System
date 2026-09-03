package com.huangxin.tds.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huangxin.tds.annotation.OperationLog;
import com.huangxin.tds.common.BizException;
import com.huangxin.tds.common.ErrorCode;
import com.huangxin.tds.common.PageResult;
import com.huangxin.tds.entity.ScenicSpot;
import com.huangxin.tds.entity.TicketProduct;
import com.huangxin.tds.mapper.ScenicSpotMapper;
import com.huangxin.tds.mapper.TicketProductMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 景区管理(规格书 4.2.1). 存在在售产品的景区不可删除.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ScenicSpotService {

    private final ScenicSpotMapper spotMapper;
    private final TicketProductMapper productMapper;

    public PageResult<ScenicSpot> page(String keyword, Integer status, long page, long size) {
        var q = Wrappers.<ScenicSpot>lambdaQuery()
                .like(StringUtils.hasText(keyword), ScenicSpot::getSpotName, keyword)
                .eq(status != null, ScenicSpot::getStatus, status)
                .orderByDesc(ScenicSpot::getId);
        IPage<ScenicSpot> pg = spotMapper.selectPage(new Page<>(page, size), q);
        return new PageResult<>(pg.getTotal(), pg.getRecords());
    }

    public ScenicSpot get(Long id) {
        return spotMapper.selectById(id);
    }

    @OperationLog(module = "景区", operation = "新增景区")
    public void save(ScenicSpot spot) {
        long cnt = spotMapper.selectCount(Wrappers.<ScenicSpot>lambdaQuery().eq(ScenicSpot::getSpotName, spot.getSpotName()));
        if (cnt > 0) throw new BizException(ErrorCode.UNKNOWN.getCode(), "景区名称已存在");
        if (spot.getStatus() == null) spot.setStatus(1);
        spotMapper.insert(spot);
    }

    @OperationLog(module = "景区", operation = "编辑景区")
    public void update(ScenicSpot spot) {
        if (spot.getId() == null) throw new BizException(ErrorCode.UNKNOWN.getCode(), "景区ID不能为空");
        if (spotMapper.selectById(spot.getId()) == null) throw new BizException(ErrorCode.UNKNOWN.getCode(), "景区不存在");
        spotMapper.updateById(spot);
    }

    @OperationLog(module = "景区", operation = "删除景区")
    public void delete(Long id) {
        long cnt = productMapper.selectCount(Wrappers.<TicketProduct>lambdaQuery()
                .eq(TicketProduct::getSpotId, id).eq(TicketProduct::getStatus, 1));
        if (cnt > 0) throw new BizException(ErrorCode.SPOT_HAS_ONSALE_PRODUCT);
        spotMapper.deleteById(id);
    }
}
