package rs.teslaris.core.repository.person;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.core.dto.person.InvolvementPeriodDTO;
import rs.teslaris.core.model.person.Education;
import rs.teslaris.core.model.person.Employment;
import rs.teslaris.core.model.person.Involvement;
import rs.teslaris.core.model.person.InvolvementType;

@Repository
public interface InvolvementRepository extends JpaRepository<Involvement, Integer> {

    @Query("SELECT e FROM Employment e " +
        "WHERE e.personInvolved.id = :personId " +
        "AND e.organisationUnit.id = :institutionId " +
        "AND e.dateTo.year IS NULL")
    Optional<Employment> findActiveEmploymentForPersonAndInstitution(Integer institutionId,
                                                                     Integer personId);

    @Query("SELECT e FROM Employment e " +
        "JOIN FETCH e.organisationUnit WHERE " +
        "e.organisationUnit IS NOT NULL AND " +
        "e.personInvolved.id = :personId")
    List<Employment> findEmploymentsForPerson(Integer personId);

    @Query("SELECT DISTINCT e.organisationUnit.id FROM Employment e " +
        "WHERE e.personInvolved.id = :personId " +
        "AND e.dateTo.year IS NULL")
    List<Integer> findActiveEmploymentInstitutionIds(Integer personId);

    // Also returns employments at external institutions, which have only a display name.
    @Query(
        "SELECT e FROM Employment e LEFT JOIN FETCH e.organisationUnit " +
            "WHERE e.personInvolved.id = :personId " +
            "AND e.dateTo.year IS NULL " +
            "AND (e.organisationUnit IS NOT NULL OR e.displayOrganisationUnit IS NOT EMPTY)")
    List<Employment> findActiveEmployments(Integer personId);

    @Query(
        "SELECT e FROM Employment e LEFT JOIN FETCH e.organisationUnit " +
            "WHERE e.personInvolved.id = :personId " +
            "AND e.dateTo.year IS NOT NULL " +
            "AND (e.organisationUnit IS NOT NULL OR e.displayOrganisationUnit IS NOT EMPTY)")
    List<Employment> findPastEmployments(Integer personId);

    @Query(
        "SELECT e FROM Education e LEFT JOIN FETCH e.organisationUnit " +
            "WHERE e.personInvolved.id = :personId " +
            "AND (e.organisationUnit IS NOT NULL OR e.displayOrganisationUnit IS NOT EMPTY)")
    List<Education> findEducations(Integer personId);

    @Query("SELECT e FROM Employment e LEFT JOIN FETCH e.organisationUnit " +
        "WHERE e.personInvolved.id = :personId " +
        "AND e.organisationUnit.id IN :institutionIds " +
        "AND e.dateTo.year IS NULL")
    List<Employment> findActiveEmploymentsForPersonAndInstitutions(List<Integer> institutionIds,
                                                                   Integer personId);

    @Query("SELECT e FROM Employment e LEFT JOIN FETCH e.organisationUnit " +
        "WHERE e.organisationUnit.id IN :institutionIds " +
        "AND e.dateTo.year IS NULL ORDER BY e.id")
    List<Employment> findActiveEmploymentsForInstitutions(List<Integer> institutionIds);

    @Query("SELECT COUNT(e) FROM Employment e LEFT JOIN e.organisationUnit " +
        "WHERE e.organisationUnit.id IN :institutionIds " +
        "AND e.dateTo.year IS NULL")
    Integer countActiveEmploymentsForInstitutions(List<Integer> institutionIds);

    @Query("SELECT i FROM Involvement i WHERE i.personInvolved.id = :personId ORDER BY i.id")
    List<Involvement> findByPersonInvolvedIdOrderById(Integer personId);

    /**
     * An involvement counts as an activity on the same terms a contribution does: it has to carry
     * at least one of a start date, an end date or a research area.
     */
    @Query("SELECT COUNT(DISTINCT i.id) FROM Involvement i LEFT JOIN i.researchAreas ra " +
        "WHERE i.personInvolved.id = :personId " +
        "AND (i.dateFrom.year IS NOT NULL OR i.dateTo.year IS NOT NULL OR ra.id IS NOT NULL)")
    Integer countActivitiesForPerson(Integer personId);

    @Query("""
            SELECT i.id AS id,
                   i.involvementType AS involvementType
            FROM Involvement i
            WHERE i.personInvolved.id = :personId
            ORDER BY i.dateFrom.year DESC NULLS LAST, i.dateFrom.month DESC NULLS LAST,
                     i.dateFrom.day DESC NULLS LAST
        """)
    List<InvolvementIdType> findIdsAndTypesByPersonId(Integer personId);

    @Query("SELECT new rs.teslaris.core.dto.person.InvolvementPeriodDTO(" +
        "i.organisationUnit.id, i.dateFrom.year, i.dateFrom.month, i.dateFrom.day, " +
        "i.dateTo.year, i.dateTo.month, i.dateTo.day) FROM Involvement i " +
        "WHERE i.personInvolved.id = :personId AND i.organisationUnit IS NOT NULL " +
        "AND i.involvementType IN :involvementTypes")
    List<InvolvementPeriodDTO> findInvolvementPeriods(
        Integer personId, Collection<InvolvementType> involvementTypes);

    interface InvolvementIdType {
        Integer getId();

        InvolvementType getInvolvementType();
    }
}
