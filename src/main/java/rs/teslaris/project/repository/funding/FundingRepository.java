package rs.teslaris.project.repository.funding;

import java.util.Collection;
import java.util.Date;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.project.model.funding.Funding;

@Repository
public interface FundingRepository extends JpaRepository<Funding, Integer> {

    String MODIFIED_FILTER =
        "WHERE (:allTime = TRUE " +
            "OR f.last_modification >= :since OR f.id IN (:failedIds) " +
            "OR EXISTS (SELECT 1 FROM projects p WHERE p.id = f.project_id " +
            "AND p.last_modification >= :since)) " +
            "AND (f.date_awarded_year IS NOT NULL OR f.funding_types IS NULL " +
            "OR NOT f.funding_types @> '[\"CALL\"]') ";

    @Query("SELECT CASE WHEN COUNT(f) > 0 THEN TRUE ELSE FALSE END " +
        "FROM Funding f WHERE f.doi = :doi AND (:id IS NULL OR f.id <> :id)")
    boolean existsByDoi(String doi, Integer id);

    // Deleting a project leaves its fundings linked to it. The subquery selects from Project, so
    // that its SQLRestriction leaves the deleted projects out.
    @Query("SELECT COUNT(f) > 0 FROM Funding f " +
        "WHERE f.grantAgreementId = :grantAgreementId AND (:id IS NULL OR f.id <> :id) " +
        "AND EXISTS (SELECT p.id FROM Project p WHERE p.id = f.project.id AND p.id <> :projectId)")
    boolean existsByGrantAgreementIdForOtherProject(String grantAgreementId, Integer projectId,
                                                    Integer id);

    @Query("SELECT COUNT(f) > 0 FROM Funding f WHERE f.amount.currency.id = :currencyId")
    boolean isCurrencyInUse(Integer currencyId);

    @Query(value = "SELECT f.* FROM fundings f " + MODIFIED_FILTER + "ORDER BY f.id",
        countQuery = "SELECT COUNT(*) FROM fundings f " + MODIFIED_FILTER,
        nativeQuery = true)
    Page<Funding> findAllModified(Pageable pageable, boolean allTime, Date since,
                                  Collection<Integer> failedIds);

    // One query for a page in the common export. Returns [projectId, count] rows. Deleted
    // fundings are not counted (SQLRestriction on Funding).
    @Query("SELECT f.project.id, COUNT(f) FROM Funding f WHERE f.project.id IN :projectIds " +
        "GROUP BY f.project.id")
    List<Object[]> countFundingsForProjects(Collection<Integer> projectIds);

    @Modifying
    @Query("UPDATE Funding f SET f.lastModification = CURRENT_TIMESTAMP " +
        "WHERE f.funder.id = :organisationUnitId")
    int markFundingsOfFunderChanged(Integer organisationUnitId);

    List<Funding> findByProjectId(Integer projectId);

    List<Funding> findByFunderId(Integer funderId);
}
