package rs.teslaris.revisioner.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.project.FundingQualityViewDTO;
import rs.teslaris.core.dto.project.ProjectQualityViewDTO;
import rs.teslaris.core.indexmodel.EntityType;
import rs.teslaris.core.indexrepository.OrganisationUnitIndexRepository;
import rs.teslaris.core.repository.commontypes.CountryRepository;
import rs.teslaris.core.repository.commontypes.LanguageRepository;
import rs.teslaris.core.repository.document.DocumentRepository;
import rs.teslaris.core.repository.document.PublisherRepository;
import rs.teslaris.core.repository.institution.OrganisationUnitRepository;
import rs.teslaris.core.repository.person.InvolvementRepository;
import rs.teslaris.core.repository.person.PersonRepository;
import rs.teslaris.core.revision.QualityUniquenessChecker;
import rs.teslaris.core.service.interfaces.commontypes.LanguageTagService;
import rs.teslaris.core.util.session.RestTemplateProvider;
import rs.teslaris.revisioner.model.EntityRevision;
import rs.teslaris.revisioner.model.qualityassessment.ConstraintEvaluationResult;
import rs.teslaris.revisioner.model.qualityassessment.DataQualityAssessment;
import rs.teslaris.revisioner.repository.DataQualityAssessmentRepository;
import rs.teslaris.revisioner.util.DataQualityCalculator;
import rs.teslaris.revisioner.util.ObjectMapperProvider;
import rs.teslaris.revisioner.util.RevisionHydratorRegistry;
import rs.teslaris.revisioner.util.dataquality.DataQualityAssessmentConfigurationLoader;
import rs.teslaris.revisioner.util.dataquality.DataQualityAssessmentIndexer;

/**
 * Runs against a profile of its own, because the bundled one does not declare these rules.
 */
public class ProjectAndFundingQualityRulesTest {

    private static final String PROFILE = "ptcris";

    private static final String VERSION = "1.1.0";

    private static final String ACRONYM_MISSING = "projectNameAbbreviationMissing";

    private static final String DATE_TO_BEFORE = "projectDateToBefore";

    private static final String GRANT_LINKED_TO_MULTIPLE_PROJECTS =
        "fundingGrantAgreementIdLinkedToMultipleProjects";

    private static final String SCIPROJ_ID_MISSING = "fundingSciProjIdMissing";

    private static final String SCIPROJ_ID_CODE = "SciPROJ_Funding_Id";

    // Declares the SciPROJ rule without an identifier code, so the check has nothing to look for
    private static final String VERSION_WITHOUT_IDENTIFIER_CODE = "1.0.9";

    private static final String PROFILE_JSON = """
        {
          "minimumRequiredScore": 60.0,
          "targetWeights": {},
          "dataQualityRemarks": {
            "projectNameAbbreviationMissing": {
              "title": {"en": "t"}, "message": {"en": "m"},
              "target": "Project.nameAbbreviation", "severity": "INFO",
              "dimension": "CONSISTENCY", "blocking": false, "points": 5,
              "usedForFairCompliance": true, "constraints": {}
            },
            "projectDateToBefore": {
              "title": {"en": "t"}, "message": {"en": "m"},
              "target": "Project.date", "severity": "ERROR",
              "dimension": "STRUCTURAL_CONSISTENCY", "blocking": true, "points": 3,
              "usedForFairCompliance": false, "constraints": {"minYear": 1950}
            },
            "fundingGrantAgreementIdLinkedToMultipleProjects": {
              "title": {"en": "t"}, "message": {"en": "m"},
              "target": "Funding.grantAgreementId", "severity": "ERROR",
              "dimension": "ACCURACY", "blocking": true, "points": 5,
              "usedForFairCompliance": false
            },
            "fundingSciProjIdMissing": {
              "title": {"en": "t"}, "message": {"en": "m"},
              "target": "Funding.identifier", "severity": "ERROR",
              "dimension": "CONSISTENCY", "blocking": true, "points": 5,
              "usedForFairCompliance": false,
              "constraints": {"identifierCode": "SciPROJ_Funding_Id"}
            }
          }
        }
        """;

    private static final String PROFILE_WITHOUT_IDENTIFIER_CODE_JSON = """
        {
          "minimumRequiredScore": 60.0,
          "targetWeights": {},
          "dataQualityRemarks": {
            "fundingSciProjIdMissing": {
              "title": {"en": "t"}, "message": {"en": "m"},
              "target": "Funding.identifier", "severity": "ERROR",
              "dimension": "CONSISTENCY", "blocking": true, "points": 5,
              "usedForFairCompliance": false
            }
          }
        }
        """;

    @TempDir
    static Path configurationDirectory;

    private RevisionHydratorRegistry revisionHydratorRegistry;

    private QualityUniquenessChecker fundingChecker;

    private DataQualityCalculator dataQualityCalculator;


    @BeforeAll
    static void loadProfile() throws IOException {
        var profileDirectory =
            Files.createDirectories(configurationDirectory.resolve(PROFILE));
        Files.writeString(profileDirectory.resolve(VERSION + ".json"), PROFILE_JSON);
        Files.writeString(profileDirectory.resolve(VERSION_WITHOUT_IDENTIFIER_CODE + ".json"),
            PROFILE_WITHOUT_IDENTIFIER_CODE_JSON);

        new DataQualityAssessmentConfigurationLoader(mock(LanguageTagService.class),
            configurationDirectory.toString());
    }

    // The loader is static, so the bundled profiles are put back for the other test classes.
    @AfterAll
    static void restoreBundledProfiles() {
        new DataQualityAssessmentConfigurationLoader(mock(LanguageTagService.class), "");
    }

    @BeforeEach
    void setUp() {
        revisionHydratorRegistry = mock(RevisionHydratorRegistry.class);
        fundingChecker = mock(QualityUniquenessChecker.class);
        when(fundingChecker.entityType()).thenReturn(EntityType.FUNDING.name());

        dataQualityCalculator = calculator(List.of(fundingChecker));
    }

    private DataQualityCalculator calculator(List<QualityUniquenessChecker> checkers) {
        return new DataQualityCalculator(
            revisionHydratorRegistry,
            mock(DocumentRepository.class),
            mock(PersonRepository.class),
            mock(OrganisationUnitRepository.class),
            mock(OrganisationUnitIndexRepository.class),
            mock(CountryRepository.class),
            mock(LanguageRepository.class),
            mock(PublisherRepository.class),
            mock(RestTemplateProvider.class),
            mock(DataQualityAssessmentIndexer.class),
            checkers,
            List.of(),
            mock(InvolvementRepository.class)
        );
    }

    @Test
    public void shouldReportMissingProjectAcronymWithoutBlocking() {
        var assessment = assess(new ProjectQualityViewDTO());

        assertFalse(issue(assessment, ACRONYM_MISSING).isBlocking());
        assertTrue(assessment.getValid());
    }

    @Test
    public void shouldReportMissingProjectAcronymWhenItHoldsOnlyThePlaceholder() {
        var project = new ProjectQualityViewDTO();
        project.setNameAbbreviation(List.of(content("Not Informed")));

        assertTrue(hasIssue(assess(project), ACRONYM_MISSING));
    }

    @Test
    public void shouldNotReportMissingProjectAcronymWhenItIsSet() {
        var project = new ProjectQualityViewDTO();
        project.setNameAbbreviation(List.of(content("TeslaRIS")));

        assertFalse(hasIssue(assess(project), ACRONYM_MISSING));
    }

    @Test
    public void shouldReportProjectEndDateBeforeTheConfiguredYear() {
        var project = new ProjectQualityViewDTO();
        project.setDateTo(FlexibleDateDTO.of(LocalDate.of(1949, 12, 31)));

        var assessment = assess(project);

        assertEquals(List.of("1949-12-31", "1950"),
            issue(assessment, DATE_TO_BEFORE).getParameters());
        assertFalse(assessment.getValid());
    }

    @Test
    public void shouldNotReportProjectEndDateInTheConfiguredYearOrWhenAbsent() {
        var project = new ProjectQualityViewDTO();
        assertFalse(hasIssue(assess(project), DATE_TO_BEFORE));

        project.setDateTo(FlexibleDateDTO.of(LocalDate.of(1950, 1, 1)));
        assertFalse(hasIssue(assess(project), DATE_TO_BEFORE));
    }

    @Test
    public void shouldReportGrantAgreementThatFundsAnotherProject() {
        when(fundingChecker.isGrantAgreementLinkedToOtherProject("101000001", 5, 1))
            .thenReturn(true);

        var assessment = assess(funding("101000001", 5));

        assertEquals(List.of("101000001"),
            issue(assessment, GRANT_LINKED_TO_MULTIPLE_PROJECTS).getParameters());
        assertFalse(assessment.getValid());
    }

    @Test
    public void shouldNotReportGrantAgreementThatFundsNoOtherProject() {
        var assessment = assess(funding("101000001", 5));

        verify(fundingChecker).isGrantAgreementLinkedToOtherProject("101000001", 5, 1);
        assertFalse(hasIssue(assessment, GRANT_LINKED_TO_MULTIPLE_PROJECTS));
    }

    @Test
    public void shouldNotCheckGrantAgreementWithoutAProjectOrAValue() {
        assess(funding("101000001", null));
        assess(funding(null, 5));

        verify(fundingChecker, never()).isGrantAgreementLinkedToOtherProject(any(), any(), any());
    }

    @Test
    public void shouldReportMissingSciProjIdentifierAsBlocking() {
        var assessment = assess(funding(null, null));

        verify(fundingChecker).hasOtherIdentifier(1, SCIPROJ_ID_CODE);
        var issue = issue(assessment, SCIPROJ_ID_MISSING);
        assertTrue(issue.isBlocking());
        assertEquals(List.of(SCIPROJ_ID_CODE), issue.getParameters());
        assertFalse(assessment.getValid());
    }

    @Test
    public void shouldNotReportSciProjIdentifierWhenTheFundingHasIt() {
        when(fundingChecker.hasOtherIdentifier(1, SCIPROJ_ID_CODE)).thenReturn(true);

        assertFalse(hasIssue(assess(funding(null, null)), SCIPROJ_ID_MISSING));
    }

    @Test
    public void shouldReportMissingSciProjIdentifierWhenNoCheckerAnswersForFundings() {
        var projectChecker = mock(QualityUniquenessChecker.class);
        when(projectChecker.entityType()).thenReturn(EntityType.PROJECT.name());
        when(projectChecker.hasOtherIdentifier(any(), any())).thenReturn(true);
        dataQualityCalculator = calculator(List.of(projectChecker));

        assertTrue(hasIssue(assess(funding(null, null)), SCIPROJ_ID_MISSING));
        verify(projectChecker, never()).hasOtherIdentifier(any(), any());
    }

    @Test
    public void shouldNotCheckSciProjIdentifierOfAFundingWithoutId() {
        var funding = funding(null, null);
        funding.setId(null);

        assertFalse(hasIssue(assess(funding), SCIPROJ_ID_MISSING));
        verify(fundingChecker, never()).hasOtherIdentifier(any(), any());
    }

    @Test
    public void shouldNotCheckSciProjIdentifierWhenTheProfileGivesNoIdentifierCode() {
        var assessment = assess(funding(null, null), EntityType.FUNDING, "Funding",
            VERSION_WITHOUT_IDENTIFIER_CODE);

        assertFalse(hasIssue(assessment, SCIPROJ_ID_MISSING));
        verify(fundingChecker, never()).hasOtherIdentifier(any(), any());
    }

    private FundingQualityViewDTO funding(String grantAgreementId, Integer projectId) {
        var funding = new FundingQualityViewDTO();
        funding.setId(1);
        funding.setGrantAgreementId(grantAgreementId);
        funding.setProjectId(projectId);

        return funding;
    }

    private MultilingualContentDTO content(String value) {
        return new MultilingualContentDTO(1, "EN", value, 1);
    }

    private DataQualityAssessment assess(ProjectQualityViewDTO dto) {
        return assess(dto, EntityType.PROJECT, "Project");
    }

    private DataQualityAssessment assess(FundingQualityViewDTO dto) {
        return assess(dto, EntityType.FUNDING, "Funding");
    }

    private DataQualityAssessment assess(Object dto, EntityType entityType, String target) {
        return assess(dto, entityType, target, VERSION);
    }

    private DataQualityAssessment assess(Object dto, EntityType entityType, String target,
                                         String version) {
        var objectMapper = ObjectMapperProvider.provideObjectmapper();

        when(revisionHydratorRegistry.getAssessmentDtoClass(entityType.name()))
            .thenAnswer(invocation -> dto.getClass());

        var assessment = DataQualityAssessment.builder()
            .revision(
                EntityRevision.builder().entityType(entityType.name()).entityId(1).build())
            .profileName(PROFILE)
            .profileVersion(version)
            .startedAt(Instant.now())
            .activitiesCount(0)
            .build();

        try {
            assertTrue(dataQualityCalculator.assessDataQuality(assessment,
                objectMapper.writeValueAsString(dto), objectMapper,
                mock(DataQualityAssessmentRepository.class), List.of(target)));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }

        return assessment;
    }

    private ConstraintEvaluationResult issue(DataQualityAssessment assessment, String issueKey) {
        return assessment.getIssues().stream()
            .filter(issue -> issueKey.equals(issue.getKey()))
            .findFirst()
            .orElseThrow();
    }

    private boolean hasIssue(DataQualityAssessment assessment, String issueKey) {
        return assessment.getIssues().stream()
            .anyMatch(issue -> issueKey.equals(issue.getKey()));
    }
}
