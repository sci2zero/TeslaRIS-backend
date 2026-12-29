package rs.teslaris.core.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.xml.bind.JAXBException;
import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import rs.teslaris.core.applicationevent.PublicVisibilityChangedEvent;
import rs.teslaris.core.converter.document.ThesisConverter;
import rs.teslaris.core.dto.commontypes.CrisContextInformationDTO;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.document.ThesisDTO;
import rs.teslaris.core.indexmodel.DocumentPublicationIndex;
import rs.teslaris.core.indexmodel.DocumentPublicationType;
import rs.teslaris.core.indexrepository.DocumentPublicationIndexRepository;
import rs.teslaris.core.indexrepository.OrganisationUnitIndexRepository;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.Country;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.commontypes.RecurrenceType;
import rs.teslaris.core.model.commontypes.ScheduledTaskMetadata;
import rs.teslaris.core.model.commontypes.ScheduledTaskType;
import rs.teslaris.core.model.document.AccessRights;
import rs.teslaris.core.model.document.AffiliationStatement;
import rs.teslaris.core.model.document.DocumentContributionType;
import rs.teslaris.core.model.document.DocumentFile;
import rs.teslaris.core.model.document.LibraryFormat;
import rs.teslaris.core.model.document.License;
import rs.teslaris.core.model.document.PersonDocumentContribution;
import rs.teslaris.core.model.document.ResourceType;
import rs.teslaris.core.model.document.Thesis;
import rs.teslaris.core.model.document.ThesisAttachmentType;
import rs.teslaris.core.model.document.ThesisType;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.oaipmh.dublincore.DC;
import rs.teslaris.core.model.oaipmh.etdms.ETDMSThesis;
import rs.teslaris.core.model.oaipmh.marc21.Marc21;
import rs.teslaris.core.model.person.Contact;
import rs.teslaris.core.model.person.PersonName;
import rs.teslaris.core.model.person.PostalAddress;
import rs.teslaris.core.model.user.User;
import rs.teslaris.core.repository.document.DocumentRepository;
import rs.teslaris.core.repository.document.ThesisRepository;
import rs.teslaris.core.repository.document.ThesisResearchOutputRepository;
import rs.teslaris.core.repository.institution.CommissionRepository;
import rs.teslaris.core.service.impl.document.ThesisServiceImpl;
import rs.teslaris.core.service.impl.document.cruddelegate.ThesisJPAServiceImpl;
import rs.teslaris.core.service.interfaces.classification.AssessmentGroupResolver;
import rs.teslaris.core.service.interfaces.commontypes.CountryService;
import rs.teslaris.core.service.interfaces.commontypes.CrisContextInformationService;
import rs.teslaris.core.service.interfaces.commontypes.LanguageService;
import rs.teslaris.core.service.interfaces.commontypes.LanguageTagService;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.commontypes.TaskManagerService;
import rs.teslaris.core.service.interfaces.document.CitationService;
import rs.teslaris.core.service.interfaces.document.DocumentFileService;
import rs.teslaris.core.service.interfaces.document.EventService;
import rs.teslaris.core.service.interfaces.document.FileService;
import rs.teslaris.core.service.interfaces.document.PublisherService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitTrustConfigurationService;
import rs.teslaris.core.service.interfaces.person.PersonContributionService;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.core.util.exceptionhandling.exception.ThesisException;
import rs.teslaris.core.util.functional.Pair;
import rs.teslaris.core.util.reindex.ReindexResumeState;
import rs.teslaris.core.util.xmlutil.XMLUtil;

@SpringBootTest
public class ThesisServiceTest {

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private OrganisationUnitService organisationUnitService;

    @Mock
    private DocumentFileService documentFileService;

    @Mock
    private MultilingualContentService multilingualContentService;

    @Mock
    private EventService eventService;

    @Mock
    private XMLUtil xmlUtil;

    @Mock
    private PersonContributionService personContributionService;

    @Mock
    private ThesisJPAServiceImpl thesisJPAService;

    @Mock
    private DocumentPublicationIndexRepository documentPublicationIndexRepository;

    @Mock
    private PublisherService publisherService;

    @Mock
    private LanguageTagService languageTagService;

    @Mock
    private CommissionRepository commissionRepository;

    @Mock
    private ThesisResearchOutputRepository thesisResearchOutputRepository;

    @Mock
    private ThesisRepository thesisRepository;

    @Mock
    private OrganisationUnitIndexRepository organisationUnitIndexRepository;

    @Mock
    private OrganisationUnitTrustConfigurationService organisationUnitTrustConfigurationService;

    @Mock
    private CitationService citationService;

    @Mock
    private FileService fileService;

    @Mock
    private TaskManagerService taskManagerService;

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    @Mock
    private CountryService countryService;


    @Mock

    private AssessmentGroupResolver assessmentGroupResolver;

    @Mock
    private LanguageService languageService;

    @Mock
    private CrisContextInformationService crisContextInformationService;

    @InjectMocks
    private ThesisServiceImpl thesisService;


    private static Stream<Arguments> argumentSources() {
        var country = new Country();
        country.setId(1);
        return Stream.of(
            Arguments.of(DocumentContributionType.AUTHOR, true, false, null),
            Arguments.of(DocumentContributionType.AUTHOR, false, true, country),
            Arguments.of(DocumentContributionType.EDITOR, false, true, country),
            Arguments.of(DocumentContributionType.REVIEWER, false, true, null),
            Arguments.of(DocumentContributionType.ADVISOR, false, false, country)
        );
    }

    static Stream<Arguments> partialThesisDates() {
        return Stream.of(
            Arguments.of(new FlexibleDate(2024), null),
            Arguments.of(new FlexibleDate(2024, 5), null),
            Arguments.of(null, new FlexibleDate(2025)),
            Arguments.of(new FlexibleDate(2024, 5, 10), new FlexibleDate(2025, 2)),
            Arguments.of(new FlexibleDate(2024, 0, 0), null)
        );
    }

    static Stream<Arguments> fullOrMissingThesisDates() {
        return Stream.of(
            Arguments.of(null, null),
            Arguments.of(new FlexibleDate(2024, 5, 10), null),
            Arguments.of(new FlexibleDate(2024, 5, 10), new FlexibleDate(2025, 2, 3))
        );
    }

    @BeforeEach
    public void setUp() {
        when(crisContextInformationService.readConfigurationForSystem()).thenReturn(
            new CrisContextInformationDTO(true, true, true, false,
                ".*", ".*", ".*", ".*", License.CC0, null,
                List.of(), List.of(), List.of(), List.of(), "", "", "", "", List.of(), false));
        ReflectionTestUtils.setField(thesisService, "documentApprovedByDefault", true);
        ReflectionTestUtils.setField(thesisService, "migrationModeEnabled", true);
    }

    @Test
    public void shouldCreateThesis() {
        // Given
        var ou = new OrganisationUnit();
        ou.setId(1);
        var dto = new ThesisDTO();
        dto.setOrganisationUnitId(ou.getId());
        var document = new Thesis();
        document.setDocumentDate(new FlexibleDate(2023));
        document.setOrganisationUnit(ou);
        document.setThesisType(ThesisType.PHD);

        when(multilingualContentService.getMultilingualContent(any())).thenReturn(
            Set.of(new MultiLingualContent()));
        when(thesisJPAService.save(any())).thenReturn(document);
        when(organisationUnitService.findOrganisationUnitById(1)).thenReturn(
            new OrganisationUnit());

        var authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(new User());
        var securityContext = mock(SecurityContext.class);
        when(securityContext.getAuthentication()).thenReturn(authentication);
        SecurityContextHolder.setContext(securityContext);

        // When
        var result = thesisService.createThesis(dto, true);

        // Then
        verify(multilingualContentService, times(15)).getMultilingualContent(any());
        verify(personContributionService).setPersonDocumentContributionsForDocument(eq(document),
            eq(dto));
        verify(thesisJPAService).save(eq(document));
    }

    @Test
    public void shouldEditThesis() {
        // Given
        var thesisId = 1;
        var thesisDTO = new ThesisDTO();
        thesisDTO.setDocumentDate(new FlexibleDateDTO(2024, null, null, null));
        thesisDTO.setOrganisationUnitId(1);
        thesisDTO.setThesisType(ThesisType.PHD);

        var thesisToUpdate = new Thesis();
        thesisToUpdate.setApproveStatus(ApproveStatus.REQUESTED);
        thesisToUpdate.setDocumentDate(new FlexibleDate(2023));

        when(organisationUnitService.findOne(1)).thenReturn(
            new OrganisationUnit() {{
                getAllowedThesisTypes().add(ThesisType.PHD.name());
            }});
        when(thesisJPAService.findOne(thesisId)).thenReturn(thesisToUpdate);
        when(thesisJPAService.save(any())).thenReturn(thesisToUpdate);

        var authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(new User());
        var securityContext = mock(SecurityContext.class);
        when(securityContext.getAuthentication()).thenReturn(authentication);
        SecurityContextHolder.setContext(securityContext);

        // When
        thesisService.editThesis(thesisId, thesisDTO);

        // Then
        verify(thesisJPAService).findOne(eq(thesisId));
        verify(personContributionService).setPersonDocumentContributionsForDocument(
            eq(thesisToUpdate), eq(thesisDTO));
    }

    @ParameterizedTest
    @MethodSource("argumentSources")
    public void shouldReadThesis(DocumentContributionType type, Boolean isMainAuthor,
                                 Boolean isCorrespondingAuthor, Country country) {
        // Given
        var thesisId = 1;
        var thesis = new Thesis();
        thesis.setApproveStatus(ApproveStatus.APPROVED);

        var contribution = new PersonDocumentContribution();
        contribution.setContributionType(type);
        contribution.setIsMainContributor(isMainAuthor);
        contribution.setIsCorrespondingContributor(isCorrespondingAuthor);
        contribution.setApproveStatus(ApproveStatus.APPROVED);
        var affiliationStatement = new AffiliationStatement();
        affiliationStatement.setContact(new Contact());
        affiliationStatement.setDisplayPersonName(new PersonName());
        affiliationStatement.setPostalAddress(
            new PostalAddress(country, new HashSet<>(), new HashSet<>(), new HashSet<>(), null));
        contribution.setAffiliationStatement(affiliationStatement);
        thesis.setContributors(Set.of(contribution));

        when(thesisJPAService.findOne(thesisId)).thenReturn(thesis);

        // When
        var result = thesisService.readThesisById(thesisId);

        // Then
        verify(thesisJPAService).findOne(eq(thesisId));
        assertNotNull(result);
        assertEquals(1, result.getContributions().size());
    }

    @Test
    public void shouldReindexThesiss() {
        // Given
        var thesis = new Thesis();
        thesis.setThesisType(ThesisType.UNDERGRADUATE_THESIS);
        thesis.setDocumentDate(new FlexibleDate(2024));
        thesis.setOrganisationUnit(new OrganisationUnit());

        var theses = List.of(thesis);
        var page1 = new PageImpl<>(theses.subList(0, 1), PageRequest.of(0, 10),
            theses.size());

        when(thesisJPAService.findAll(any(PageRequest.class))).thenReturn(page1);

        // When
        thesisService.reindexTheses(ReindexResumeState.fresh());

        // Then
        verify(documentPublicationIndexRepository, never()).deleteAll();
        verify(thesisJPAService, atLeastOnce()).findAll(any(PageRequest.class));
        verify(documentPublicationIndexRepository, atLeastOnce()).save(
            any(DocumentPublicationIndex.class));
    }

    @Test
    public void shouldDeleteThesisAttachmentAndUpdateLatestFile() {
        // given
        var thesisId = 1;
        var documentFileId = 100;
        var attachmentType = ThesisAttachmentType.FILE;

        var thesis = new Thesis();
        var documentFile = new DocumentFile();

        when(thesisJPAService.findOne(thesisId)).thenReturn(thesis);
        when(documentFileService.findDocumentFileById(documentFileId)).thenReturn(documentFile);

        // when
        thesisService.deleteThesisAttachment(thesisId, documentFileId, attachmentType);

        // then
        verify(thesisJPAService).findOne(thesisId);
        verify(documentFileService).findDocumentFileById(documentFileId);
        verify(thesisJPAService).save(thesis);
        verify(documentFileService).deleteDocumentFile(documentFile.getServerFilename());
    }

    @Test
    public void shouldPutThesisOnPublicReview() {
        // given
        var thesisId = 1;
        var thesis = mock(Thesis.class);

        when(thesisJPAService.findOne(thesisId)).thenReturn(thesis);
        when(thesis.getIsOnPublicReview()).thenReturn(false);
        when(thesis.getOrganisationUnit()).thenReturn(new OrganisationUnit() {{
            setIsClientInstitutionDl(true);
        }});
        when(thesis.getThesisType()).thenReturn(ThesisType.PHD);
        when(thesis.getPreliminaryFiles()).thenReturn(Set.of(new DocumentFile()));
        when(thesis.getPreliminarySupplements()).thenReturn(Set.of(new DocumentFile()));
        when(thesis.getCommissionReports()).thenReturn(Set.of(new DocumentFile()));
        when(thesis.getTitle()).thenReturn(new HashSet<>(List.of(mock(MultiLingualContent.class))));
        when(thesis.getScientificArea()).thenReturn(
            new HashSet<>(List.of(mock(MultiLingualContent.class))));

        // when
        thesisService.putOnPublicReview(thesisId, false, false);

        // then
        verify(thesisJPAService).findOne(thesisId);
        verify(thesisJPAService).save(thesis);
        verify(applicationEventPublisher).publishEvent(any(PublicVisibilityChangedEvent.class));
    }

    private Thesis mockThesisReadyForPublicReview(FlexibleDate topicAcceptanceDate,
                                                  FlexibleDate thesisDefenceDate) {
        var thesis = mock(Thesis.class);
        when(thesis.getIsOnPublicReview()).thenReturn(false);
        when(thesis.getOrganisationUnit()).thenReturn(new OrganisationUnit() {{
            setIsClientInstitutionDl(true);
        }});
        when(thesis.getThesisType()).thenReturn(ThesisType.PHD);
        when(thesis.getPreliminaryFiles()).thenReturn(Set.of(new DocumentFile()));
        when(thesis.getPreliminarySupplements()).thenReturn(Set.of(new DocumentFile()));
        when(thesis.getCommissionReports()).thenReturn(Set.of(new DocumentFile()));
        when(thesis.getTitle()).thenReturn(new HashSet<>(List.of(mock(MultiLingualContent.class))));
        when(thesis.getScientificArea()).thenReturn(
            new HashSet<>(List.of(mock(MultiLingualContent.class))));
        when(thesis.getTopicAcceptanceDate()).thenReturn(topicAcceptanceDate);
        when(thesis.getThesisDefenceDate()).thenReturn(thesisDefenceDate);
        return thesis;
    }

    @ParameterizedTest
    @MethodSource("partialThesisDates")
    public void shouldNotPutThesisWithPartialDatesOnPublicReview(FlexibleDate topicAcceptanceDate,
                                                                 FlexibleDate thesisDefenceDate) {
        var thesis = mockThesisReadyForPublicReview(topicAcceptanceDate, thesisDefenceDate);
        when(thesisJPAService.findOne(1)).thenReturn(thesis);

        var exception = assertThrows(ThesisException.class,
            () -> thesisService.putOnPublicReview(1, false, false));

        assertEquals("partialDatesForPublicReviewMessage", exception.getMessage());
        verify(thesisJPAService, never()).save(any());
    }

    @ParameterizedTest
    @MethodSource("fullOrMissingThesisDates")
    public void shouldPutThesisWithFullOrMissingDatesOnPublicReview(
        FlexibleDate topicAcceptanceDate, FlexibleDate thesisDefenceDate) {
        var thesis = mockThesisReadyForPublicReview(topicAcceptanceDate, thesisDefenceDate);
        when(thesisJPAService.findOne(1)).thenReturn(thesis);

        thesisService.putOnPublicReview(1, false, false);

        verify(thesisJPAService).save(thesis);
    }

    @Test
    public void shouldThrowExceptionIfAlreadyOnPublicReview() {
        // given
        var thesisId = 1;
        var thesis = mock(Thesis.class);

        when(thesisJPAService.findOne(thesisId)).thenReturn(thesis);
        when(thesis.getThesisType()).thenReturn(ThesisType.PHD);
        when(thesis.getIsOnPublicReview()).thenReturn(true);

        // when / then
        assertThrows(ThesisException.class,
            () -> thesisService.putOnPublicReview(thesisId, false, false));
        verify(thesisJPAService).findOne(thesisId);
        verify(thesis, never()).setIsOnPublicReview(true);
        verify(thesisJPAService, never()).save(any());
    }

    @Test
    public void shouldThrowExceptionIfThesisIsNotPHDThesis() {
        // given
        var thesisId = 1;
        var thesis = mock(Thesis.class);

        when(thesisJPAService.findOne(thesisId)).thenReturn(thesis);
        when(thesis.getThesisType()).thenReturn(ThesisType.BACHELOR);

        // when / then
        assertThrows(ThesisException.class,
            () -> thesisService.putOnPublicReview(thesisId, false, false));
        verify(thesisJPAService).findOne(thesisId);
        verify(thesis, never()).setIsOnPublicReview(true);
        verify(thesisJPAService, never()).save(any());
    }

    @Test
    void shouldRemoveThesisFromPublicReview() {
        // Given
        var thesisId = 1;
        var thesis = new Thesis();
        thesis.setId(thesisId);
        thesis.setApproveStatus(ApproveStatus.APPROVED);
        thesis.setPublicationCandidate(false);
        thesis.setThesisType(ThesisType.BACHELOR);
        thesis.setOrganisationUnit(new OrganisationUnit());
        thesis.setIsOnPublicReview(true);
        thesis.getPublicReviewStartDates().add(LocalDate.of(2024, 1, 1));
        thesis.getPublicReviewStartDates().add(LocalDate.of(2024, 1, 10));

        when(thesisJPAService.findOne(thesisId)).thenReturn(thesis);

        // When
        thesisService.removeFromPublicReview(thesisId);

        // Then
        assertFalse(thesis.getIsOnPublicReview());
        assertEquals(2, thesis.getPublicReviewStartDates().size());
        assertTrue(thesis.getPublicReviewStartDates().contains(LocalDate.of(2024, 1, 10)));
        verify(thesisJPAService).findOne(thesisId);
        verify(applicationEventPublisher).publishEvent(new PublicVisibilityChangedEvent(
            DocumentPublicationType.THESIS.name(), thesisId, false));
    }

    @Test
    public void shouldContinueLastPublicReviewIfThesisWasPaused() {
        // given
        var thesisId = 1;
        var thesis = mock(Thesis.class);
        var lastReviewDate = LocalDate.of(2024, 1, 1);
        var reviewDates = new HashSet<>(List.of(lastReviewDate));

        when(thesisJPAService.findOne(thesisId)).thenReturn(thesis);
        when(thesis.getThesisType()).thenReturn(ThesisType.PHD);
        when(thesis.getIsOnPublicReview()).thenReturn(false);
        when(thesis.getOrganisationUnit()).thenReturn(new OrganisationUnit() {{
            setIsClientInstitutionDl(true);
        }});
        when(thesis.getIsOnPublicReviewPause()).thenReturn(true);
        when(thesis.getPublicReviewStartDates()).thenReturn(reviewDates);
        when(thesis.getPreliminaryFiles()).thenReturn(Set.of(mock(DocumentFile.class)));
        when(thesis.getCommissionReports()).thenReturn(Set.of(mock(DocumentFile.class)));
        when(thesis.getTitle()).thenReturn(new HashSet<>(List.of(mock(MultiLingualContent.class))));
        when(thesis.getScientificArea()).thenReturn(
            new HashSet<>(List.of(mock(MultiLingualContent.class))));

        // when
        thesisService.putOnPublicReview(thesisId, true, false);

        // then
        verify(thesisJPAService).findOne(thesisId);
        verify(thesis).setIsOnPublicReview(true);
        verify(thesisJPAService).save(thesis);
        assertEquals(1, thesis.getPublicReviewStartDates().size());
        assertTrue(thesis.getPublicReviewStartDates().contains(lastReviewDate));
    }

    @Test
    public void shouldNotRemoveLastPublicReviewDateIfContinuingLastReview() {
        // given
        var thesisId = 1;
        var thesis = mock(Thesis.class);
        var lastReviewDate = LocalDate.of(2024, 1, 1);
        var reviewDates = new HashSet<>(List.of(lastReviewDate));

        when(thesisJPAService.findOne(thesisId)).thenReturn(thesis);
        when(thesis.getThesisType()).thenReturn(ThesisType.PHD);
        when(thesis.getIsOnPublicReview()).thenReturn(false);
        when(thesis.getOrganisationUnit()).thenReturn(new OrganisationUnit() {{
            setIsClientInstitutionDl(true);
        }});
        when(thesis.getIsOnPublicReviewPause()).thenReturn(true);
        when(thesis.getPublicReviewStartDates()).thenReturn(reviewDates);
        when(thesis.getPreliminaryFiles()).thenReturn(Set.of(mock(DocumentFile.class)));
        when(thesis.getCommissionReports()).thenReturn(Set.of(mock(DocumentFile.class)));
        when(thesis.getTitle()).thenReturn(new HashSet<>(List.of(mock(MultiLingualContent.class))));
        when(thesis.getScientificArea()).thenReturn(
            new HashSet<>(List.of(mock(MultiLingualContent.class))));

        // when
        thesisService.putOnPublicReview(thesisId, true, false);

        // then
        verify(thesisJPAService).findOne(thesisId);
        verify(thesis).setIsOnPublicReview(true);
        verify(thesisJPAService).save(thesis);
        assertEquals(1, thesis.getPublicReviewStartDates().size());
        assertTrue(thesis.getPublicReviewStartDates().contains(lastReviewDate));
    }

    @Test
    void shouldThrowExceptionWhenThesisNotOnPublicReview() {
        // Given
        var thesisId = 1;
        var thesis = new Thesis();
        thesis.setIsOnPublicReview(false);

        when(thesisJPAService.findOne(thesisId)).thenReturn(thesis);

        // When / Then
        ThesisException exception = assertThrows(ThesisException.class,
            () -> thesisService.removeFromPublicReview(thesisId));
        assertEquals("Thesis is not on public review.", exception.getMessage());
    }

    @Test
    void shouldThrowExceptionWhenThesisHasNeverBeenOnPublicReview() {
        // Given
        var thesisId = 1;
        var thesis = new Thesis();
        thesis.setIsOnPublicReview(true);

        when(thesisJPAService.findOne(thesisId)).thenReturn(thesis);

        // When / Then
        ThesisException exception = assertThrows(ThesisException.class,
            () -> thesisService.removeFromPublicReview(thesisId));
        assertEquals("Never been on public review.", exception.getMessage());
    }

    @Test
    void shouldThrowExceptionWhenThesisNeverBeenOnPublicReview() {
        // Given
        var thesisId = 1;
        var thesis = new Thesis();
        thesis.setIsOnPublicReview(true);
        thesis.setPublicReviewStartDates(new HashSet<>()); // Empty set

        when(thesisJPAService.findOne(thesisId)).thenReturn(thesis);

        // When / Then
        ThesisException exception = assertThrows(ThesisException.class,
            () -> thesisService.removeFromPublicReview(thesisId));
        assertEquals("Never been on public review.", exception.getMessage());
    }

    @ParameterizedTest
    @EnumSource(ThesisAttachmentType.class)
    public void shouldAddThesisAttachmentAndSetLatest(ThesisAttachmentType attachmentType) {
        // given
        var thesisId = 1;
        var thesis = mock(Thesis.class);
        var document = new DocumentFileDTO();
        var documentFile = mock(DocumentFile.class);

        when(thesis.getId()).thenReturn(thesisId);
        when(thesisJPAService.findOne(thesisId)).thenReturn(thesis);
        when(documentFileService.saveNewPreliminaryDocument(document)).thenReturn(documentFile);

        Set<DocumentFile> fileSet = mock(Set.class);
        when(fileSet.add(documentFile)).thenReturn(true);
        switch (attachmentType) {
            case FILE -> when(thesis.getPreliminaryFiles()).thenReturn(fileSet);
            case SUPPLEMENT -> when(thesis.getPreliminarySupplements()).thenReturn(fileSet);
            case COMMISSION_REPORT -> when(thesis.getCommissionReports()).thenReturn(fileSet);
        }

        // when
        var response = thesisService.addThesisAttachment(thesisId, document, attachmentType);

        // then
        verify(thesisJPAService, atLeastOnce()).findOne(thesisId);
        verify(documentFileService).saveNewPreliminaryDocument(document);

        verify(thesisJPAService).save(thesis);
        assertNotNull(response);
    }

    @Test
    void shouldThrowExceptionWhenAttachmentsAreMissing() {
        // Given
        var thesis = new Thesis();
        thesis.setThesisType(ThesisType.PHD);
        thesis.setIsOnPublicReview(false);
        thesis.setOrganisationUnit(new OrganisationUnit() {{
            setIsClientInstitutionDl(true);
        }});
        var thesisId = 1;
        when(thesisJPAService.findOne(thesisId)).thenReturn(thesis);

        // When & Then
        ThesisException exception =
            assertThrows(ThesisException.class,
                () -> thesisService.putOnPublicReview(thesisId, false, false));
        assertEquals("noAttachmentsMessage", exception.getMessage());
    }

    @ParameterizedTest
    @CsvSource({
        "1, 3",
        "2, 1"
    })
    void shouldThrowExceptionWhenAttachmentsAreUnequal(int files, int reports) {
        // Given
        var thesis = new Thesis();
        thesis.setThesisType(ThesisType.PHD);
        thesis.setIsOnPublicReview(false);
        thesis.setOrganisationUnit(new OrganisationUnit() {{
            setIsClientInstitutionDl(true);
        }});
        var thesisId = 1;
        thesis.getPreliminaryFiles().addAll(createMockDocuments(files));
        thesis.getCommissionReports().addAll(createMockDocuments(reports));
        thesis.setTitle(new HashSet<>(List.of(mock(MultiLingualContent.class))));
        thesis.setScientificArea(new HashSet<>(List.of(mock(MultiLingualContent.class))));

        when(thesisJPAService.findOne(thesisId)).thenReturn(thesis);

        // When & Then
        if (files > reports) {
            ThesisException exception =
                assertThrows(ThesisException.class,
                    () -> thesisService.putOnPublicReview(thesisId, false, false));
            assertEquals("missingAttachmentsMessage", exception.getMessage());
        } else {
            assertDoesNotThrow(() -> thesisService.putOnPublicReview(thesisId, false, false));
        }
    }

    @Test
    void shouldThrowExceptionWhenMissingDataForArchiving() {
        // Given
        var thesisId = 1;
        var thesis = new Thesis();
        thesis.setTitle(new HashSet<>());
        thesis.setThesisDefenceDate(null);
        thesis.setDocumentDate(null);

        when(thesisJPAService.findOne(thesisId)).thenReturn(thesis);

        // When / Then
        ThesisException exception = assertThrows(ThesisException.class,
            () -> thesisService.archiveThesis(thesisId));
        assertEquals("missingDataToArchiveMessage", exception.getMessage());
    }

    @Test
    void shouldArchiveThesisSuccessfully() {
        // Given
        var thesisId = 1;
        var thesis = new Thesis();
        thesis.setTitle(new HashSet<>(Set.of(new MultiLingualContent())));
        thesis.setThesisDefenceDate(FlexibleDate.now());
        thesis.setDocumentDate(new FlexibleDate(thesis.getThesisDefenceDate().getYear()));

        when(thesisJPAService.findOne(thesisId)).thenReturn(thesis);

        // When
        thesisService.archiveThesis(thesisId);

        // Then
        assertTrue(thesis.getIsArchived());
        verify(thesisJPAService).save(thesis);
    }

    private Thesis createArchivableThesis() {
        var thesis = new Thesis();
        thesis.setTitle(new HashSet<>(Set.of(new MultiLingualContent())));
        thesis.setThesisDefenceDate(FlexibleDate.now());
        thesis.setDocumentDate(new FlexibleDate(thesis.getThesisDefenceDate().getYear()));
        return thesis;
    }

    private DocumentFile createDocumentFile(ResourceType resourceType,
                                            AccessRights accessRights) {
        var file = new DocumentFile();
        file.setResourceType(resourceType);
        file.setAccessRights(accessRights);
        return file;
    }

    @ParameterizedTest
    @CsvSource({
        "true, false, false",
        "false, true, false",
        "false, false, true"
    })
    void shouldNotArchiveThesisWhileOnPublicReview(Boolean isOnPublicReview,
                                                   Boolean isShortenedReview,
                                                   Boolean isOnPublicReviewPause) {
        // Given
        var thesisId = 1;
        var thesis = createArchivableThesis();
        thesis.setIsOnPublicReview(isOnPublicReview);
        thesis.setIsShortenedReview(isShortenedReview);
        thesis.setIsOnPublicReviewPause(isOnPublicReviewPause);

        when(thesisJPAService.findOne(thesisId)).thenReturn(thesis);

        // When / Then
        var exception = assertThrows(ThesisException.class,
            () -> thesisService.archiveThesis(thesisId));
        assertEquals("missingDataToArchiveMessage", exception.getMessage());
        assertFalse(thesis.getIsArchived());
        verify(thesisJPAService, never()).save(any());
    }

    @ParameterizedTest
    @CsvSource({
        "false, false",
        "true, false",
        "false, true"
    })
    void shouldNotArchiveThesisWithCompletedPublicReviewWithoutOpenAccessFiles(
        Boolean dissertationIsOpen, Boolean reportIsOpen) {
        // Given
        var thesisId = 1;
        var thesis = createArchivableThesis();
        thesis.getPublicReviewEndDates().add(LocalDate.now().minusDays(1));
        thesis.getFileItems().add(createDocumentFile(ResourceType.OFFICIAL_PUBLICATION,
            dissertationIsOpen ? AccessRights.OPEN_ACCESS : AccessRights.RESTRICTED_ACCESS));
        thesis.getCommissionReports().add(createDocumentFile(ResourceType.STATEMENT,
            reportIsOpen ? AccessRights.OPEN_ACCESS : AccessRights.RESTRICTED_ACCESS));

        when(thesisJPAService.findOne(thesisId)).thenReturn(thesis);

        // When / Then
        var exception = assertThrows(ThesisException.class,
            () -> thesisService.archiveThesis(thesisId));
        assertEquals("missingDataToArchiveMessage", exception.getMessage());
        assertFalse(thesis.getIsArchived());
        verify(thesisJPAService, never()).save(any());
    }

    @Test
    void shouldNotArchiveThesisWithCompletedPublicReviewWhenOpenFileIsNotOfficial() {
        // Given
        var thesisId = 1;
        var thesis = createArchivableThesis();
        thesis.getPublicReviewEndDates().add(LocalDate.now().minusDays(1));
        thesis.getFileItems()
            .add(createDocumentFile(ResourceType.SUPPLEMENT, AccessRights.OPEN_ACCESS));
        thesis.getCommissionReports()
            .add(createDocumentFile(ResourceType.STATEMENT, AccessRights.OPEN_ACCESS));

        when(thesisJPAService.findOne(thesisId)).thenReturn(thesis);

        // When / Then
        assertThrows(ThesisException.class, () -> thesisService.archiveThesis(thesisId));
        verify(thesisJPAService, never()).save(any());
    }

    @Test
    void shouldArchiveThesisWithCompletedPublicReviewAndOpenAccessFiles() {
        // Given
        var thesisId = 1;
        var thesis = createArchivableThesis();
        thesis.getPublicReviewEndDates().add(LocalDate.now().minusDays(1));
        thesis.getFileItems().add(
            createDocumentFile(ResourceType.OFFICIAL_PUBLICATION, AccessRights.OPEN_ACCESS));
        thesis.getCommissionReports()
            .add(createDocumentFile(ResourceType.STATEMENT, AccessRights.OPEN_ACCESS));

        when(thesisJPAService.findOne(thesisId)).thenReturn(thesis);

        // When
        thesisService.archiveThesis(thesisId);

        // Then
        assertTrue(thesis.getIsArchived());
        verify(thesisJPAService).save(thesis);
    }

    @Test
    void shouldUnarchiveThesisSuccessfully() {
        // Given
        var thesisId = 1;
        var thesis = new Thesis();
        thesis.setIsArchived(true);

        when(thesisJPAService.findOne(thesisId)).thenReturn(thesis);

        // When
        thesisService.unarchiveThesis(thesisId);

        // Then
        assertFalse(thesis.getIsArchived());
        verify(thesisJPAService).save(thesis);
    }

    @Test
    void shouldThrowNotFoundWhenThesisDoesNotExist() {
        // Given
        var oldId = 123;
        when(thesisRepository.findThesisByOldIdsContains(oldId)).thenReturn(Optional.empty());

        // When / Then
        assertThrows(NotFoundException.class, () -> thesisService.readThesisByOldId(oldId));
        verify(thesisRepository).findThesisByOldIdsContains(oldId);
    }

    @Test
    void shouldThrowNotFoundWhenThesisIsNotApproved() {
        // Given
        var oldId = 456;
        var thesis = new Thesis();
        thesis.setApproveStatus(ApproveStatus.REQUESTED);
        when(thesisRepository.findThesisByOldIdsContains(oldId)).thenReturn(Optional.of(thesis));

        // When / Then
        assertThrows(NotFoundException.class, () -> thesisService.readThesisByOldId(oldId));
        verify(thesisRepository).findThesisByOldIdsContains(oldId);
    }

    @Test
    void shouldReturnDtoWhenThesisIsApproved() {
        // Given
        var oldId = 789;
        var thesis = new Thesis();
        thesis.setApproveStatus(ApproveStatus.APPROVED);

        when(thesisRepository.findThesisByOldIdsContains(oldId)).thenReturn(Optional.of(thesis));

        // When
        var result = thesisService.readThesisByOldId(oldId);

        // Then
        assertNotNull(result);
        verify(thesisRepository).findThesisByOldIdsContains(oldId);
    }

    @Test
    void shouldTransferPreprintToOfficialPublication() {
        // Given
        var preprintFile = new DocumentFile();
        preprintFile.setId(42);
        preprintFile.setResourceType(ResourceType.PREPRINT);

        var thesis = new Thesis();
        thesis.setId(1);
        thesis.setPreliminaryFiles(new HashSet<>(List.of(preprintFile)));
        thesis.setFileItems(new HashSet<>());

        when(thesisJPAService.findOne(1)).thenReturn(thesis);
        when(fileService.duplicateFile(any())).thenReturn(
            new Pair<>(UUID.randomUUID() + ".png", new ByteArrayInputStream(new byte[] {})));

        // When
        thesisService.transferPreliminaryFileToOfficial(1, 42);

        // Then
        assertFalse(thesis.getPreliminaryFiles().isEmpty());
        assertEquals(1, thesis.getFileItems().size());
        assertEquals(ResourceType.OFFICIAL_PUBLICATION,
            thesis.getFileItems().iterator().next().getResourceType());

        verify(thesisJPAService).save(thesis);
    }

    @Test
    void shouldThrowExceptionWhenOfficialAlreadyExists() {
        // Given
        var officialFile = new DocumentFile();
        officialFile.setResourceType(ResourceType.OFFICIAL_PUBLICATION);

        var thesis = new Thesis();
        thesis.setId(1);
        thesis.setPreliminaryFiles(new HashSet<>(List.of(new DocumentFile() {{
            setId(123);
            setResourceType(ResourceType.PREPRINT);
        }})));
        thesis.setFileItems(new HashSet<>(List.of(officialFile)));

        when(thesisJPAService.findOne(1)).thenReturn(thesis);

        // When / Then
        assertThrows(ThesisException.class,
            () -> thesisService.transferPreliminaryFileToOfficial(1, 123));
    }

    @Test
    void shouldReturnAllLibraryFormatsWhenConversionSucceeds() throws Exception {
        //given
        var thesis = new Thesis();
        thesis.setId(1);
        when(thesisJPAService.findOne(1)).thenReturn(thesis);

        try (MockedStatic<ThesisConverter> converterMock = mockStatic(ThesisConverter.class);
             MockedStatic<XMLUtil> xmlUtilMock = mockStatic(XMLUtil.class)) {

            var etdmsModel = new ETDMSThesis();
            var dcModel = new DC();
            var marc21Model = new Marc21();

            converterMock.when(() -> ThesisConverter.toETDMSModel(thesis)).thenReturn(etdmsModel);
            converterMock.when(() -> ThesisConverter.toDCModel(thesis)).thenReturn(dcModel);
            converterMock.when(() -> ThesisConverter.convertToMarc21(thesis))
                .thenReturn(marc21Model);

            xmlUtilMock.when(() -> XMLUtil.convertToXml(etdmsModel)).thenReturn("<etdms/>");
            xmlUtilMock.when(() -> XMLUtil.convertToXml(dcModel)).thenReturn("<dc/>");
            xmlUtilMock.when(() -> XMLUtil.convertToXml(marc21Model)).thenReturn("<marc21/>");

            //when
            var result = thesisService.getLibraryReferenceFormat(1);

            //then
            assertEquals("<etdms/>", result.etdMs());
            assertEquals("<dc/>", result.dublinCore());
            assertEquals("<marc21/>", result.marc21());
        }
    }

    @Test
    void shouldThrowExceptionWhenConversionFails() throws Exception {
        //given
        var thesis = new Thesis();
        thesis.setId(1);
        when(thesisJPAService.findOne(1)).thenReturn(thesis);

        try (MockedStatic<ThesisConverter> converterMock = mockStatic(ThesisConverter.class);
             MockedStatic<XMLUtil> xmlUtilMock = mockStatic(XMLUtil.class)) {

            var etdmsModel = new ETDMSThesis();
            converterMock.when(() -> ThesisConverter.toETDMSModel(thesis)).thenReturn(etdmsModel);

            xmlUtilMock.when(() -> XMLUtil.convertToXml(etdmsModel))
                .thenThrow(new JAXBException("failure"));

            //when + then
            assertThrows(ThesisException.class, () -> thesisService.getLibraryReferenceFormat(1));
        }
    }

    @Test
    void shouldReturnSingleFormatWhenETDMSRequested() throws Exception {
        //given
        var thesis = new Thesis();
        thesis.setId(1);
        when(thesisJPAService.findOne(1)).thenReturn(thesis);

        try (MockedStatic<ThesisConverter> converterMock = mockStatic(ThesisConverter.class);
             MockedStatic<XMLUtil> xmlUtilMock = mockStatic(XMLUtil.class)) {

            var etdmsModel = new ETDMSThesis();
            converterMock.when(() -> ThesisConverter.toETDMSModel(thesis)).thenReturn(etdmsModel);
            xmlUtilMock.when(() -> XMLUtil.convertToXml(etdmsModel)).thenReturn("<etdms/>");

            //when
            var result = thesisService.getSingleLibraryReferenceFormat(1, LibraryFormat.ETD_MS);

            //then
            assertEquals("<etdms/>", result);
        }
    }

    @Test
    void shouldReturnEmptyStringWhenSingleFormatFails() throws Exception {
        //given
        var thesis = new Thesis();
        thesis.setId(1);
        when(thesisJPAService.findOne(1)).thenReturn(thesis);

        try (MockedStatic<ThesisConverter> converterMock = mockStatic(ThesisConverter.class);
             MockedStatic<XMLUtil> xmlUtilMock = mockStatic(XMLUtil.class)) {

            var etdmsModel = new ETDMSThesis();
            converterMock.when(() -> ThesisConverter.toETDMSModel(thesis)).thenReturn(etdmsModel);
            xmlUtilMock.when(() -> XMLUtil.convertToXml(etdmsModel))
                .thenThrow(new JAXBException("fail"));

            //when
            var result = thesisService.getSingleLibraryReferenceFormat(1, LibraryFormat.ETD_MS);

            //then
            assertTrue(result.isEmpty());
        }
    }

    @Test
    void shouldSchedulePublicReviewEndCheckAndSaveMetadata() {
        // Given
        var timestamp = Instant.now().plus(1, ChronoUnit.DAYS);
        var types = List.of(ThesisType.MASTER, ThesisType.PHD);
        var publicReviewLengthDays = 30;
        var userId = 42;
        var recurrence = RecurrenceType.ONCE;

        var fakeTaskId = "task-123";
        when(taskManagerService.scheduleTask(
            anyString(),
            any(Instant.class),
            any(Runnable.class),
            anyInt(),
            any(RecurrenceType.class)
        )).thenReturn(fakeTaskId);

        // When
        thesisService.schedulePublicReviewEndCheck(
            timestamp, types, publicReviewLengthDays, userId, recurrence, false
        );

        // Then
        verify(taskManagerService).scheduleTask(
            argThat(name -> name.startsWith("PublicReviewEndCheck-")),
            eq(timestamp),
            any(Runnable.class),
            eq(userId),
            eq(recurrence)
        );

        var metadataCaptor = org.mockito.ArgumentCaptor.forClass(ScheduledTaskMetadata.class);
        verify(taskManagerService).saveTaskMetadata(metadataCaptor.capture());

        var metadata = metadataCaptor.getValue();
        assertEquals(fakeTaskId, metadata.getTaskId());
        assertEquals(timestamp, metadata.getTimeToRun());
        assertEquals(ScheduledTaskType.PUBLIC_REVIEW_END_DATE_CHECK, metadata.getType());
        assertEquals(recurrence, metadata.getRecurrenceType());

        var extra = metadata.getMetadata();
        assertEquals(types, extra.get("types"));
        assertEquals(publicReviewLengthDays, extra.get("publicReviewLengthDays"));
        assertEquals(userId, extra.get("userId"));
    }

    @Test
    void shouldGenerateUniqueTaskIdsEachCallWhenScheduling() {
        // Given
        var timestamp = Instant.now().plus(2, ChronoUnit.DAYS);
        var types = List.of(ThesisType.MASTER);
        var publicReviewLengthDays = 15;
        var userId = 7;
        var recurrence = RecurrenceType.DAILY;

        when(taskManagerService.scheduleTask(
            anyString(),
            any(Instant.class),
            any(Runnable.class),
            anyInt(),
            any(RecurrenceType.class)
        )).thenReturn(UUID.randomUUID().toString());

        // When
        thesisService.schedulePublicReviewEndCheck(timestamp, types, publicReviewLengthDays, userId,
            recurrence, false);
        thesisService.schedulePublicReviewEndCheck(timestamp, types, publicReviewLengthDays, userId,
            recurrence, false);

        // Then
        var taskIdCaptor = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(taskManagerService, times(2)).scheduleTask(
            taskIdCaptor.capture(),
            eq(timestamp),
            any(Runnable.class),
            eq(userId),
            eq(recurrence)
        );

        var taskIds = taskIdCaptor.getAllValues();
        assertNotEquals(taskIds.get(0), taskIds.get(1));
    }

    @Test
    public void shouldAddSubstituteThesisAndUpdateIndex() {
        // given
        var staleThesisId = 1;
        var substituteId = 2;

        var staleThesis = new Thesis();
        staleThesis.setId(staleThesisId);
        var substituteThesis = new Thesis();
        substituteThesis.setId(substituteId);
        var documentPublicationIndex = new DocumentPublicationIndex();

        when(thesisJPAService.findOne(staleThesisId)).thenReturn(staleThesis);
        when(thesisJPAService.findOne(substituteId)).thenReturn(substituteThesis);
        when(documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(
            staleThesisId))
            .thenReturn(Optional.of(documentPublicationIndex));

        // when
        thesisService.addSubstituteThesis(staleThesisId, substituteId);

        // then
        verify(thesisJPAService).findOne(staleThesisId);
        verify(thesisJPAService).findOne(substituteId);
        verify(thesisJPAService, times(2)).save(any(Thesis.class));
        verify(documentPublicationIndexRepository).findDocumentPublicationIndexByDatabaseId(
            staleThesisId);
        verify(documentPublicationIndexRepository).save(documentPublicationIndex);

        assertThat(staleThesis.getSubstitutedBy()).isEqualTo(substituteThesis);
        assertThat(documentPublicationIndex.getIsSubstituted()).isTrue();
    }

    @Test
    public void shouldAddSubstituteThesisWhenIndexNotFound() {
        // given
        var staleThesisId = 1;
        var substituteId = 2;

        var staleThesis = new Thesis();
        staleThesis.setId(staleThesisId);
        var substituteThesis = new Thesis();
        substituteThesis.setId(substituteId);

        when(thesisJPAService.findOne(staleThesisId)).thenReturn(staleThesis);
        when(thesisJPAService.findOne(substituteId)).thenReturn(substituteThesis);
        when(documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(
            staleThesisId))
            .thenReturn(Optional.empty());

        // when
        thesisService.addSubstituteThesis(staleThesisId, substituteId);

        // then
        verify(thesisJPAService).findOne(staleThesisId);
        verify(thesisJPAService).findOne(substituteId);
        verify(thesisJPAService, times(2)).save(any(Thesis.class));
        verify(documentPublicationIndexRepository).findDocumentPublicationIndexByDatabaseId(
            staleThesisId);
        verify(documentPublicationIndexRepository, never()).save(any());

        assertThat(staleThesis.getSubstitutedBy()).isEqualTo(substituteThesis);
    }

    @Test
    public void shouldRemoveSubstituteThesisAndUpdateIndex() {
        // given
        var thesisId = 1;
        var substitutionThesisId = 2;

        var thesis = new Thesis();
        thesis.setId(thesisId);
        var substitutionThesis = new Thesis();
        substitutionThesis.setId(substitutionThesisId);
        var documentPublicationIndex = new DocumentPublicationIndex();

        thesis.setSubstitutedBy(substitutionThesis);
        substitutionThesis.setSubstituteFor(thesis);

        when(thesisJPAService.findOne(thesisId)).thenReturn(thesis);
        when(documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(thesisId))
            .thenReturn(Optional.of(documentPublicationIndex));

        // when
        thesisService.removeSubstituteThesis(thesisId);

        // then
        verify(thesisJPAService).findOne(thesisId);
        verify(thesisJPAService, times(2)).save(any(Thesis.class));
        verify(documentPublicationIndexRepository).findDocumentPublicationIndexByDatabaseId(
            thesisId);
        verify(documentPublicationIndexRepository).save(documentPublicationIndex);

        assertThat(thesis.getSubstitutedBy()).isNull();
        assertThat(substitutionThesis.getSubstituteFor()).isNull();
        assertThat(documentPublicationIndex.getIsSubstituted()).isFalse();
    }

    @Test
    public void shouldRemoveSubstituteThesisWhenIndexNotFound() {
        // given
        var thesisId = 1;
        var substitutionThesisId = 2;

        var thesis = new Thesis();
        thesis.setId(thesisId);
        var substitutionThesis = new Thesis();
        substitutionThesis.setId(substitutionThesisId);

        thesis.setSubstitutedBy(substitutionThesis);
        substitutionThesis.setSubstituteFor(thesis);

        when(thesisJPAService.findOne(thesisId)).thenReturn(thesis);
        when(documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(thesisId))
            .thenReturn(Optional.empty());

        // when
        thesisService.removeSubstituteThesis(thesisId);

        // then
        verify(thesisJPAService).findOne(thesisId);
        verify(thesisJPAService, times(2)).save(any(Thesis.class));
        verify(documentPublicationIndexRepository).findDocumentPublicationIndexByDatabaseId(
            thesisId);
        verify(documentPublicationIndexRepository, never()).save(any());

        assertThat(thesis.getSubstitutedBy()).isNull();
        assertThat(substitutionThesis.getSubstituteFor()).isNull();
    }

    private Set<DocumentFile> createMockDocuments(int count) {
        return IntStream.range(0, count).mapToObj(i -> {
                var docFile = new DocumentFile();
                docFile.setId(i);
                return docFile;
            })
            .collect(Collectors.toSet());
    }
}
