package com.fsd.approvalworkflow.common.paging;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;

/**
 * The paged `data` of a list response (Stage 1 contract, 04 §1):
 * { content, page, size, totalElements, totalPages, first, last, sort }
 *
 * Why not return Spring's Page directly? Its JSON has many internal fields, and Spring
 * warns that the shape is not stable. This record is our own, documented contract.
 */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last,
        String sort) {

    public static <E, T> PageResponse<T> from(Page<E> page, Function<E, T> mapper, Sort requestedSort) {
        return new PageResponse<>(
                page.getContent().stream().map(mapper).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isFirst(),
                page.isLast(),
                requestedSort.stream().map(o -> o.getProperty() + "," + o.getDirection().name().toLowerCase())
                        .collect(Collectors.joining(";")));
    }
}
