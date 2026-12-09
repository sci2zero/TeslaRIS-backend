package rs.teslaris.researchinfrastructure.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructure;

@Repository
public interface ResearchInfrastructureRepository
    extends JpaRepository<ResearchInfrastructure, Integer> {

    @Query("SELECT COUNT(ri) > 0 FROM ResearchInfrastructure ri JOIN ri.types t " +
        "WHERE t.id = :typeId")
    boolean isTypeInUse(Integer typeId);
}
