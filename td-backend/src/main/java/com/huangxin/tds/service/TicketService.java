package com.huangxin.tds.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huangxin.tds.common.BizException;
import com.huangxin.tds.common.ErrorCode;
import com.huangxin.tds.common.PageResult;
import com.huangxin.tds.entity.DistributionOrder;
import com.huangxin.tds.entity.TicketCode;
import com.huangxin.tds.mapper.DistributionOrderMapper;
import com.huangxin.tds.mapper.TicketCodeMapper;
import com.huangxin.tds.security.AuthContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 票码与核销服务(规格书 4.3.4 / 模块 06).
 * 核销: 无效/重复(返回原核销时间)/未到有效期/已作废 四类拒绝; 核销后回写订单部分/全部核销状态.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TicketService {

    private final TicketCodeMapper ticketCodeMapper;
    private final DistributionOrderMapper orderMapper;

    public PageResult<TicketCode> page(String ticketCode, LocalDate travelDate, Integer status,
                                      long page, long size) {
        var q = Wrappers.<TicketCode>lambdaQuery()
                .like(StringUtils.hasText(ticketCode), TicketCode::getTicketCode, ticketCode)
                .eq(travelDate != null, TicketCode::getTravelDate, travelDate)
                .eq(status != null, TicketCode::getStatus, status);
        Long ch = AuthContext.getChannelId();
        if (ch != null) q.eq(TicketCode::getChannelId, ch);
        q.orderByDesc(TicketCode::getId);
        IPage<TicketCode> pg = ticketCodeMapper.selectPage(new Page<>(page, size), q);
        return new PageResult<>(pg.getTotal(), pg.getRecords());
    }

    @Transactional
    public TicketCode verify(String code) {
        if (!StringUtils.hasText(code)) throw new BizException(ErrorCode.TICKET_INVALID);
        TicketCode tc = ticketCodeMapper.selectOne(Wrappers.<TicketCode>lambdaQuery().eq(TicketCode::getTicketCode, code));
        if (tc == null) throw new BizException(ErrorCode.TICKET_INVALID);
        if (tc.getStatus() == 1)
            throw new BizException(ErrorCode.TICKET_ALREADY_VERIFIED.getCode(),
                    "该票已于 " + tc.getVerifyTime() + " 核销");
        if (tc.getStatus() == 2) throw new BizException(ErrorCode.TICKET_VOIDED);
        LocalDate today = LocalDate.now();
        if (today.isBefore(tc.getTravelDate()))
            throw new BizException(ErrorCode.TICKET_NOT_IN_VALID_DATE);

        tc.setStatus(1);
        tc.setVerifyTime(LocalDateTime.now());
        tc.setVerifyUserId(AuthContext.getUserId());
        ticketCodeMapper.updateById(tc);

        // 回写订单核销状态
        long total = ticketCodeMapper.selectCount(Wrappers.<TicketCode>lambdaQuery().eq(TicketCode::getOrderId, tc.getOrderId()));
        long verified = ticketCodeMapper.selectCount(Wrappers.<TicketCode>lambdaQuery()
                .eq(TicketCode::getOrderId, tc.getOrderId()).eq(TicketCode::getStatus, 1));
        DistributionOrder o = orderMapper.selectById(tc.getOrderId());
        if (o != null) {
            if (verified >= total) o.setStatus(3);
            else if (verified > 0) o.setStatus(2);
            orderMapper.updateById(o);
        }
        return tc;
    }
}
