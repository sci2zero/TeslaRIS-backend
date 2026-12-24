package rs.teslaris.researchinfrastructure.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureSkill;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureSkillType;

@Repository
public interface ResearchInfrastructureSkillRepository
    extends JpaRepository<ResearchInfrastructureSkill, Integer> {

    List<ResearchInfrastructureSkill> findAllByPersonIdOrderByIdAsc(Integer personId);

    @Query("SELECT s FROM ResearchInfrastructureSkill s " +
        "WHERE fk(s.researchInfrastructure) = :researchInfrastructureId")
    List<ResearchInfrastructureSkill> findAllByResearchInfrastructureId(
        Integer researchInfrastructureId);

    boolean existsByResearchInfrastructureTypeId(Integer researchInfrastructureTypeId);

    @Query("SELECT COUNT(s) > 0 FROM ResearchInfrastructureSkill s " +
        "LEFT JOIN s.researchInfrastructure ri LEFT JOIN s.researchInfrastructureType t " +
        "WHERE s.person.id = :personId AND s.skillType = :skillType " +
        "AND ((:researchInfrastructureId IS NULL AND ri IS NULL) " +
        "OR ri.id = :researchInfrastructureId) " +
        "AND ((:researchInfrastructureTypeId IS NULL AND t IS NULL) " +
        "OR t.id = :researchInfrastructureTypeId) " +
        "AND (:excludedSkillId IS NULL OR s.id <> :excludedSkillId)")
    boolean existsDuplicate(Integer personId, ResearchInfrastructureSkillType skillType,
                            Integer researchInfrastructureId,
                            Integer researchInfrastructureTypeId, Integer excludedSkillId);
}
