package com.heritage.museum.common;

import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Page;

/**
 * 分页结果。对外 page 从 1 开始（JPA 内部从 0 开始）。
 */
public record PageResult<T>(List<T> records, long total, int page, int size) {

    public static <T> PageResult<T> of(Page<T> p) {
        return new PageResult<>(p.getContent(), p.getTotalElements(), p.getNumber() + 1, p.getSize());
    }

    public static <E, T> PageResult<T> of(Page<E> p, Function<E, T> mapper) {
        return new PageResult<>(p.getContent().stream().map(mapper).toList(),
                p.getTotalElements(), p.getNumber() + 1, p.getSize());
    }
}
