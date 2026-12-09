package rs.teslaris.researchinfrastructure.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import rs.teslaris.researchinfrastructure.model.PersonResearchInfrastructureContribution;

@Repository
public interface PersonResearchInfrastructureContributionRepository
    extends JpaRepository<PersonResearchInfrastructureContribution, Integer> {
}
