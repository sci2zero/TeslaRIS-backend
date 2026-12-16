package rs.teslaris.researchinfrastructure.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureOperationalPeriod;

@Repository
public interface ResearchInfrastructureOperationalPeriodRepository
    extends JpaRepository<ResearchInfrastructureOperationalPeriod, Integer> {

    // A partial date counts from its start ("2024" as 1 January), undated periods go last.
    @Query("SELECT p FROM ResearchInfrastructureOperationalPeriod p " +
        "WHERE p.researchInfrastructure.id = :researchInfrastructureId " +
        "ORDER BY p.dateFrom.year DESC NULLS LAST, COALESCE(p.dateFrom.month, 1) DESC, " +
        "COALESCE(p.dateFrom.day, 1) DESC, p.id DESC")
    List<ResearchInfrastructureOperationalPeriod> findAllByResearchInfrastructureId(
        Integer researchInfrastructureId);
}
