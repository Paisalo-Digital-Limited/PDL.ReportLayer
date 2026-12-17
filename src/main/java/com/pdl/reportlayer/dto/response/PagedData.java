package com.pdl.reportlayer.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;
import org.springframework.data.domain.Page;
import com.pdl.reportlayer.dto.response.PagedData;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Wrapper for paginated data with comprehensive pagination metadata.
 *
 * <p>Follows best practices from:
 * <ul>
 *   <li>Spring Data Page interface conventions</li>
 *   <li>JSON:API pagination recommendations</li>
 *   <li>Google API Design Guide</li>
 * </ul>
 *
 * <p>Example:
 * <pre>{@code
 * {
 *   "items": [...],
 *   "pagination": {
 *     "page": 0,
 *     "size": 20,
 *     "totalElements": 150,
 *     "totalPages": 8,
 *     "hasNext": true,
 *     "hasPrevious": false
 *   }
 * }
 * }</pre>
 *
 * @param <T> the type of items in the page
 */
@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonPropertyOrder({"items", "pagination"})
@Schema(description = "Paginated data wrapper")
public class PagedData<T> {

    @Schema(description = "List of items in the current page")
    private List<T> items;

    @Schema(description = "Pagination metadata")
    private PaginationInfo pagination;

    // =========================================================================
    // Factory Methods
    // =========================================================================

    /**
     * Create PagedData from a Spring Data Page.
     *
     * @param page the Spring Data page
     * @param <T>  the type of page content
     * @return PagedData with pagination info
     */
    public static <T> PagedData<T> from(Page<T> page) {
        return PagedData.<T>builder()
            .items(page.getContent())
            .pagination(PaginationInfo.from(page))
            .build();
    }

    /**
     * Create PagedData from a Spring Data Page with DTO transformation.
     *
     * @param page   the Spring Data page
     * @param mapper function to convert entity to DTO
     * @param <E>    entity type
     * @param <D>    DTO type
     * @return PagedData with transformed items
     */
    public static <E, D> PagedData<D> from(Page<E> page, Function<E, D> mapper) {
        List<D> items = page.getContent().stream()
            .map(mapper)
            .collect(Collectors.toList());

        return PagedData.<D>builder()
            .items(items)
            .pagination(PaginationInfo.from(page))
            .build();
    }

    /**
     * Create PagedData for non-paged list (wraps as single page).
     *
     * @param items the items list
     * @param <T>   the type of items
     * @return PagedData with all items as single page
     */
    public static <T> PagedData<T> fromList(List<T> items) {
        return PagedData.<T>builder()
            .items(items)
            .pagination(PaginationInfo.builder()
                .page(0)
                .size(items.size())
                .totalElements((long) items.size())
                .totalPages(1)
                .hasNext(false)
                .hasPrevious(false)
                .isFirst(true)
                .isLast(true)
                .build())
            .build();
    }

    // =========================================================================
    // Pagination Info
    // =========================================================================

    /**
     * Pagination metadata.
     */
    @Data
    @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Schema(description = "Pagination information")
    public static class PaginationInfo {

        @Schema(description = "Current page number (0-indexed)", example = "0")
        private int page;

        @Schema(description = "Number of items per page", example = "20")
        private int size;

        @Schema(description = "Total number of elements across all pages", example = "150")
        private long totalElements;

        @Schema(description = "Total number of pages", example = "8")
        private int totalPages;

        @Schema(description = "Whether there is a next page", example = "true")
        private boolean hasNext;

        @Schema(description = "Whether there is a previous page", example = "false")
        private boolean hasPrevious;

        @Schema(description = "Whether this is the first page", example = "true")
        private boolean isFirst;

        @Schema(description = "Whether this is the last page", example = "false")
        private boolean isLast;

        @Schema(description = "Sort information", example = "bankCode,asc")
        private String sort;

        /**
         * Create PaginationInfo from a Spring Data Page.
         *
         * @param page the Spring Data page
         * @return PaginationInfo
         */
        public static PaginationInfo from(Page<?> page) {
            String sortString = page.getSort().isSorted()
                ? page.getSort().toString().replace(": ", ",")
                : null;

            return PaginationInfo.builder()
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .hasNext(page.hasNext())
                .hasPrevious(page.hasPrevious())
                .isFirst(page.isFirst())
                .isLast(page.isLast())
                .sort(sortString)
                .build();
        }
    }
}
