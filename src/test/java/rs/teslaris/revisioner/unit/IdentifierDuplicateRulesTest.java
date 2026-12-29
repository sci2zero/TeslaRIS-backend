package rs.teslaris.revisioner.unit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEFAULTS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.stubbing.Answer;
import org.springframework.web.client.RestTemplate;
import rs.teslaris.core.dto.commontypes.GeoLocationDTO;
import rs.teslaris.core.dto.document.ProceedingsResponseDTO;
import rs.teslaris.core.dto.institution.OrganisationUnitDTO;
import rs.teslaris.core.dto.person.PersonSnapshotDTO;
import rs.teslaris.core.dto.person.PersonalInfoDTO;
import rs.teslaris.core.dto.project.FundingQualityViewDTO;
import rs.teslaris.core.dto.project.ProjectQualityViewDTO;
import rs.teslaris.core.indexmodel.DocumentPublicationType;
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
import rs.teslaris.revisioner.model.qualityassessment.DataQualityAssessment;
import rs.teslaris.revisioner.repository.DataQualityAssessmentRepository;
import rs.teslaris.revisioner.util.DataQualityCalculator;
import rs.teslaris.revisioner.util.ObjectMapperProvider;
import rs.teslaris.revisioner.util.RevisionHydratorRegistry;
import rs.teslaris.revisioner.util.dataquality.DataQualityAssessmentConfigurationLoader;
import rs.teslaris.revisioner.util.dataquality.DataQualityAssessmentIndexer;

/**
 * Every identifier here is already used by another record, so only its own validity decides
 * whether the duplicate is reported. The profile is generated, with one format for all of them.
 */
public class IdentifierDuplicateRulesTest {

    private static final String PROFILE = "ptcris";

    private static final String VERSION = "1.1.0";

    private static final String VALID = "valid-1";

    private static final String MALFORMED = "N/A";

    private static final String WELL_FORMED_BUT_TOO_LONG = "valid-123456789";

    private static final Answer<Object> EVERY_IDENTIFIER_IS_TAKEN = invocation ->
        boolean.class.equals(invocation.getMethod().getReturnType()) ? true :
            RETURNS_DEFAULTS.answer(invocation);

    @TempDir
    static Path configurationDirectory;

    private RevisionHydratorRegistry revisionHydratorRegistry;

    private DataQualityCalculator dataQualityCalculator;


    @BeforeAll
    static void loadProfile() throws IOException {
        var rules = Stream.concat(identifiersWithFormat(), Stream.of(nationalId()))
            .flatMap(identifier -> Stream.of(
                rule(identifier.duplicateKey(), true, ""),
                rule(identifier.formatKey(), false, "\"pattern\": \"^valid-[0-9]+$\""),
                rule(identifier.tooLongKey(), false, "\"maxLength\": 10")))
            .collect(Collectors.joining(","));

        var profileDirectory =
            Files.createDirectories(configurationDirectory.resolve(PROFILE));
        Files.writeString(profileDirectory.resolve(VERSION + ".json"), """
            {
              "minimumRequiredScore": 0.0,
              "targetWeights": {},
              "dataQualityRemarks": {%s}
            }
            """.formatted(rules));

        new DataQualityAssessmentConfigurationLoader(mock(LanguageTagService.class),
            configurationDirectory.toString());
    }

    // The loader is static, so the bundled profiles are put back for the other test classes.
    @AfterAll
    static void restoreBundledProfiles() {
        new DataQualityAssessmentConfigurationLoader(mock(LanguageTagService.class), "");
    }

    private static String rule(String key, boolean blocking, String constraints) {
        return """
            "%s": {
              "title": {"en": "t"}, "message": {"en": "m"},
              "target": "Record.identifier", "severity": "ERROR",
              "dimension": "ACCURACY", "blocking": %s, "points": 1,
              "usedForFairCompliance": false, "constraints": {%s}
            }
            """.formatted(key, blocking, constraints);
    }

    private static Stream<Identifier> identifiersWithFormat() {
        return Stream.of(
            document("duplicateDoi", "invalidDoiFormat", "doiTooLong",
                ProceedingsResponseDTO::setDoi),
            document("duplicateHandle", "invalidHandleFormat", "handleTooLong",
                ProceedingsResponseDTO::setHandleId),
            person("duplicateOrcid", "invalidOrcidFormat", "orcidTooLong",
                PersonalInfoDTO::setOrcid),
            person("duplicateWebOfScienceResearcherId", "invalidWebOfScienceResearcherIdFormat",
                "webOfScienceResearcherIdTooLong", PersonalInfoDTO::setWebOfScienceResearcherId),
            person("duplicateScopusAuthorId", "invalidScopusAuthorIdFormat",
                "scopusAuthorIdTooLong", PersonalInfoDTO::setScopusAuthorId),
            person("duplicateOpenAlexId", "invalidOpenAlexIdFormat", "personOpenAlexIdTooLong",
                PersonalInfoDTO::setOpenAlexId),
            person("duplicateGoogleScholarId", "invalidGoogleScholarIdFormat",
                "googleScholarIdTooLong", PersonalInfoDTO::setScholarId),
            person("duplicateAuthenticusId", "invalidAuthenticusIdFormat",
                "authenticusIdTooLong", PersonalInfoDTO::setAuthenticusId),
            organisationUnit("duplicateRor", "invalidRorFormat", "rorTooLong",
                OrganisationUnitDTO::setRor),
            organisationUnit("duplicateIsni", "invalidIsniFormat", "isniTooLong",
                OrganisationUnitDTO::setIsni),
            organisationUnit("duplicateScopusAfid", "invalidScopusAfidFormat",
                "scopusAfidTooLong", OrganisationUnitDTO::setScopusAfid),
            organisationUnit("duplicateGrid", "invalidGridFormat", "gridTooLong",
                OrganisationUnitDTO::setGrid),
            organisationUnit("duplicateRinggold", "invalidRinggoldFormat", "ringgoldTooLong",
                OrganisationUnitDTO::setRinggold),
            project("projectDoiDuplicate", "invalidProjectDoiFormat", "projectDoiTooLong",
                ProjectQualityViewDTO::setDoi),
            project("projectRaidDuplicate", "invalidProjectRaidFormat", "projectRaidTooLong",
                ProjectQualityViewDTO::setRaid),
            new Identifier("fundingDoiDuplicate", "invalidFundingDoiFormat", "fundingDoiTooLong",
                EntityType.FUNDING.name(), value -> {
                var funding = new FundingQualityViewDTO();
                funding.setDoi(value);
                return funding;
            })
        );
    }

    // Has length rules only, so the format key names a rule that the calculator never reads.
    private static Identifier nationalId() {
        return project("projectNationalIdDuplicate", "unusedNationalIdFormat",
            "projectNationalIdTooLong", ProjectQualityViewDTO::setNationalId);
    }

    private static Stream<Identifier> allIdentifiers() {
        return Stream.concat(identifiersWithFormat(), Stream.of(nationalId()));
    }

    private static Identifier document(String duplicateKey, String formatKey, String tooLongKey,
                                       BiConsumer<ProceedingsResponseDTO, String> setter) {
        return new Identifier(duplicateKey, formatKey, tooLongKey,
            DocumentPublicationType.PROCEEDINGS.name(), value -> {
            var proceedings = new ProceedingsResponseDTO();
            setter.accept(proceedings, value);
            return proceedings;
        });
    }

    private static Identifier person(String duplicateKey, String formatKey, String tooLongKey,
                                     BiConsumer<PersonalInfoDTO, String> setter) {
        return new Identifier(duplicateKey, formatKey, tooLongKey, EntityType.PERSON.name(),
            value -> {
                var personalInfo = new PersonalInfoDTO();
                setter.accept(personalInfo, value);
                return person(personalInfo);
            });
    }

    private static PersonSnapshotDTO person(PersonalInfoDTO personalInfo) {
        var person = new PersonSnapshotDTO();
        person.setPersonalInfo(personalInfo);
        person.setBiography(List.of());
        person.setPersonOtherNames(List.of());

        return person;
    }

    private static Identifier organisationUnit(String duplicateKey, String formatKey,
                                               String tooLongKey,
                                               BiConsumer<OrganisationUnitDTO, String> setter) {
        return new Identifier(duplicateKey, formatKey, tooLongKey,
            EntityType.ORGANISATION_UNIT.name(), value -> {
            var organisationUnit = new OrganisationUnitDTO();
            organisationUnit.setLocation(new GeoLocationDTO());
            setter.accept(organisationUnit, value);
            return organisationUnit;
        });
    }

    private static Identifier project(String duplicateKey, String formatKey, String tooLongKey,
                                      BiConsumer<ProjectQualityViewDTO, String> setter) {
        return new Identifier(duplicateKey, formatKey, tooLongKey, EntityType.PROJECT.name(),
            value -> {
                var project = new ProjectQualityViewDTO();
                setter.accept(project, value);
                return project;
            });
    }

    @BeforeEach
    void setUp() {
        revisionHydratorRegistry = mock(RevisionHydratorRegistry.class);

        var restTemplateProvider = mock(RestTemplateProvider.class);
        when(restTemplateProvider.provideRestTemplate()).thenReturn(mock(RestTemplate.class));

        dataQualityCalculator = new DataQualityCalculator(
            revisionHydratorRegistry,
            mock(DocumentRepository.class, EVERY_IDENTIFIER_IS_TAKEN),
            mock(PersonRepository.class, EVERY_IDENTIFIER_IS_TAKEN),
            mock(OrganisationUnitRepository.class, EVERY_IDENTIFIER_IS_TAKEN),
            mock(OrganisationUnitIndexRepository.class),
            mock(CountryRepository.class),
            mock(LanguageRepository.class),
            mock(PublisherRepository.class),
            restTemplateProvider,
            mock(DataQualityAssessmentIndexer.class),
            List.of(uniquenessChecker(EntityType.PROJECT), uniquenessChecker(EntityType.FUNDING)),
            List.of(),
            mock(InvolvementRepository.class)
        );
    }

    @ParameterizedTest
    @MethodSource("allIdentifiers")
    public void shouldReportDuplicateWhenIdentifierIsValid(Identifier identifier) {
        var assessment = assess(identifier, VALID);

        assertTrue(hasIssue(assessment, identifier.duplicateKey()));
        assertFalse(assessment.getValid());
    }

    @ParameterizedTest
    @MethodSource("identifiersWithFormat")
    public void shouldReportOnlyTheFormatWhenIdentifierIsMalformed(Identifier identifier) {
        var assessment = assess(identifier, MALFORMED);

        assertTrue(hasIssue(assessment, identifier.formatKey()));
        assertFalse(hasIssue(assessment, identifier.duplicateKey()));
        assertTrue(assessment.getValid());
    }

    @ParameterizedTest
    @MethodSource("allIdentifiers")
    public void shouldReportOnlyTheLengthWhenIdentifierIsTooLong(Identifier identifier) {
        var assessment = assess(identifier, WELL_FORMED_BUT_TOO_LONG);

        assertTrue(hasIssue(assessment, identifier.tooLongKey()));
        assertFalse(hasIssue(assessment, identifier.duplicateKey()));
    }

    @Test
    public void shouldStillReportDuplicateWhenAnotherIdentifierIsMalformed() {
        var personalInfo = new PersonalInfoDTO();
        personalInfo.setOrcid(MALFORMED);
        personalInfo.setScholarId(VALID);

        var assessment = assess(person(personalInfo), EntityType.PERSON.name());

        assertFalse(hasIssue(assessment, "duplicateOrcid"));
        assertTrue(hasIssue(assessment, "duplicateGoogleScholarId"));
    }

    private QualityUniquenessChecker uniquenessChecker(EntityType entityType) {
        var checker = mock(QualityUniquenessChecker.class, EVERY_IDENTIFIER_IS_TAKEN);
        when(checker.entityType()).thenReturn(entityType.name());

        return checker;
    }

    private DataQualityAssessment assess(Identifier identifier, String value) {
        return assess(identifier.recordWith().apply(value), identifier.entityType());
    }

    private DataQualityAssessment assess(Object dto, String entityType) {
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
            assertTrue(dataQualityCalculator.assessDataQuality(assessment,
                objectMapper.writeValueAsString(dto), objectMapper,
                mock(DataQualityAssessmentRepository.class), List.of("Record")));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }

        return assessment;
    }

    private boolean hasIssue(DataQualityAssessment assessment, String issueKey) {
        return assessment.getIssues().stream()
            .anyMatch(issue -> issueKey.equals(issue.getKey()));
    }

    record Identifier(String duplicateKey, String formatKey, String tooLongKey,
                      String entityType, Function<String, Object> recordWith) {

        @Override
        public String toString() {
            return duplicateKey;
        }
    }
}
