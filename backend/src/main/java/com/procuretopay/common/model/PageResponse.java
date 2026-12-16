package com.procuretopay.common.model;

import org.springframework.data.domain.Page;

import java.util.List;

/**
 * 목록 성공 응답. Spring {@link Page} 를 그대로 노출하지 않고 페이지 정보만 담는다.
 */
public record PageResponse<T>(
        int code,
        T data,
        String message,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean hasNext
) {

    public static <E> PageResponse<List<E>> of(Page<E> page, String message) {
        return new PageResponse<>(
                0,
                page.getContent(),
                message,
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.hasNext()
        );
    }

    public PageResponse<T> withCode(int code) {
        return new PageResponse<>(code, data, message, page, size, totalElements, totalPages, hasNext);
    }
}
