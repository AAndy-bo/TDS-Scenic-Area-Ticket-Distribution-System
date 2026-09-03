package com.huangxin.tds.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huangxin.tds.annotation.OperationLog;
import com.huangxin.tds.common.BizException;
import com.huangxin.tds.common.ErrorCode;
import com.huangxin.tds.common.PageResult;
import com.huangxin.tds.entity.OrderItem;
import com.huangxin.tds.entity.TicketProduct;
import com.huangxin.tds.entity.TicketStock;
import com.huangxin.tds.mapper.OrderItemMapper;
import com.huangxin.tds.mapper.TicketProductMapper;
import com.huangxin.tds.mapper.TicketStockMapper;
import com.huangxin.tds.security.AuthContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.List;

/**
 * 门票产品(规格书 4.2.2). 上架须已生成未来30天库存计划(T06); 有订单不可删(仅可下架).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductService {

    private final TicketProductMapper productMapper;
    private final TicketStockMapper stockMapper;
    private final OrderItemMapper orderItemMapper;

    private static final int PLAN_DAYS = 30;

    public PageResult<TicketProduct> page(String keyword, Long spotId, Integer type, Integer status, long page, long size) {
        Integer effStatus = status;
        // CHANNEL 仅见上架产品
        if ("CHANNEL".equals(AuthContext.getRoleCode())) effStatus = 1;
        var q = Wrappers.<TicketProduct>lambdaQuery()
                .like(StringUtils.hasText(keyword), TicketProduct::getProductName, keyword)
                .eq(spotId != null, TicketProduct::getSpotId, spotId)
                .eq(type != null, TicketProduct::getProductType, type)
                .eq(effStatus != null, TicketProduct::getStatus, effStatus)
                .orderByDesc(TicketProduct::getId);
        var pg = productMapper.selectPage(new Page<>(page, size), q);
        return new PageResult<>(pg.getTotal(), pg.getRecords());
    }

    public TicketProduct get(Long id) {
        TicketProduct p = productMapper.selectById(id);
        if (p == null) return null;
        // CHANNEL 仅见上架
        if ("CHANNEL".equals(AuthContext.getRoleCode()) && p.getStatus() != 1) return null;
        return p;
    }

    public List<TicketProduct> list(Integer status) {
        Integer eff = "CHANNEL".equals(AuthContext.getRoleCode()) ? 1 : status;
        var q = Wrappers.<TicketProduct>lambdaQuery()
                .eq(eff != null, TicketProduct::getStatus, eff)
                .orderByDesc(TicketProduct::getId);
        return productMapper.selectList(q);
    }

    @OperationLog(module = "产品", operation = "新增产品")
    public void save(TicketProduct p) {
        long cnt = productMapper.selectCount(Wrappers.<TicketProduct>lambdaQuery().eq(TicketProduct::getProductName, p.getProductName()));
        if (cnt > 0) throw new BizException(ErrorCode.UNKNOWN.getCode(), "产品名称已存在");
        if (p.getStatus() == null) p.setStatus(0);
        // 新建产品必须先下架: 库存计划须按已存在的 product_id 生成, 故创建时不能上架
        if (p.getStatus() == 1) throw new BizException(ErrorCode.UNKNOWN.getCode(), "新建产品请先保存为下架, 生成库存计划后再上架");
        productMapper.insert(p);
    }

    @OperationLog(module = "产品", operation = "编辑产品")
    public void update(TicketProduct p) {
        if (p.getId() == null) throw new BizException(ErrorCode.UNKNOWN.getCode(), "产品ID不能为空");
        TicketProduct old = productMapper.selectById(p.getId());
        if (old == null) throw new BizException(ErrorCode.UNKNOWN.getCode(), "产品不存在");
        productMapper.updateById(p);
    }

    @OperationLog(module = "产品", operation = "上/下架")
    public void changeStatus(Long id, Integer status) {
        TicketProduct p = productMapper.selectById(id);
        if (p == null) throw new BizException(ErrorCode.UNKNOWN.getCode(), "产品不存在");
        if (status == 1) checkStockPlan(id);   // 上架校验库存计划(T06)
        p.setStatus(status);
        productMapper.updateById(p);
    }

    @OperationLog(module = "产品", operation = "删除产品")
    public void delete(Long id) {
        long cnt = orderItemMapper.selectCount(Wrappers.<OrderItem>lambdaQuery().eq(OrderItem::getProductId, id));
        if (cnt > 0) throw new BizException(ErrorCode.PRODUCT_HAS_ORDER);
        productMapper.deleteById(id);
    }

    /** 上架前必须已生成未来 PLAN_DAYS 天每日库存计划(total_qty>0) */
    private void checkStockPlan(Long productId) {
        if (productId == null || productId <= 0) return;
        LocalDate start = LocalDate.now();
        LocalDate end = start.plusDays(PLAN_DAYS - 1);
        Long planned = stockMapper.selectCount(Wrappers.<TicketStock>lambdaQuery()
                .eq(TicketStock::getProductId, productId)
                .between(TicketStock::getTravelDate, start, end)
                .gt(TicketStock::getTotalQty, 0));
        if (planned == null || planned < PLAN_DAYS) {
            throw new BizException(ErrorCode.UNKNOWN.getCode(),
                    "上架前须先生成未来" + PLAN_DAYS + "天库存计划(当前已规划" + planned + "天)");
        }
    }
}
