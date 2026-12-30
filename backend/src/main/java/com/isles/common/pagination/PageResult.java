package com.isles.common.pagination;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * 游标分页结果（docs/05 §1.1）：{@code { "items": [...], "nextCursor": "ulid|null" }}。
 * total 为可选字段：仅需要展示结果总数的接口（如搜索）填充，其余接口为 null 且不序列化，保持兼容。
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PageResult<T>(List<T> items, String nextCursor, Long total) {

    public PageResult {
        items = items == null ? List.of() : List.copyOf(items);
    }

    public PageResult(List<T> items, String nextCursor) {
        this(items, nextCursor, null);
    }

    public static <T> PageResult<T> empty() {
        return new PageResult<>(List.of(), null);
    }
}
