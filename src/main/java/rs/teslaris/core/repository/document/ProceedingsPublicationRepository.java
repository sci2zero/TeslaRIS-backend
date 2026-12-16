package rs.teslaris.core.repository.document;

import java.util.Collection;
import java.util.Date;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.document.Event;
import rs.teslaris.core.model.document.ProceedingsPublication;

@Repository
public interface ProceedingsPublicationRepository
    extends JpaRepository<ProceedingsPublication, Integer> {

    @Query("SELECT DISTINCT pp FROM ProceedingsPublication pp " +
        "JOIN pp.event e " +
        "WHERE e.id = :eventId AND :authorId in (select c.person.id from pp.contributors c where c.contributionType = 0)")
    List<ProceedingsPublication> findProceedingsPublicationsForEventId(Integer eventId,
                                                                       Integer authorId);

    @Query(value = "SELECT * FROM proceedings_publications pp WHERE " +
        "(:allTime = TRUE OR pp.last_modification >= :since " +
        "OR pp.id IN (:failedIds)) AND " +
        "pp.approve_status = 1 " +
        "ORDER BY pp.id", nativeQuery = true)
    Page<ProceedingsPublication> findAllModified(Pageable pageable, boolean allTime, Date since,
                                                 Collection<Integer> failedIds);

    @Modifying
    @Query("UPDATE ProceedingsPublication pp SET pp.documentDate = :date, " +
        "pp.lastModification = CURRENT_TIMESTAMP " +
        "WHERE pp.proceedings.id = :proceedingsId")
    void setDateToAggregatedPublications(Integer proceedingsId, FlexibleDate date);

    @Modifying
    @Query("UPDATE ProceedingsPublication pp SET pp.event = :event, " +
        "pp.lastModification = CURRENT_TIMESTAMP " +
        "WHERE pp.proceedings.id = :proceedingsId")
    void switchAllFromProceedingsToNewEvent(Integer proceedingsId, Event event);
}
