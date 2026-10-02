package com.rentbuild.dto;

import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Page;

import io.swagger.v3.oas.annotations.media.Schema;

public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        @Schema(description = "Number of matching items. When approximate is true this is the count limit "
                + "(app.search.count-limit, default 1000) and the real total is higher.")
        long totalElements,
        @Schema(description = "Pages implied by totalElements. When approximate is true more pages exist; "
                + "use hasNext to page further.")
        int totalPages,
        @Schema(description = "True when the total was capped at app.search.count-limit (1000), "
                + "so totalElements is a lower bound. Only vehicle search can return true.")
        boolean approximate,
        @Schema(description = "True when another page exists after this one.")
        boolean hasNext) {

    public static <E, T> PageResponse<T> of(Page<E> page, Function<List<E>, List<T>> mapper) {
        return new PageResponse<>(mapper.apply(page.getContent()), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages(), false, page.hasNext());
    }

    public static <T> PageResponse<T> capped(List<T> content, int page, int size, long countedUpTo, int limit,
                                             boolean hasNext) {
        boolean approximate = countedUpTo > limit;
        long total = Math.min(countedUpTo, limit);
        int pages = (int) ((total + size - 1) / size);
        return new PageResponse<>(content, page, size, total, pages, approximate, hasNext);
    }
}
