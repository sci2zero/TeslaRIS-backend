package rs.teslaris.core.util.persistence;

import java.util.ArrayList;
import java.util.Objects;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public class FlexibleDateSorting {

    public static Pageable expand(Pageable pageable, String... flexibleDateProperties) {
        if (Objects.isNull(pageable) || pageable.isUnpaged() || pageable.getSort().isUnsorted()) {
            return pageable;
        }

        var properties = Set.of(flexibleDateProperties);
        var orders = new ArrayList<Sort.Order>();

        pageable.getSort().forEach(order -> {
            if (!properties.contains(order.getProperty())) {
                orders.add(order);
                return;
            }

            orders.add(order.withProperty(order.getProperty() + ".year"));
            orders.add(missingFirstWhenAscending(order, order.getProperty() + ".month"));
            orders.add(missingFirstWhenAscending(order, order.getProperty() + ".day"));
        });

        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(orders));
    }

    private static Sort.Order missingFirstWhenAscending(Sort.Order order, String property) {
        var component = order.withProperty(property);
        return order.isAscending() ? component.nullsFirst() : component.nullsLast();
    }
}
