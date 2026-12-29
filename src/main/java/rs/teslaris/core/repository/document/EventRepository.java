package rs.teslaris.core.repository.document;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.core.model.document.Conference;
import rs.teslaris.core.model.document.Event;

@Repository
public interface EventRepository extends JpaRepository<Event, Integer> {

    @Query("SELECT COUNT(p) > 0 FROM Proceedings p JOIN p.event e WHERE e.id = :eventId")
    boolean hasProceedings(Integer eventId);

    @Modifying
    @Query("UPDATE ProceedingsPublication pp SET pp.deleted = true, " +
        "pp.lastModification = CURRENT_TIMESTAMP " +
        "WHERE pp.proceedings.event.id = :eventId")
    void deleteAllPublicationsInEvent(Integer eventId);

    @Modifying
    @Query("UPDATE Proceedings p SET p.deleted = true, " +
        "p.lastModification = CURRENT_TIMESTAMP " +
        "WHERE p.event.id = :eventId")
    void deleteAllProceedingsInEvent(Integer eventId);

    @Query(value = "SELECT *, 0 AS clazz_ FROM conferences WHERE " +
        "old_ids @> to_jsonb(array[cast(?1 as int)])", nativeQuery = true)
    Optional<Conference> findEventByOldIdsContains(Integer oldId);

    @Query("SELECT DISTINCT inst.id " +
        "FROM ProceedingsPublication pp " +
        "JOIN pp.proceedings p " +
        "JOIN p.event e " +
        "JOIN pp.contributors pc " +
        "JOIN pc.institutions inst " +
        "WHERE e.id = :eventId " +
        "AND pc.contributionType = 0")
    Set<Integer> findInstitutionIdsByEventIdAndAuthorContribution(Integer eventId);

    @Query("SELECT DISTINCT inst.id " +
        "FROM PersonEventContribution pec " +
        "JOIN pec.institutions inst " +
        "WHERE pec.event.id = :eventId")
    Set<Integer> findInstitutionIdsByEventIdAndEventContribution(Integer eventId);

    @Query("SELECT DISTINCT p.id " +
        "FROM PersonEventContribution pec " +
        "JOIN pec.person p " +
        "WHERE pec.event.id = :eventId AND " +
        "p IS NOT NULL")
    Set<Integer> findPersonIdsByEventIdAndEventContribution(Integer eventId);

    @Query("""
            SELECT DISTINCT inv.organisationUnit.id
            FROM ProceedingsPublication pp
            JOIN pp.proceedings proc
            JOIN proc.event e
            JOIN pp.contributors pc
            JOIN pc.person person
            JOIN person.involvements inv
            WHERE e.id = :eventId
              AND pc.contributionType = 0
              AND inv.organisationUnit IS NOT NULL
              AND (inv.dateTo.year IS NULL
                   OR inv.dateTo.year > :year
                   OR (inv.dateTo.year = :year AND (
                        (inv.dateTo.month IS NULL AND :lastDayOfYear = false)
                        OR inv.dateTo.month > :month
                        OR (inv.dateTo.month = :month AND (
                             inv.dateTo.day > :day
                             OR (inv.dateTo.day IS NULL AND :lastDayOfMonth = false))))))
        """)
    Set<Integer> findEmploymentInstitutionIdsByEventIdAndAuthorContribution(
        Integer eventId, Integer year, Integer month, Integer day, boolean lastDayOfMonth,
        boolean lastDayOfYear
    );

    default Set<Integer> findEmploymentInstitutionIdsByEventIdAndAuthorContribution(
        Integer eventId
    ) {
        var today = LocalDate.now();
        return findEmploymentInstitutionIdsByEventIdAndAuthorContribution(eventId,
            today.getYear(), today.getMonthValue(), today.getDayOfMonth(),
            today.equals(YearMonth.from(today).atEndOfMonth()),
            today.getDayOfYear() == today.lengthOfYear());
    }

    @Modifying
    @Query("UPDATE PersonEventContribution pec SET pec.deleted = true " +
        "WHERE pec.event.id = :eventId")
    void deleteEventContributions(Integer eventId);

    // A bulk update skips @UpdateTimestamp, so the time is set here.
    @Modifying
    @Query("UPDATE PerformanceRelatedOutput p SET p.lastModification = CURRENT_TIMESTAMP " +
        "WHERE p.event.id = :eventId AND " +
        "p.type = rs.teslaris.core.model.document.PerformanceRelatedOutputType" +
        ".NON_RESEARCH_PRESENTATION")
    void markPresentationsChanged(Integer eventId);
}
