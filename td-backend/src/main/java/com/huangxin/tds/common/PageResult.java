package com.huangxin.tds.common;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

/**
 * 统一分页响应
 *
 * @author huangxin 2026-09
 */
@Data
@AllArgsConstructor
public class PageResult<T> {

    private long total;
    private List<T> list;
}
