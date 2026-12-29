package rs.teslaris.exporter.util;

import java.util.Collection;
import java.util.Date;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@FunctionalInterface
public interface ModifiedEntitySource<T> {

    Page<T> findAllModified(Pageable pageable, boolean allTime, Date since,
                            Collection<Integer> failedIds);
}
