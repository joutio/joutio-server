package com.joutio.shared.valueobject;

import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;

/** Une page de l'API. */
public record SearchResponse<T>(List<T> content, int pageNumber, int pageSize, long totalElements, int totalPages,
                                List<SortResponse> sorts, boolean first, boolean last, boolean empty) {

    public record SortResponse(String property, Sort.Direction direction) {}

    public static <E, T> SearchResponse<T> of(Page<E> page, Function<E, T> item) {
        List<SortResponse> sorts = page.getSort().stream()
                .map(order -> new SortResponse(order.getProperty(), order.getDirection()))
                .toList();
        return new SearchResponse<>(page.map(item).getContent(), page.getNumber(), page.getSize(), page.getTotalElements(),
                page.getTotalPages(), sorts, page.isFirst(), page.isLast(), page.isEmpty());
    }
}
