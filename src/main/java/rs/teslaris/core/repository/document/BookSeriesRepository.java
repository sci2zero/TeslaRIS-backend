package rs.teslaris.core.repository.document;

import java.util.Collection;
import java.util.Date;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.core.model.document.BookSeries;

@Repository
public interface BookSeriesRepository extends JpaRepository<BookSeries, Integer> {

    @Query(value = "SELECT *, 0 AS clazz_ FROM book_series WHERE " +
        "old_ids @> to_jsonb(array[cast(?1 as int)]) AND deleted = FALSE", nativeQuery = true)
    Optional<BookSeries> findBookSeriesByOldIdsContains(Integer oldId);

    @Query(value = "SELECT * FROM book_series bs WHERE bs.id = :bookSeriesId",
        nativeQuery = true)
    Optional<BookSeries> findRaw(Integer bookSeriesId);

    @Query(value = "SELECT * FROM book_series bs WHERE " +
        "(:allTime = TRUE OR bs.last_modification >= :since " +
        "OR bs.id IN (:failedIds)) " +
        "ORDER BY bs.id",
        nativeQuery = true)
    Page<BookSeries> findAllModified(Pageable pageable, boolean allTime, Date since,
                                     Collection<Integer> failedIds);

    @Query("""
            SELECT DISTINCT inst.id
            FROM OrganisationUnit inst
            WHERE inst.id IN (
                SELECT DISTINCT inst.id
                FROM Monograph m
                JOIN m.publicationSeries ps
                JOIN m.contributors pc
                JOIN pc.institutions inst
                WHERE ps.id = :bookSeriesId
                  AND pc.contributionType = 0
            )
            OR inst.id IN (
                SELECT DISTINCT inst.id
                FROM Proceedings p
                JOIN p.publicationSeries ps
                JOIN p.contributors pc
                JOIN pc.institutions inst
                WHERE ps.id = :bookSeriesId
                  AND pc.contributionType = 1
            )
            OR inst.id IN (
                SELECT DISTINCT inst.id
                FROM ProceedingsPublication pp
                JOIN pp.proceedings p
                JOIN p.publicationSeries ps
                JOIN pp.contributors pc
                JOIN pc.institutions inst
                WHERE ps.id = :bookSeriesId
                  AND pc.contributionType = 0
            )
        """)
    Set<Integer> findInstitutionIdsByBookSeriesIdAndAuthorContribution(
        Integer bookSeriesId
    );
}
