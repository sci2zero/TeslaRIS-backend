package rs.teslaris.researchinfrastructure.repository;

import java.util.List;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureRelation;

@Repository
public interface ResearchInfrastructureRelationRepository
    extends JpaRepository<ResearchInfrastructureRelation, Integer> {

    // Relations stay in place when the research infrastructure on the other end is deleted.
    @Query("SELECT r FROM ResearchInfrastructureRelation r " +
        "JOIN FETCH r.sourceResearchInfrastructure s " +
        "JOIN FETCH r.targetResearchInfrastructure t " +
        "WHERE (s.id = :researchInfrastructureId OR t.id = :researchInfrastructureId) " +
        "AND s.deleted = false AND t.deleted = false " +
        "ORDER BY r.relationType, r.id")
    List<ResearchInfrastructureRelation> findAllByResearchInfrastructureId(
        Integer researchInfrastructureId);

    @Query("SELECT r FROM ResearchInfrastructureRelation r " +
        "WHERE r.sourceResearchInfrastructure.id IN :sourceIds " +
        "AND r.relationType = " +
        "rs.teslaris.researchinfrastructure.model.ResearchInfrastructureRelationType.PART_OF")
    List<ResearchInfrastructureRelation> findPartOfRelationsBySourceIds(Set<Integer> sourceIds);
}
