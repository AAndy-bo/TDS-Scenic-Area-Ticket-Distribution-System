package com.huangxin.tds.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huangxin.tds.annotation.OperationLog;
import com.huangxin.tds.common.BizException;
import com.huangxin.tds.common.ErrorCode;
import com.huangxin.tds.common.PageResult;
import com.huangxin.tds.entity.ProductChannelPrice;
import com.huangxin.tds.entity.TicketProduct;
import com.huangxin.tds.mapper.ProductChannelPriceMapper;
import com.huangxin.tds.mapper.TicketProductMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;

/**
 * 渠道分销价(规格书 4.2.3 / 6.3.3). 分销价<=票面价; 同产品同渠道日期区间不重叠.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PriceService {

    private final ProductChannelPriceMapper priceMapper;
    private final TicketProductMapper productMapper;

    @OperationLog(module = "渠道价", operation = "新增渠道价")
    public void save(ProductChannelPrice price) {
        TicketProduct p = productMapper.selectById(price.getProductId());
        if (p == null) throw new BizException(ErrorCode.UNKNOWN.getCode(), "产品不存在");
        // 分销价 <= 票面价 (T07)
        if (price.getPrice() != null && price.getPrice().compareTo(p.getFacePrice()) > 0) {
            throw new BizException(ErrorCode.UNKNOWN.getCode(),
                    "分销价(" + price.getPrice() + ")不能高于票面价(" + p.getFacePrice() + ")");
        }
        if (price.getStartDate() == null || price.getEndDate() == null)
            throw new BizException(ErrorCode.UNKNOWN.getCode(), "生效日期区间必填");
        if (price.getEndDate().isBefore(price.getStartDate()))
            throw new BizException(ErrorCode.UNKNOWN.getCode(), "结束日期不能早于开始日期");
        // 同产品同渠道生效区间不重叠
        long overlap = priceMapper.selectCount(Wrappers.<ProductChannelPrice>lambdaQuery()
                .eq(ProductChannelPrice::getProductId, price.getProductId())
                .eq(ProductChannelPrice::getChannelId, price.getChannelId())
                .eq(ProductChannelPrice::getStatus, 1)
                .le(ProductChannelPrice::getStartDate, price.getEndDate())
                .ge(ProductChannelPrice::getEndDate, price.getStartDate()));
        if (overlap > 0) throw new BizException(ErrorCode.UNKNOWN.getCode(), "该渠道此日期区间已存在重叠的价格记录");
        if (price.getStatus() == null) price.setStatus(1);
        priceMapper.insert(price);
    }

    @OperationLog(module = "渠道价", operation = "启用/停用")
    public void changeStatus(Long id, Integer status) {
        ProductChannelPrice p = priceMapper.selectById(id);
        if (p == null) throw new BizException(ErrorCode.UNKNOWN.getCode(), "价格记录不存在");
        p.setStatus(status);
        priceMapper.updateById(p);
    }

    @OperationLog(module = "渠道价", operation = "更新渠道价")
    public void update(ProductChannelPrice price) {
        if (price.getId() == null) throw new BizException(ErrorCode.UNKNOWN.getCode(), "价格ID必填");
        ProductChannelPrice old = priceMapper.selectById(price.getId());
        if (old == null) throw new BizException(ErrorCode.UNKNOWN.getCode(), "价格记录不存在");
        TicketProduct p = productMapper.selectById(price.getProductId());
        if (p == null) throw new BizException(ErrorCode.UNKNOWN.getCode(), "产品不存在");
        if (price.getPrice() != null && price.getPrice().compareTo(p.getFacePrice()) > 0) {
            throw new BizException(ErrorCode.UNKNOWN.getCode(),
                    "分销价(" + price.getPrice() + ")不能高于票面价(" + p.getFacePrice() + ")");
        }
        if (price.getStartDate() == null || price.getEndDate() == null)
            throw new BizException(ErrorCode.UNKNOWN.getCode(), "生效日期区间必填");
        if (price.getEndDate().isBefore(price.getStartDate()))
            throw new BizException(ErrorCode.UNKNOWN.getCode(), "结束日期不能早于开始日期");
        // 同产品同渠道生效区间不重叠(排除自身)
        long overlap = priceMapper.selectCount(Wrappers.<ProductChannelPrice>lambdaQuery()
                .eq(ProductChannelPrice::getProductId, price.getProductId())
                .eq(ProductChannelPrice::getChannelId, price.getChannelId())
                .eq(ProductChannelPrice::getStatus, 1)
                .ne(ProductChannelPrice::getId, price.getId())
                .le(ProductChannelPrice::getStartDate, price.getEndDate())
                .ge(ProductChannelPrice::getEndDate, price.getStartDate()));
        if (overlap > 0) throw new BizException(ErrorCode.UNKNOWN.getCode(), "该渠道此日期区间已存在重叠的价格记录");
        priceMapper.updateById(price);
    }

    public PageResult<ProductChannelPrice> page(Long productId, Long channelId, long page, long size) {
        var q = Wrappers.<ProductChannelPrice>lambdaQuery()
                .eq(productId != null, ProductChannelPrice::getProductId, productId)
                .eq(channelId != null, ProductChannelPrice::getChannelId, channelId)
                .orderByDesc(ProductChannelPrice::getId);
        var pg = priceMapper.selectPage(new Page<>(page, size), q);
        return new PageResult<>(pg.getTotal(), pg.getRecords());
    }
}
