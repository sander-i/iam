// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.vo;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.util.List;

/**
 * 统一分页结果信封（设计 §3：分页参数 page/size，返回 PageResult&lt;T&gt;）。
 * 字段对齐前端视图读取：list（记录）/ total（总数）/ navigatePages（RuoYi 风格的总数字段别名，值=total）/ page / size。
 */
@Getter
@Setter
public class PageResult<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    private List<T> list;
    private long total;
    /** RuoYi 风格分页信封兼容：旧前端 account/permission/platform 页读取该字段作为 total */
    private long navigatePages;
    private long page;
    private long size;

    public PageResult() {
    }

    public PageResult(List<T> list, long total, long page, long size) {
        this.list = list;
        this.total = total;
        this.navigatePages = total;
        this.page = page;
        this.size = size;
    }

    public static <T> PageResult<T> empty(long page, long size) {
        return new PageResult<>(List.of(), 0L, page, size);
    }
}
