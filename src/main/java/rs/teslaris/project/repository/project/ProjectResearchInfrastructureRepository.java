package rs.teslaris.project.repository.project;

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
}
