package rs.teslaris.core.repository.document;

import java.util.Collection;
import java.util.Date;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.core.model.document.JournalPublication;

@Repository
public interface JournalPublicationRepository extends JpaRepository<JournalPublication, Integer> {

    @Query(value = "SELECT * FROM journal_publications jp WHERE " +
        "(:allTime = TRUE OR jp.last_modification >= :since " +
        "OR jp.id IN (:failedIds)) AND " +
        "jp.approve_status = 1 " +
        "ORDER BY jp.id", nativeQuery = true)
    Page<JournalPublication> findAllModified(Pageable pageable, boolean allTime, Date since,
                                             Collection<Integer> failedIds);
}
