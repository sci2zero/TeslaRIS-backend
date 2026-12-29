package rs.teslaris.project.unit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import rs.teslaris.project.repository.funding.FundingRepository;
import rs.teslaris.project.repository.identifier.FundingIdentifierRepository;
import rs.teslaris.project.revision.FundingQualityUniquenessChecker;

public class FundingQualityUniquenessCheckerTest {

    private static final String SCIPROJ_ID_CODE = "SciPROJ_Funding_Id";

    private FundingIdentifierRepository fundingIdentifierRepository;

    private FundingQualityUniquenessChecker checker;


    @BeforeEach
    void setUp() {
        fundingIdentifierRepository = mock(FundingIdentifierRepository.class);
        checker = new FundingQualityUniquenessChecker(mock(FundingRepository.class),
            fundingIdentifierRepository);
    }

    @Test
    public void shouldFindOtherIdentifierOfTheFunding() {
        when(fundingIdentifierRepository.existsByFundingIdAndIdentifierCode(1, SCIPROJ_ID_CODE))
            .thenReturn(true);

        assertTrue(checker.hasOtherIdentifier(1, SCIPROJ_ID_CODE));
    }

    @Test
    public void shouldNotFindOtherIdentifierTheFundingDoesNotHave() {
        assertFalse(checker.hasOtherIdentifier(1, SCIPROJ_ID_CODE));
    }
}
