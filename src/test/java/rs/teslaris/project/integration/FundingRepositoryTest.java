package rs.teslaris.project.integration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.annotation.Nullable;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.model.project.ProjectStatus;
import rs.teslaris.project.model.funding.Funding;
import rs.teslaris.project.model.project.Project;
import rs.teslaris.project.repository.funding.FundingRepository;

/**
 * Runs the grant agreement query against Postgres, where the soft-delete restriction applies.
 */
@SpringBootTest
@Transactional
public class FundingRepositoryTest {

    private static final String GRANT_ID = "ZZZ-GRANT-TEST";

    @Autowired
    private FundingRepository fundingRepository;

    @Autowired
    private EntityManager entityManager;

    private Project project;

    private Funding funding;


    @BeforeEach
    public void setUp() {
        project = persistProject(false);
        funding = persistFunding(project);
    }

    @Test
    public void shouldFindGrantAgreementOfAnotherProject() {
        persistFunding(persistProject(false));

        assertTrue(isLinkedToOtherProject());
    }

    @Test
    public void shouldIgnoreFundingsOfTheSameProject() {
        persistFunding(project);

        assertFalse(isLinkedToOtherProject());
    }

    @Test
    public void shouldIgnoreFundingsWithoutAProject() {
        persistFunding(null);

        assertFalse(isLinkedToOtherProject());
    }

    @Test
    public void shouldIgnoreFundingsOfADeletedProject() {
        persistFunding(persistProject(true));

        assertFalse(isLinkedToOtherProject());
    }

    private boolean isLinkedToOtherProject() {
        entityManager.flush();
        entityManager.clear();

        return fundingRepository.existsByGrantAgreementIdForOtherProject(GRANT_ID,
            project.getId(), funding.getId());
    }

    private Project persistProject(boolean deleted) {
        var newProject = new Project();
        newProject.setStatus(ProjectStatus.ONGOING);
        newProject.setDeleted(deleted);
        entityManager.persist(newProject);

        return newProject;
    }

    private Funding persistFunding(@Nullable Project fundedProject) {
        var newFunding = new Funding();
        newFunding.setGrantAgreementId(GRANT_ID);
        newFunding.setProject(fundedProject);
        entityManager.persist(newFunding);

        return newFunding;
    }
}
