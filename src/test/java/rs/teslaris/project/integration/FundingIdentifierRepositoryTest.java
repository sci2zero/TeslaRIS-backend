package rs.teslaris.project.integration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.model.identifier.Identifier;
import rs.teslaris.project.model.funding.Funding;
import rs.teslaris.project.model.identifier.FundingIdentifier;
import rs.teslaris.project.repository.identifier.FundingIdentifierRepository;

/**
 * Runs the identifier code query against Postgres, where the soft-delete restrictions apply.
 */
@SpringBootTest
@Transactional
public class FundingIdentifierRepositoryTest {

    private static final String CODE = "ZZZ_Funding_Code_Test";

    private static final String OTHER_CODE = "ZZZ_Other_Code_Test";

    @Autowired
    private FundingIdentifierRepository fundingIdentifierRepository;

    @Autowired
    private EntityManager entityManager;

    private Funding funding;


    @BeforeEach
    public void setUp() {
        funding = persistFunding();
    }

    @Test
    public void shouldFindIdentifierWithTheCode() {
        persistFundingIdentifier(funding, persistIdentifier(CODE));

        assertTrue(hasIdentifier(funding, CODE));
    }

    @Test
    public void shouldIgnoreIdentifierWithAnotherCode() {
        persistFundingIdentifier(funding, persistIdentifier(OTHER_CODE));

        assertFalse(hasIdentifier(funding, CODE));
    }

    @Test
    public void shouldIgnoreIdentifierOfAnotherFunding() {
        persistFundingIdentifier(persistFunding(), persistIdentifier(CODE));

        assertFalse(hasIdentifier(funding, CODE));
    }

    private boolean hasIdentifier(Funding fundingToCheck, String code) {
        entityManager.flush();
        entityManager.clear();

        return fundingIdentifierRepository.existsByFundingIdAndIdentifierCode(
            fundingToCheck.getId(), code);
    }

    private Funding persistFunding() {
        var newFunding = new Funding();
        entityManager.persist(newFunding);

        return newFunding;
    }

    private Identifier persistIdentifier(String code) {
        var identifier = new Identifier();
        identifier.setCode(code);
        entityManager.persist(identifier);

        return identifier;
    }

    private void persistFundingIdentifier(Funding owner, Identifier identifier) {
        var fundingIdentifier = new FundingIdentifier();
        fundingIdentifier.setFunding(owner);
        fundingIdentifier.setIdentifier(identifier);
        fundingIdentifier.setValue("ZZZ-VALUE");
        entityManager.persist(fundingIdentifier);
    }
}
