package rs.teslaris.core.repository.institution;

import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.core.model.document.Thesis;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.user.User;

@Repository
public interface OrganisationUnitRepository extends JpaRepository<OrganisationUnit, Integer> {

    @Query("SELECT ou FROM OrganisationUnit ou " +
        "LEFT JOIN FETCH ou.keyword " +
        "LEFT JOIN FETCH ou.name " +
        "LEFT JOIN FETCH ou.researchAreas " +
        "WHERE ou.id = :id")
    Optional<OrganisationUnit> findByIdWithLangDataAndResearchArea(Integer id);

    @Query(value = "SELECT * FROM organisation_units WHERE " +
        "old_ids @> to_jsonb(array[cast(?1 as int)]) AND deleted = FALSE", nativeQuery = true)
    Optional<OrganisationUnit> findOrganisationUnitByOldIdsContains(Integer oldId);

    @Query(value = "SELECT ou FROM OrganisationUnit ou left " +
        "JOIN FETCH ou.keyword left " +
        "JOIN FETCH ou.name " +
        "LEFT JOIN FETCH ou.researchAreas",
        countQuery = "SELECT COUNT(ou) FROM OrganisationUnit ou")
    Page<OrganisationUnit> findAllWithLangData(Pageable pageable);

    @Query("SELECT COUNT(t) > 0 FROM Thesis t " +
        "JOIN t.organisationUnit ou " +
        "WHERE ou.id = :organisationUnitId")
    boolean hasThesis(Integer organisationUnitId);

    @Query("SELECT COUNT(i) > 0 FROM Involvement i " +
        "JOIN i.organisationUnit ou " +
        "WHERE ou.id = :organisationUnitId")
    boolean hasInvolvement(Integer organisationUnitId);

    @Query("SELECT COUNT(our) > 0 FROM OrganisationUnitsRelation our " +
        "JOIN our.sourceOrganisationUnit sou JOIN our.targetOrganisationUnit tou " +
        "WHERE sou.id = :organisationUnitId or tou.id = :organisationUnitId")
    boolean hasRelation(Integer organisationUnitId);

    @Query("SELECT COUNT(u) > 0 FROM User u JOIN u.organisationUnit ou WHERE ou.id = :organisationUnitId")
    boolean hasEmployees(Integer organisationUnitId);

    @Query("SELECT CASE WHEN COUNT(ou) > 0 THEN TRUE ELSE FALSE END " +
        "FROM OrganisationUnit ou WHERE ou.scopusAfid = :scopusAfid AND (:id IS NULL OR ou.id <> :id)")
    boolean existsByScopusAfid(String scopusAfid, Integer id);

    @Query("SELECT CASE WHEN COUNT(ou) > 0 THEN TRUE ELSE FALSE END " +
        "FROM OrganisationUnit ou WHERE ou.grid = :grid AND (:id IS NULL OR ou.id <> :id)")
    boolean existsByGrid(String grid, Integer id);

    @Query("SELECT CASE WHEN COUNT(ou) > 0 THEN TRUE ELSE FALSE END " +
        "FROM OrganisationUnit ou WHERE ou.wikidata = :wikidata AND (:id IS NULL OR ou.id <> :id)")
    boolean existsByWikidata(String wikidata, Integer id);

    @Query("SELECT CASE WHEN COUNT(ou) > 0 THEN TRUE ELSE FALSE END " +
        "FROM OrganisationUnit ou WHERE ou.nationalId = :nationalId AND (:id IS NULL OR ou.id <> :id)")
    boolean existsByNationalId(String nationalId, Integer id);

    @Query("SELECT CASE WHEN COUNT(ou) > 0 THEN TRUE ELSE FALSE END " +
        "FROM OrganisationUnit ou WHERE ou.openAlexId = :openAlexId AND (:id IS NULL OR ou.id <> :id)")
    boolean existsByOpenAlexId(String openAlexId, Integer id);

    @Query("SELECT CASE WHEN COUNT(ou) > 0 THEN TRUE ELSE FALSE END " +
        "FROM OrganisationUnit ou WHERE ou.ror = :ror AND (:id IS NULL OR ou.id <> :id)")
    boolean existsByROR(String ror, Integer id);

    @Query("SELECT CASE WHEN COUNT(ou) > 0 THEN TRUE ELSE FALSE END " +
        "FROM OrganisationUnit ou WHERE ou.ringgold = :ringgold AND (:id IS NULL OR ou.id <> :id)")
    boolean existsByRinggold(String ringgold, Integer id);

    @Query("SELECT CASE WHEN COUNT(ou) > 0 THEN TRUE ELSE FALSE END " +
        "FROM OrganisationUnit ou WHERE ou.fundref = :fundref AND (:id IS NULL OR ou.id <> :id)")
    boolean existsByFundref(String fundref, Integer id);

    @Query("SELECT CASE WHEN COUNT(ou) > 0 THEN TRUE ELSE FALSE END " +
        "FROM OrganisationUnit ou WHERE ou.isni = :isni AND (:id IS NULL OR ou.id <> :id)")
    boolean existsByIsni(String isni, Integer id);

    @Query("SELECT CASE WHEN COUNT(ou) > 0 THEN TRUE ELSE FALSE END " +
        "FROM OrganisationUnit ou WHERE ou.fctId = :fctId AND (:id IS NULL OR ou.id <> :id)")
    boolean existsByFctId(String fctId, Integer id);

    @Query("SELECT CASE WHEN COUNT(ou) > 0 THEN TRUE ELSE FALSE END " +
        "FROM OrganisationUnit ou WHERE ou.taxNumber = :taxNumber AND (:id IS NULL OR ou.id <> :id)")
    boolean existsByTaxNumber(String taxNumber, Integer id);

    @Query(value = "SELECT * FROM organisation_units ou WHERE " +
        "(:allTime = TRUE OR ou.last_modification >= :since " +
        "OR ou.id IN (:failedIds)) AND " +
        "ou.approve_status = 1 " +
        "ORDER BY ou.id",
        nativeQuery = true)
    Page<OrganisationUnit> findAllModified(Pageable pageable, boolean allTime, Date since,
                                           Collection<Integer> failedIds);

    @Query("SELECT t FROM Thesis t WHERE t.organisationUnit.id = :organisationUnitId")
    Page<Thesis> fetchAllThesesForOU(Integer organisationUnitId, Pageable pageable);

    @Modifying
    @Query("UPDATE Person p SET p.lastModification = CURRENT_TIMESTAMP " +
        "WHERE p.id IN (SELECT i.personInvolved.id FROM Involvement i " +
        "WHERE i.organisationUnit.id = :organisationUnitId)")
    int markPersonsOfOrganisationUnitChanged(Integer organisationUnitId);

    @Modifying
    @Query("UPDATE OrganisationUnit ou SET ou.lastModification = CURRENT_TIMESTAMP " +
        "WHERE ou.id IN (SELECT our.sourceOrganisationUnit.id FROM OrganisationUnitsRelation our " +
        "WHERE our.targetOrganisationUnit.id = :organisationUnitId)")
    int markSubUnitsOfOrganisationUnitChanged(Integer organisationUnitId);

    @Modifying
    @Query("UPDATE Involvement i SET i.deleted = true " +
        "WHERE i.organisationUnit.id = :organisationUnitId")
    void deleteInvolvementsForOrganisationUnit(Integer organisationUnitId);

    @Modifying
    @Query("UPDATE OrganisationUnitsRelation our SET our.deleted = true " +
        "WHERE our.sourceOrganisationUnit.id = :organisationUnitId OR " +
        "our.targetOrganisationUnit.id = :organisationUnitId")
    void deleteRelationsForOrganisationUnit(Integer organisationUnitId);

    @Query("SELECT u FROM User u WHERE u.organisationUnit.id = :organisationUnitId AND u.authority.name = 'INSTITUTIONAL_EDITOR'")
    List<User> fetchInstitutionalEditorsForOrganisationUnit(Integer organisationUnitId);

    @Query("SELECT COUNT(u) > 0 FROM User u WHERE u.organisationUnit.id = :organisationUnitId AND u.authority.name = 'INSTITUTIONAL_EDITOR'")
    boolean checkIfInstitutionalAdminsExist(Integer organisationUnitId);

    @Query(value = "SELECT * FROM organisation_units ou " +
        "WHERE ou.accounting_ids @> :accountingId " +
        "AND ou.approve_status = 1",
        nativeQuery = true)
    Optional<OrganisationUnit> findApprovedOrganisationUnitByAccountingId(String accountingId);

    @Query(value = "SELECT * FROM organisation_units ou WHERE ou.id = :organisationUnitId",
        nativeQuery = true)
    Optional<OrganisationUnit> findRaw(Integer organisationUnitId);
}
