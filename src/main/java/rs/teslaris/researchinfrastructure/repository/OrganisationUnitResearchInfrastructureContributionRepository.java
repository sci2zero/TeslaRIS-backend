package rs.teslaris.researchinfrastructure.repository;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import rs.teslaris.researchinfrastructure.model.OrganisationUnitResearchInfrastructureContribution;

@Repository
public interface OrganisationUnitResearchInfrastructureContributionRepository
    extends JpaRepository<OrganisationUnitResearchInfrastructureContribution, Integer> {

    List<OrganisationUnitResearchInfrastructureContribution>
    findAllByResearchInfrastructureIdOrderByOrderNumberAsc(Integer researchInfrastructureId);

    List<OrganisationUnitResearchInfrastructureContribution>
    findAllByResearchInfrastructureIdInAndOrganisationUnitIdInOrderByOrderNumberAsc(
        Collection<Integer> researchInfrastructureIds, Collection<Integer> organisationUnitIds);
}
