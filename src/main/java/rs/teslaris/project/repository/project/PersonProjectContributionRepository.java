package rs.teslaris.project.repository.project;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.core.model.project.PersonProjectContributionType;
import rs.teslaris.project.dto.funding.PrincipalInvestigatorInstitutionDTO;
import rs.teslaris.project.model.project.PersonProjectContribution;

@Repository
public interface PersonProjectContributionRepository
    extends JpaRepository<PersonProjectContribution, Integer> {

    @Query("SELECT ppc.person.id FROM PersonProjectContribution ppc " +
        "WHERE ppc.project.id = :projectId AND ppc.person IS NOT NULL")
    List<Integer> findPersonIdsByProjectId(Integer projectId);

    @Query("SELECT ppc FROM PersonProjectContribution ppc " +
        "LEFT JOIN FETCH ppc.researchAreas WHERE ppc.project.id = :projectId")
    List<PersonProjectContribution> findByProjectId(Integer projectId);

    @Query("SELECT new rs.teslaris.project.dto.funding.PrincipalInvestigatorInstitutionDTO(" +
        "c.id, p.id, i.id) " +
        "FROM PersonProjectContribution c JOIN c.project p LEFT JOIN c.institutions i " +
        "WHERE c.person.id = :personId AND c.contributionType IN :contributionTypes " +
        "AND (:includeHidden = TRUE OR p.publicationCandidate IS NULL " +
        "OR p.publicationCandidate = TRUE)")
    List<PrincipalInvestigatorInstitutionDTO> findContributionInstitutions(
        Integer personId, Collection<PersonProjectContributionType> contributionTypes,
        boolean includeHidden);
}
