package rs.teslaris.core.repository.document;

import java.util.Collection;
import java.util.Date;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.core.model.document.IntellectualProperty;

@Repository
public interface IntellectualPropertyRepository
    extends JpaRepository<IntellectualProperty, Integer> {

    @Query(value = "SELECT * FROM intellectual_property p WHERE " +
        "(:allTime = TRUE OR p.last_modification >= :since " +
        "OR p.id IN (:failedIds)) AND " +
        "p.approve_status = 1 " +
        "ORDER BY p.id", nativeQuery = true)
    Page<IntellectualProperty> findAllModified(Pageable pageable, boolean allTime, Date since,
                                               Collection<Integer> failedIds);

    @Query(value = "SELECT *, 0 AS clazz_ FROM intellectual_property WHERE " +
        "old_ids @> to_jsonb(array[cast(?1 as int)])", nativeQuery = true)
    Optional<IntellectualProperty> findIntellectualPropertyByOldIdsContains(Integer oldId);
}
