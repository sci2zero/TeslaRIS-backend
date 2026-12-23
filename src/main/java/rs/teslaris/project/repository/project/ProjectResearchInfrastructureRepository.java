package rs.teslaris.project.repository.project;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.project.model.project.ProjectResearchInfrastructure;

@Repository
public interface ProjectResearchInfrastructureRepository
    extends JpaRepository<ProjectResearchInfrastructure, Integer> {

    @Modifying
    @Query("UPDATE ProjectResearchInfrastructure pri SET pri.deleted = true " +
        "WHERE pri.researchInfrastructureId = :researchInfrastructureId")
    void deleteAllForResearchInfrastructure(Integer researchInfrastructureId);

    @Modifying
    @Query("UPDATE ProjectResearchInfrastructure pri SET pri.deleted = true " +
        "WHERE pri.project.id = :projectId")
    void deleteAllForProject(Integer projectId);

    List<ProjectResearchInfrastructure> findAllByResearchInfrastructureId(
        Integer researchInfrastructureId);

    List<ProjectResearchInfrastructure> findAllByProjectId(Integer projectId);
}
