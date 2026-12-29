package rs.teslaris.revisioner.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.document.DocumentDTO;
import rs.teslaris.core.dto.document.MonographDTO;
import rs.teslaris.core.dto.document.PersonDocumentContributionDTO;
import rs.teslaris.core.dto.document.ProceedingsResponseDTO;
import rs.teslaris.core.dto.document.ThesisResponseDTO;
import rs.teslaris.core.dto.person.PersonNameDTO;
import rs.teslaris.core.dto.person.PersonSnapshotDTO;
import rs.teslaris.core.dto.person.PersonalInfoDTO;
import rs.teslaris.core.dto.person.PrizeResponseDTO;
import rs.teslaris.core.dto.person.involvement.EmploymentDTO;
import rs.teslaris.core.indexmodel.DocumentPublicationType;
import rs.teslaris.core.indexmodel.EntityType;
import rs.teslaris.core.indexrepository.OrganisationUnitIndexRepository;
import rs.teslaris.core.model.document.MonographType;
import rs.teslaris.core.model.person.EmploymentPosition;
import rs.teslaris.core.repository.commontypes.CountryRepository;
import rs.teslaris.core.repository.commontypes.LanguageRepository;
import rs.teslaris.core.repository.document.DocumentRepository;
import rs.teslaris.core.repository.document.PublisherRepository;
import rs.teslaris.core.repository.institution.OrganisationUnitRepository;
import rs.teslaris.core.repository.person.InvolvementRepository;
import rs.teslaris.core.repository.person.PersonRepository;
import rs.teslaris.core.service.interfaces.commontypes.LanguageTagService;
import rs.teslaris.core.util.session.RestTemplateProvider;
import rs.teslaris.revisioner.model.EntityRevision;
import rs.teslaris.revisioner.model.qualityassessment.ConstraintEvaluationResult;
import rs.teslaris.revisioner.model.qualityassessment.DataQualityAssessment;
import rs.teslaris.revisioner.model.qualityassessment.IssueSeverity;
import rs.teslaris.revisioner.repository.DataQualityAssessmentRepository;
import rs.teslaris.revisioner.util.DataQualityCalculator;
import rs.teslaris.revisioner.util.ObjectMapperProvider;
import rs.teslaris.revisioner.util.RevisionHydratorRegistry;
import rs.teslaris.revisioner.util.dataquality.DataQualityAssessmentConfigurationLoader;
import rs.teslaris.revisioner.util.dataquality.DataQualityAssessmentIndexer;

public class DataQualityCalculatorTest {

    private static final String PROFILE = "ptcris";

    private static final String VERSION = "1.0.0";

    private static final String CONTRIBUTORS_MISSING = "contributorsMissing";

    private static final String NO_MANAGED_CONTRIBUTOR = "noManagedContributor";

    private static final String TITLE_MISSING = "titleMissing";

    private static final String CIENCIA_ID_MISSING = "cienciaIdMissing";

    private static final String BIOGRAPHY_MISSING = "biographyMissing";

    private static final String ACTIVITY_RESEARCH_AREAS_MISSING = "activityResearchAreasMissing";

    private static final String PRIZE_DATE_MISSING = "prizeDateMissing";

    private static final String NAME_MISSING = "nameMissing";

    private static final String EMPLOYMENT_POSITION_MISSING = "employmentPositionMissing";

    private static final List<String> TARGETS = List.of("Document");

    private static final List<String> PERSON_TARGETS = List.of("Person", "Contact", "Activity");

    // 17 FAIR points on Person and Contact, 3 on Activity.
    private static final double PERSON_FAIR_TOTAL = 20.0;

    private RevisionHydratorRegistry revisionHydratorRegistry;

    private DataQualityAssessmentRepository dataQualityAssessmentRepository;

    private DataQualityCalculator dataQualityCalculator;

    @BeforeAll
    static void loadProfiles() {
        new DataQualityAssessmentConfigurationLoader(mock(LanguageTagService.class), "");
    }

    @BeforeEach
    void setUp() {
        revisionHydratorRegistry = mock(RevisionHydratorRegistry.class);
        dataQualityAssessmentRepository = mock(DataQualityAssessmentRepository.class);

        dataQualityCalculator = new DataQualityCalculator(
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
            List.of(),
            List.of(),
            mock(InvolvementRepository.class)
        );
    }

    @Test
    public void shouldNotReportMissingContributorsForProceedings() {
        var proceedings = new ProceedingsResponseDTO();

        var assessment = assess(proceedings, DocumentPublicationType.PROCEEDINGS);

        assertFalse(hasIssue(assessment, CONTRIBUTORS_MISSING));
    }

    @Test
    public void shouldNotReportMissingContributorsForEditedBook() {
        var monograph = new MonographDTO();
        monograph.setMonographType(MonographType.EDITED_BOOK);

        var assessment = assess(monograph, DocumentPublicationType.MONOGRAPH);

        assertFalse(hasIssue(assessment, CONTRIBUTORS_MISSING));
    }

    @Test
    public void shouldReportMissingContributorsForResearchMonograph() {
        var monograph = new MonographDTO();
        monograph.setMonographType(MonographType.RESEARCH_MONOGRAPH);

        var assessment = assess(monograph, DocumentPublicationType.MONOGRAPH);

        assertTrue(hasIssue(assessment, CONTRIBUTORS_MISSING));
    }

    @Test
    public void shouldNotReportMissingManagedContributorForEditedBook() {
        var monograph = new MonographDTO();
        monograph.setMonographType(MonographType.EDITED_BOOK);
        monograph.setContributions(List.of(unmanagedContribution()));

        var assessment = assess(monograph, DocumentPublicationType.MONOGRAPH);

        assertFalse(hasIssue(assessment, NO_MANAGED_CONTRIBUTOR));
        assertFalse(hasIssue(assessment, CONTRIBUTORS_MISSING));
    }

    @Test
    public void shouldReportMissingManagedContributorForResearchMonograph() {
        var monograph = new MonographDTO();
        monograph.setMonographType(MonographType.RESEARCH_MONOGRAPH);
        monograph.setContributions(List.of(unmanagedContribution()));

        var assessment = assess(monograph, DocumentPublicationType.MONOGRAPH);

        assertTrue(hasIssue(assessment, NO_MANAGED_CONTRIBUTOR));
        assertFalse(hasIssue(assessment, CONTRIBUTORS_MISSING));
    }

    @Test
    public void shouldReportMissingTitleWhenTitleIsEmpty() {
        var proceedings = new ProceedingsResponseDTO();
        proceedings.setTitle(List.of());

        var assessment = assess(proceedings, DocumentPublicationType.PROCEEDINGS);

        assertTrue(hasIssue(assessment, TITLE_MISSING));
    }

    @Test
    public void shouldReportMissingTitleWhenOnlyEntryIsNotInformed() {
        var proceedings = new ProceedingsResponseDTO();
        proceedings.setTitle(List.of(title("EN", "Not Informed")));

        var assessment = assess(proceedings, DocumentPublicationType.PROCEEDINGS);

        assertTrue(hasIssue(assessment, TITLE_MISSING));
    }

    @Test
    public void shouldReportMissingTitleWhenNotInformedIsLowercase() {
        var proceedings = new ProceedingsResponseDTO();
        proceedings.setTitle(List.of(title("EN", "not informed")));

        var assessment = assess(proceedings, DocumentPublicationType.PROCEEDINGS);

        assertTrue(hasIssue(assessment, TITLE_MISSING));
    }

    @Test
    public void shouldReportMissingTitleWhenEveryEntryIsNotInformed() {
        var proceedings = new ProceedingsResponseDTO();
        proceedings.setTitle(List.of(title("SR", "Not informed"), title("EN", " NOT INFORMED ")));

        var assessment = assess(proceedings, DocumentPublicationType.PROCEEDINGS);

        assertTrue(hasIssue(assessment, TITLE_MISSING));
    }

    @Test
    public void shouldNotReportMissingTitleWhenAnyEntryHasRealValue() {
        var proceedings = new ProceedingsResponseDTO();
        proceedings.setTitle(
            List.of(title("SR", "Not Informed"), title("EN", "Proceedings of a Conference")));

        var assessment = assess(proceedings, DocumentPublicationType.PROCEEDINGS);

        assertFalse(hasIssue(assessment, TITLE_MISSING));
    }

    @Test
    public void shouldNotReportMissingTitleWhenTitleHasRealValue() {
        var proceedings = new ProceedingsResponseDTO();
        proceedings.setTitle(List.of(title("EN", "Proceedings of a Conference")));

        var assessment = assess(proceedings, DocumentPublicationType.PROCEEDINGS);

        assertFalse(hasIssue(assessment, TITLE_MISSING));
    }

    @Test
    public void shouldKeepFairScoreAtOrAboveZeroWhenOneRuleFailsManyTimes() {
        var person = personWithIncompleteEmployments(10);

        var assessment = assess(person);

        assertEquals(10, occurrencesOf(assessment, ACTIVITY_RESEARCH_AREAS_MISSING));
        assertTrue(assessment.getQualityScoreFair() >= 0.0);
    }

    @Test
    public void shouldDeductFairPointsOncePerRuleRegardlessOfOccurrenceCount() {
        var assessment = assess(personWithIncompleteEmployments(10));

        assertTrue(hasIssue(assessment, CIENCIA_ID_MISSING));
        assertTrue(hasIssue(assessment, BIOGRAPHY_MISSING));

        // 20 FAIR points, less 9 + 3 + 3.
        assertEquals(25.0, assessment.getQualityScoreFair(), 0.001);
    }

    @Test
    public void shouldScoreTheSameWhateverTheNumberOfOccurrences() {
        var one = assess(personWithIncompleteEmployments(1));
        var many = assess(personWithIncompleteEmployments(10));

        assertEquals(1, occurrencesOf(one, ACTIVITY_RESEARCH_AREAS_MISSING));
        assertEquals(10, occurrencesOf(many, ACTIVITY_RESEARCH_AREAS_MISSING));

        assertEquals(one.getQualityScoreFair(), many.getQualityScoreFair(), 0.001);
        assertEquals(one.getQualityScore(), many.getQualityScore(), 0.001);
    }

    @Test
    public void shouldCountPassedRulesAsRulesNotEvaluations() {
        var assessment = assess(personWithIncompleteEmployments(10));

        var totalRuleCount = DataQualityAssessmentConfigurationLoader.getTotalRuleCount(
            PROFILE, VERSION, PERSON_TARGETS);

        assertTrue(assessment.getPassedRules() >= 0);
        assertEquals(totalRuleCount - (int) distinctFailedRules(assessment),
            assessment.getPassedRules().intValue());
        assertTrue(assessment.getErrorFailedRules() + assessment.getWarningFailedRules() >
            distinctFailedRules(assessment));
    }

    @Test
    public void shouldDeductOncePerRulePerActivityWhenScoringActivities() {
        var two = assess(personWithIncompleteEmployments(2));
        var one = assess(personWithIncompleteEmployments(1));

        assertEquals(2, two.getActivitiesCount().intValue());
        assertEquals(1, one.getActivitiesCount().intValue());

        assertTrue(one.getActivityScoreSum() > 0.0);
        assertEquals(2 * one.getActivityScoreSum(), two.getActivityScoreSum(), 0.001);
    }

    @Test
    public void shouldDeductPrizePointsOncePerRuleWhenEveryPrizeFails() {
        var person = personWithIncompleteEmployments(0);
        person.setPrizes(
            IntStream.range(0, 5)
                .mapToObj(index -> {
                    var prize = new PrizeResponseDTO();
                    prize.setDateFrom(null);
                    prize.setResearchAreas(new ArrayList<>());
                    return prize;
                })
                .collect(Collectors.toCollection(ArrayList::new)));

        var assessment = assess(person);

        assertEquals(5, occurrencesOf(assessment, PRIZE_DATE_MISSING));

        // 20 FAIR points, less 9 + 3 + 1 + 1.
        assertEquals(30.0, assessment.getQualityScoreFair(), 0.001);
    }

    @Test
    public void shouldNotReportMissingEmploymentPositionWhenTheHierarchyEntryIsSet() {
        var person = personWithIncompleteEmployments(1);
        person.getEmployments().getFirst().setEmploymentPositionId(7);

        var assessment = assess(person);

        assertFalse(hasIssue(assessment, EMPLOYMENT_POSITION_MISSING));
    }

    @Test
    public void shouldNotReportMissingEmploymentPositionWhenTheEnumIsSet() {
        var person = personWithIncompleteEmployments(1);
        person.getEmployments().getFirst()
            .setEmploymentPosition(EmploymentPosition.FULL_PROFESSOR);

        var assessment = assess(person);

        assertFalse(hasIssue(assessment, EMPLOYMENT_POSITION_MISSING));
    }

    @Test
    public void shouldReportMissingEmploymentPositionWhenNeitherRepresentationIsSet() {
        var assessment = assess(personWithIncompleteEmployments(1));

        assertTrue(hasIssue(assessment, EMPLOYMENT_POSITION_MISSING));
    }

    @Test
    public void shouldAssessAPersonWithNoNameAtAll() {
        var person = personWithIncompleteEmployments(0);
        person.setPersonName(null);
        person.setPersonOtherNames(null);

        var assessment = assess(person);

        assertTrue(hasIssue(assessment, NAME_MISSING));
        assertTrue(assessment.getQualityScoreFair() >= 0.0);
    }

    @Test
    public void shouldNeverReportAFairScoreOutsideZeroToHundred() {
        for (var employmentCount : List.of(0, 1, 5, 25)) {
            var assessment = assess(personWithIncompleteEmployments(employmentCount));

            assertTrue(assessment.getQualityScoreFair() >= 0.0);
            assertTrue(assessment.getQualityScoreFair() <= 100.0);
            assertTrue(assessment.getQualityScore() >= 0.0);
            assertTrue(assessment.getQualityScore() <= 100.0);
            assertEquals(PERSON_FAIR_TOTAL, assessment.getTotalPointsFair(), 0.001);
        }
    }

    private MultilingualContentDTO title(String languageTag, String content) {
        return new MultilingualContentDTO(1, languageTag, content, 1);
    }

    private PersonDocumentContributionDTO unmanagedContribution() {
        var contribution = new PersonDocumentContributionDTO();
        contribution.setPersonId(null);
        return contribution;
    }

    private DataQualityAssessment assessThesis(FlexibleDateDTO topicAcceptanceDate,
                                               FlexibleDateDTO thesisDefenceDate) {
        var thesis = new ThesisResponseDTO();
        thesis.setTopicAcceptanceDate(topicAcceptanceDate);
        thesis.setThesisDefenceDate(thesisDefenceDate);
        return assess(thesis, DocumentPublicationType.THESIS);
    }

    @Test
    public void shouldReportDefenceBeforeAcceptanceOnlyWhenCertainForPartialDates() {
        assertFalse(hasIssue(assessThesis(new FlexibleDateDTO(2025, 3, null, null),
            new FlexibleDateDTO(2025, null, null, null)), "defenceBeforeAcceptance"));
        assertTrue(hasIssue(assessThesis(new FlexibleDateDTO(2025, null, null, null),
            new FlexibleDateDTO(2024, 12, null, null)), "defenceBeforeAcceptance"));
    }

    @Test
    public void shouldReportTopicAcceptanceBeforeMinYearForPartialDates() {
        assertTrue(hasIssue(assessThesis(new FlexibleDateDTO(1949, null, null, null), null),
            "topicAcceptanceDateBefore"));
        assertFalse(hasIssue(assessThesis(new FlexibleDateDTO(1950, null, null, null), null),
            "topicAcceptanceDateBefore"));
    }

    @Test
    public void shouldReportFutureThesisDatesOnlyWhenCertainForPartialDates() {
        var currentYear = LocalDate.now().getYear();

        assertFalse(hasIssue(assessThesis(new FlexibleDateDTO(currentYear, null, null, null),
            null), "topicAcceptanceDateFuture"));
        assertTrue(hasIssue(assessThesis(new FlexibleDateDTO(currentYear + 1, null, null, null),
            null), "topicAcceptanceDateFuture"));
        assertFalse(hasIssue(assessThesis(null,
            new FlexibleDateDTO(currentYear + 1, null, null, null)), "defenceTooFarInFuture"));
        assertTrue(hasIssue(assessThesis(null,
            new FlexibleDateDTO(currentYear + 2, null, null, null)), "defenceTooFarInFuture"));
    }

    private DataQualityAssessment assess(DocumentDTO dto,
                                         DocumentPublicationType entityType) {
        return assess(dto, entityType.name(), TARGETS);
    }

    private DataQualityAssessment assess(PersonSnapshotDTO dto) {
        return assess(dto, EntityType.PERSON.name(), PERSON_TARGETS);
    }

    private DataQualityAssessment assess(Object dto, String entityType, List<String> targets) {
        var objectMapper = ObjectMapperProvider.provideObjectmapper();

        when(revisionHydratorRegistry.getAssessmentDtoClass(entityType))
            .thenAnswer(invocation -> dto.getClass());

        var assessment = DataQualityAssessment.builder()
            .revision(EntityRevision.builder().entityType(entityType).entityId(1).build())
            .profileName(PROFILE)
            .profileVersion(VERSION)
            .startedAt(Instant.now())
            .activitiesCount(0)
            .build();

        try {
            var assessed = dataQualityCalculator.assessDataQuality(
                assessment,
                objectMapper.writeValueAsString(dto),
                objectMapper,
                dataQualityAssessmentRepository,
                targets
            );

            assertTrue(assessed);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        return assessment;
    }

    private PersonSnapshotDTO personWithIncompleteEmployments(int employmentCount) {
        var person = new PersonSnapshotDTO();
        person.setPersonalInfo(new PersonalInfoDTO());
        person.setBiography(List.of());

        var name = new PersonNameDTO();
        name.setFirstname("Ime");
        name.setLastname("Prezime");
        person.setPersonName(name);
        person.setPersonOtherNames(new ArrayList<>());

        person.setEmployments(
            IntStream.range(0, employmentCount)
                .mapToObj(index -> {
                    var employment = new EmploymentDTO();
                    employment.setDateFrom(new FlexibleDateDTO(2020, 1, 1, null));
                    employment.setResearchAreasId(new HashSet<>());
                    return employment;
                })
                .collect(Collectors.toCollection(ArrayList::new)));

        return person;
    }

    private long occurrencesOf(DataQualityAssessment assessment, String issueKey) {
        return assessment.getIssues().stream()
            .filter(issue -> issueKey.equals(issue.getKey()))
            .count();
    }

    private long distinctFailedRules(DataQualityAssessment assessment) {
        return assessment.getIssues().stream()
            .filter(issue -> issue.getSeverity() == IssueSeverity.ERROR ||
                issue.getSeverity() == IssueSeverity.WARNING)
            .map(ConstraintEvaluationResult::getKey)
            .distinct()
            .count();
    }

    private boolean hasIssue(DataQualityAssessment assessment, String issueKey) {
        return assessment.getIssues().stream()
            .anyMatch(issue -> issueKey.equals(issue.getKey()));
    }
}
