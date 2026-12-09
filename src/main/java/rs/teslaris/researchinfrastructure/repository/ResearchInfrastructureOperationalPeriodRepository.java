package rs.teslaris.researchinfrastructure.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureOperationalPeriod;

@Repository
public interface ResearchInfrastructureOperationalPeriodRepository
    extends JpaRepository<ResearchInfrastructureOperationalPeriod, Integer> {
}
