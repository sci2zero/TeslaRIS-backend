package rs.teslaris.project.repository.funding;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.core.dto.funding.FundingPartAttributionDTO;
import rs.teslaris.core.model.project.PersonProjectInvestigationRole;
import rs.teslaris.project.dto.funding.OrganisationUnitFundingPartDTO;
import rs.teslaris.project.model.funding.FundingPart;

@Repository
public interface FundingPartRepository extends JpaRepository<FundingPart, Integer> {

    String VISIBLE_PROJECT_AND_FUNDING =
        "AND (:includeHidden = TRUE OR ((p.publicationCandidate IS NULL " +
            "OR p.publicationCandidate = TRUE) AND (f.publicationCandidate IS NULL " +
            "OR f.publicationCandidate = TRUE)))";

    @Query("SELECT COUNT(fp) > 0 FROM FundingPart fp WHERE fp.amount.currency.id = :currencyId")
    boolean isCurrencyInUse(Integer currencyId);

    @Query("SELECT DISTINCT new rs.teslaris.core.dto.funding.FundingPartAttributionDTO(" +
        "fp.id, f.id, p.id, f.dateFrom, fp.amount.amount, fp.amount.currency.code) " +
        "FROM FundingPart fp JOIN fp.funding f JOIN fp.organisationUnitContribution oc " +
        "JOIN oc.project p " +
        "WHERE oc.organisationUnit.id IN :organisationUnitIds AND f.dateFrom IS NOT NULL " +
        VISIBLE_PROJECT_AND_FUNDING)
    List<FundingPartAttributionDTO> findAttributionsForOrganisationUnits(
        Collection<Integer> organisationUnitIds, boolean includeHidden);

    @Query("SELECT DISTINCT new rs.teslaris.project.dto.funding.OrganisationUnitFundingPartDTO(" +
        "fp.id, f.id, p.id, f.dateFrom, fp.amount.amount, fp.amount.currency.code, " +
        "oc.organisationUnit.id) " +
        "FROM FundingPart fp JOIN fp.funding f JOIN fp.organisationUnitContribution oc " +
        "JOIN oc.project p " +
        "WHERE p.id IN :projectIds AND oc.organisationUnit IS NOT NULL " +
        "AND f.dateFrom IS NOT NULL " + VISIBLE_PROJECT_AND_FUNDING)
    List<OrganisationUnitFundingPartDTO> findOrganisationUnitPartsForProjects(
        Collection<Integer> projectIds, boolean includeHidden);

    @Query("SELECT DISTINCT new rs.teslaris.core.dto.funding.FundingPartAttributionDTO(" +
        "fp.id, f.id, p.id, f.dateFrom, fp.amount.amount, fp.amount.currency.code) " +
        "FROM FundingPart fp JOIN fp.funding f JOIN fp.personContribution c " +
        "JOIN c.project p " +
        "WHERE c.person.id = :personId AND c.investigationRole IS NOT NULL " +
        "AND c.investigationRole <> :excludedRole AND f.dateFrom IS NOT NULL " +
        VISIBLE_PROJECT_AND_FUNDING)
    List<FundingPartAttributionDTO> findDirectAttributionsForPerson(
        Integer personId, PersonProjectInvestigationRole excludedRole, boolean includeHidden);
}
