package com.mybank.app.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

@Schema(name = "PagedResponse", description = "Generic page wrapper used for paginated API responses.")
public record PagedResponse<T>(
        @Schema(description = "Items returned for the current page.")
        List<T> content,
        @Schema(description = "Zero-based page index returned by the API.", example = "0")
        int page,
        @Schema(description = "Number of items requested for each page after applying server-side bounds.", example = "10")
        int size,
        @Schema(description = "Total number of records matching the query.", example = "42")
        long totalElements,
        @Schema(description = "Total number of pages available.", example = "5")
        int totalPages,
        @Schema(description = "Whether this page is the first page.", example = "true")
        boolean first,
        @Schema(description = "Whether this page is the last page.", example = "false")
        boolean last
) {

    public static <S, T> PagedResponse<T> from(Page<S> sourcePage, Function<S, T> mapper) {
        return new PagedResponse<>(
                sourcePage.getContent().stream().map(mapper).toList(),
                sourcePage.getNumber(),
                sourcePage.getSize(),
                sourcePage.getTotalElements(),
                sourcePage.getTotalPages(),
                sourcePage.isFirst(),
                sourcePage.isLast()
        );
    }
}