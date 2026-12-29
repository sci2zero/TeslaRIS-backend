package rs.teslaris.project.repository.project;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.project.model.project.PersonProjectContribution;

@Repository
public interface PersonProjectContributionRepository
    extends JpaRepository<PersonProjectContribution, Integer> {

    @Query("SELECT ppc.person.id FROM PersonProjectContribution ppc " +
        "WHERE ppc.project.id = :projectId AND ppc.person IS NOT NULL")
    List<Integer> findPersonIdsByProjectId(Integer projectId);

    @Query("SELECT ppc FROM PersonProjectContribution ppc " +
        "LEFT JOIN FETCH ppc.researchAreas WHERE ppc.project.id = :projectId")
    List<PersonProjectContribution> findByProjectId(Integer projectId);

    @Query("SELECT DISTINCT ppc.project.id FROM PersonProjectContribution ppc " +
        "WHERE ppc.person.id = :personId")
    List<Integer> findProjectIdsByPersonId(Integer personId);

    @Query("SELECT ppc FROM PersonProjectContribution ppc " +
        "WHERE ppc.project.id = :projectId AND ppc.person.id = :personId ORDER BY ppc.id")
    List<PersonProjectContribution> findByProjectIdAndPersonId(Integer projectId,
                                                               Integer personId);

    @Query("SELECT ppc.id AS id, n.firstname AS firstname, n.otherName AS otherName, " +
        "n.lastname AS lastname FROM PersonProjectContribution ppc " +
        "JOIN ppc.affiliationStatement a JOIN a.displayPersonName n " +
        "WHERE ppc.project.id = :projectId AND ppc.person IS NULL ORDER BY ppc.id")
    List<DisplayPersonName> findDisplayNamesOfUnlinkedByProjectId(Integer projectId);

    @Query("SELECT max(ppc.orderNumber) FROM PersonProjectContribution ppc " +
        "WHERE ppc.project.id = :projectId")
    Integer findMaxOrderNumberByProjectId(Integer projectId);

    interface DisplayPersonName {

        Integer getId();

        String getFirstname();

        String getOtherName();

        String getLastname();
    }
}
