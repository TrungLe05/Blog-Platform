package com.example.blogai.common.response;

import lombok.*;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Page;
import java.util.List;

/**
 * Wrapper cho mọi response có phân trang.
 * Frontend dùng totalElements / hasNext để render UI pagination.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PagedResponse<T> {

    List<T> items;

    int page;        // trang hiện tại (0-based)
    int size;        // số item mỗi trang
    long totalElements; // tổng số item khớp keyword
    int totalPages;
    boolean hasNext;
    boolean hasPrevious;

    /** Tạo từ Spring Data Page object */
    public static <T> PagedResponse<T> of(Page<T> page) {
        return PagedResponse.<T>builder()
                .items(page.getContent())
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .hasNext(page.hasNext())
                .hasPrevious(page.hasPrevious())
                .build();
    }
}
