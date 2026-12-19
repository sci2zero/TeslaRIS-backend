package rs.teslaris.core.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import rs.teslaris.core.util.persistence.FlexibleDateSorting;

class FlexibleDateSortingTest {

    @Test
    void shouldExpandAscendingSortWithMissingComponentsFirst() {
        var pageable = PageRequest.of(2, 10, Sort.by(Sort.Order.asc("issueDate")));

        var expanded = FlexibleDateSorting.expand(pageable, "issueDate");

        assertEquals(2, expanded.getPageNumber());
        assertEquals(10, expanded.getPageSize());
        assertEquals(List.of(
            Sort.Order.asc("issueDate.year"),
            Sort.Order.asc("issueDate.month").nullsFirst(),
            Sort.Order.asc("issueDate.day").nullsFirst()
        ), expanded.getSort().toList());
    }

    @Test
    void shouldExpandDescendingSortWithMissingComponentsLast() {
        var pageable = PageRequest.of(0, 10, Sort.by(Sort.Order.desc("dateTo")));

        var expanded = FlexibleDateSorting.expand(pageable, "dateFrom", "dateTo");

        assertEquals(List.of(
            Sort.Order.desc("dateTo.year"),
            Sort.Order.desc("dateTo.month").nullsLast(),
            Sort.Order.desc("dateTo.day").nullsLast()
        ), expanded.getSort().toList());
    }

    @Test
    void shouldKeepOtherSortPropertiesInPlace() {
        var pageable = PageRequest.of(0, 10,
            Sort.by(Sort.Order.asc("name.content"), Sort.Order.desc("issueDate")));

        var expanded = FlexibleDateSorting.expand(pageable, "issueDate");

        assertEquals(Sort.Order.asc("name.content"), expanded.getSort().toList().getFirst());
        assertEquals(4, expanded.getSort().toList().size());
    }

    @Test
    void shouldReturnUnsortedOrUnpagedRequestUnchanged() {
        var unsorted = PageRequest.of(0, 10);
        var unpaged = Pageable.unpaged();

        assertSame(unsorted, FlexibleDateSorting.expand(unsorted, "issueDate"));
        assertSame(unpaged, FlexibleDateSorting.expand(unpaged, "issueDate"));
    }
}
