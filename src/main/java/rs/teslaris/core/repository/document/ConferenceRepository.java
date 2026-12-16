package rs.teslaris.core.repository.document;

import java.util.Collection;
import java.util.Date;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.core.model.document.Conference;

@Repository
public interface ConferenceRepository extends JpaRepository<Conference, Integer> {

    @Query(value = "SELECT * FROM conferences c WHERE " +
        "(:allTime = TRUE OR c.last_modification >= :since " +
        "OR c.id IN (:failedIds)) " +
        "ORDER BY c.id", nativeQuery = true)
    Page<Conference> findAllModified(Pageable pageable, boolean allTime, Date since,
                                     Collection<Integer> failedIds);

    @Query("SELECT c FROM Conference c WHERE c.confId = :confId")
    Optional<Conference> findConferenceByConfId(String confId);

    @Query(value = "SELECT *, 0 AS clazz_ FROM conferences WHERE " +
        "old_ids @> to_jsonb(array[cast(?1 as int)])", nativeQuery = true)
    Optional<Conference> findConferenceByOldIdsContains(Integer oldId);

    @Query(value = "SELECT * FROM conferences c WHERE c.id = :conferenceId", nativeQuery = true)
    Optional<Conference> findRaw(Integer conferenceId);

    @Query("SELECT CASE WHEN COUNT(c) > 0 THEN TRUE ELSE FALSE END " +
        "FROM Conference c WHERE c.confId = :confId AND (:id IS NULL OR c.id <> :id)")
    boolean existsByConfId(String confId, Integer id);

    @Query("SELECT CASE WHEN COUNT(c) > 0 THEN TRUE ELSE FALSE END " +
        "FROM Conference c WHERE c.openAlexId = :openAlexId AND (:id IS NULL OR c.id <> :id)")
    boolean existsByOpenAlexId(String openAlexId, Integer id);
}
