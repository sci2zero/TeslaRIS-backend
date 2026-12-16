package rs.teslaris.core.repository.document;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.core.model.document.Thesis;
import rs.teslaris.core.model.document.ThesisType;

@Repository
public interface ThesisRepository extends JpaRepository<Thesis, Integer> {

    @Query("SELECT CASE WHEN COUNT(t) > 0 THEN TRUE ELSE FALSE END " +
        "FROM Thesis t WHERE (t.eISBN = :eISBN OR t.printISBN = :eISBN) AND (:id IS NULL OR t.id <> :id)")
    boolean existsByeISBN(String eISBN, Integer id);

    @Query("SELECT CASE WHEN COUNT(t) > 0 THEN TRUE ELSE FALSE END " +
        "FROM Thesis t WHERE (t.printISBN = :printISBN OR t.eISBN = :printISBN) AND (:id IS NULL OR t.id <> :id)")
    boolean existsByPrintISBN(String printISBN, Integer id);

    @Query(value = "SELECT * FROM theses t WHERE " +
        "t.is_on_public_review = FALSE AND t.is_on_public_review_pause = FALSE AND " +
        "(:allTime = TRUE OR t.last_modification >= :since " +
        "OR t.id IN (:failedIds)) AND " +
        "t.approve_status = 1 " +
        "ORDER BY t.id", nativeQuery = true)
    Page<Thesis> findAllModified(Pageable pageable, boolean allTime, Date since,
                                 Collection<Integer> failedIds);

    @Query("SELECT t FROM Thesis t WHERE t.isOnPublicReview = TRUE")
    List<Thesis> findAllOnPublicReview();

    @Query("SELECT t FROM Thesis t WHERE " +
        "t.thesisType IN :types AND " +
        "t.isOnPublicReview = TRUE")
    List<Thesis> findAllOnPublicReviewOfGivenTypes(List<ThesisType> types);

    @Query("SELECT COUNT(t) FROM Thesis t WHERE " +
        "t.thesisDefenceDate >= :startDate AND " +
        "t.thesisDefenceDate <= :endDate AND " +
        "t.thesisType IN :types AND " +
        "t.organisationUnit.id IN :institutionIds")
    Integer countDefendedThesesInPeriod(LocalDate startDate, LocalDate endDate,
                                        List<ThesisType> types,
                                        List<Integer> institutionIds);

    @Query("SELECT COUNT(t) FROM Thesis t WHERE " +
        "t.topicAcceptanceDate >= :startDate AND " +
        "t.topicAcceptanceDate <= :endDate AND " +
        "t.thesisType IN :types AND " +
        "t.organisationUnit.id IN :institutionIds")
    Integer countAcceptedThesesInPeriod(LocalDate startDate, LocalDate endDate,
                                        List<ThesisType> types,
                                        List<Integer> institutionIds);

    @Query("SELECT COUNT(DISTINCT t) FROM Thesis t JOIN t.publicReviewStartDates d " +
        "WHERE d >= :startDate AND " +
        "d <= :endDate AND " +
        "t.thesisType IN :types AND " +
        "t.organisationUnit.id IN :institutionIds")
    Integer countThesesWithPublicReviewInPeriod(LocalDate startDate, LocalDate endDate,
                                                List<ThesisType> types,
                                                List<Integer> institutionIds);

    @Query("SELECT COUNT(DISTINCT t) FROM Thesis t " +
        "WHERE DATE(t.createDate) >= :startDate AND " +
        "DATE(t.createDate) <= :endDate AND " +
        "t.thesisType IN :types AND " +
        "t.organisationUnit.id IN :institutionIds")
    Integer countThesesSubmittedInPeriod(LocalDate startDate, LocalDate endDate,
                                         List<ThesisType> types, List<Integer> institutionIds);

    @Query("SELECT COUNT(DISTINCT t) FROM Thesis t " +
        "WHERE t.isArchived = TRUE AND " +
        "DATE(t.lastModification) >= :startDate AND " +
        "DATE(t.lastModification) <= :endDate AND " +
        "t.thesisType IN :types AND " +
        "t.organisationUnit.id IN :institutionIds")
    Integer countThesesArchivedInPeriod(LocalDate startDate, LocalDate endDate,
                                        List<ThesisType> types, List<Integer> institutionIds);

    @Query("SELECT COUNT(DISTINCT t) FROM Thesis t JOIN t.publicReviewStartDates d " +
        "WHERE d >= :startDate AND " +
        "d <= :endDate AND " +
        "t.thesisDefenceDate IS NULL AND " +
        "t.thesisType IN :types AND " +
        "t.organisationUnit.id IN :institutionIds")
    Integer countNotDefendedThesesInPeriod(LocalDate startDate, LocalDate endDate,
                                           List<ThesisType> types,
                                           List<Integer> institutionIds);

    @Query("SELECT COUNT(DISTINCT t) FROM Thesis t JOIN t.fileItems fi " +
        "WHERE fi.resourceType = 1 AND " +
        "fi.accessRights = 2 AND " +
        "t.thesisDefenceDate >= :startDate AND " +
        "t.thesisDefenceDate <= :endDate AND " +
        "t.thesisType IN :types AND " +
        "t.organisationUnit.id IN :institutionIds")
    Integer countPubliclyAvailableDefendedThesesThesesInPeriod(LocalDate startDate,
                                                               LocalDate endDate,
                                                               List<ThesisType> types,
                                                               List<Integer> institutionIds);

    @Query("SELECT COUNT(DISTINCT t) FROM Thesis t " +
        "LEFT JOIN t.fileItems fi " +
        "WHERE (fi IS NULL OR " +
        "       (fi.resourceType = 1 AND " +
        "        fi.accessRights != 2)) AND " +
        "      t.thesisDefenceDate >= :startDate AND " +
        "      t.thesisDefenceDate <= :endDate AND " +
        "      t.thesisType IN :types AND " +
        "      t.organisationUnit.id IN :institutionIds")
    Integer countClosedAccessDefendedThesesThesesInPeriod(LocalDate startDate,
                                                          LocalDate endDate,
                                                          List<ThesisType> types,
                                                          List<Integer> institutionIds);

    @Query("SELECT DISTINCT t FROM Thesis t " +
        "LEFT JOIN FETCH t.contributors " +
        "LEFT JOIN FETCH t.fileItems " +
        "LEFT JOIN FETCH t.proofs " +
        "LEFT JOIN FETCH t.preliminaryFiles " +
        "LEFT JOIN FETCH t.preliminarySupplements " +
        "LEFT JOIN FETCH t.commissionReports " +
        "LEFT JOIN t.publicReviewStartDates d " +
        "WHERE t.organisationUnit.id IN :institutionIds " +
        "AND t.thesisType in :types " +
        "AND (" +
        "(:defended IS NULL OR " +
        "(:defended = TRUE AND t.thesisDefenceDate BETWEEN :startDate AND :endDate) OR " +
        "(:defended = FALSE AND (t.thesisDefenceDate < :startDate OR t.thesisDefenceDate > :endDate OR t.thesisDefenceDate IS NULL))" +
        ") " +
        "OR " +
        "(:putOnReview IS NULL OR " +
        "(:putOnReview = TRUE AND d BETWEEN :startDate AND :endDate) OR " +
        "(:putOnReview = FALSE AND (d < :startDate OR d > :endDate OR d IS NULL))" +
        ")" +
        ")")
    Slice<Thesis> findThesesForBackup(LocalDate startDate,
                                      LocalDate endDate,
                                      List<ThesisType> types,
                                      List<Integer> institutionIds,
                                      Boolean defended,
                                      Boolean putOnReview,
                                      Pageable pageable);

    @Query(value = "SELECT *, 0 AS clazz_ FROM theses WHERE " +
        "old_ids @> to_jsonb(array[cast(?1 as int)])", nativeQuery = true)
    Optional<Thesis> findThesisByOldIdsContains(Integer oldId);

    @Query("SELECT t.isOnPublicReview FROM Thesis t WHERE t.id = :thesisId")
    boolean isThesisOnPublicReview(Integer thesisId);
}
