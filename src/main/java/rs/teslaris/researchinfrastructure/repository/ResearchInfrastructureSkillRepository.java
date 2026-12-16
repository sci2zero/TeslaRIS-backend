package rs.teslaris.researchinfrastructure.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureSkill;

@Repository
public interface ResearchInfrastructureSkillRepository
    extends JpaRepository<ResearchInfrastructureSkill, Integer> {
}
