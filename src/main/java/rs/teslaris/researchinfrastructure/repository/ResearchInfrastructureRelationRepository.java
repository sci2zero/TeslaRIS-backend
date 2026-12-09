package rs.teslaris.researchinfrastructure.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureRelation;

@Repository
public interface ResearchInfrastructureRelationRepository
    extends JpaRepository<ResearchInfrastructureRelation, Integer> {
}
