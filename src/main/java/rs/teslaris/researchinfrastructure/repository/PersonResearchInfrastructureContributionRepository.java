package rs.teslaris.researchinfrastructure.repository;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.researchinfrastructure.model.PersonResearchInfrastructureContribution;

@Repository
public interface PersonResearchInfrastructureContributionRepository
    extends JpaRepository<PersonResearchInfrastructureContribution, Integer> {

    @Query("SELECT DISTINCT c.person.id FROM PersonResearchInfrastructureContribution c " +
        "WHERE c.researchInfrastructure.id = :researchInfrastructureId " +
        "AND c.person IS NOT NULL")
    List<Integer> findContributorPersonIds(Integer researchInfrastructureId);

    @Query("SELECT DISTINCT c.researchInfrastructure.id " +
        "FROM PersonResearchInfrastructureContribution c WHERE c.person.id = :personId")
    List<Integer> findResearchInfrastructureIdsByPersonId(Integer personId);

    List<PersonResearchInfrastructureContribution>
    findAllByResearchInfrastructureIdOrderByOrderNumberAsc(Integer researchInfrastructureId);

    List<PersonResearchInfrastructureContribution>
    findAllByResearchInfrastructureIdInOrderByOrderNumberAsc(
        Collection<Integer> researchInfrastructureIds);
}
