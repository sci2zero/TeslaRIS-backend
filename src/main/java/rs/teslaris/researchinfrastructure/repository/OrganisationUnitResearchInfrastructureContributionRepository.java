package rs.teslaris.researchinfrastructure.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import rs.teslaris.researchinfrastructure.model.OrganisationUnitResearchInfrastructureContribution;

@Repository
public interface OrganisationUnitResearchInfrastructureContributionRepository
    extends JpaRepository<OrganisationUnitResearchInfrastructureContribution, Integer> {
}
