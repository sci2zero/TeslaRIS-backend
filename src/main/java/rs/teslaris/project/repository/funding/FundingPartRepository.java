package rs.teslaris.project.repository.funding;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.project.model.funding.FundingPart;

@Repository
public interface FundingPartRepository extends JpaRepository<FundingPart, Integer> {

    @Query("SELECT COUNT(fp) > 0 FROM FundingPart fp WHERE fp.amount.currency.id = :currencyId")
    boolean isCurrencyInUse(Integer currencyId);

    @Modifying
    @Query("UPDATE FundingPart fp SET fp.projectResearchInfrastructure = null " +
        "WHERE fp.projectResearchInfrastructure.id IN (SELECT pri.id " +
        "FROM ProjectResearchInfrastructure pri WHERE pri.project.id = :projectId)")
    void unlinkAllProjectResearchInfrastructuresOfProject(Integer projectId);

    @Modifying
    @Query("UPDATE FundingPart fp SET fp.projectResearchInfrastructure = null " +
        "WHERE fp.projectResearchInfrastructure.id IN (SELECT pri.id " +
        "FROM ProjectResearchInfrastructure pri " +
        "WHERE pri.researchInfrastructureId = :researchInfrastructureId)")
    void unlinkAllProjectResearchInfrastructuresOfResearchInfrastructure(
        Integer researchInfrastructureId);
}
