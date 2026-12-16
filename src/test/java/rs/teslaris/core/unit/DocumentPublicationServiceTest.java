package rs.teslaris.core.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atMostOnce;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.jbibtex.BibTeXEntry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.test.util.ReflectionTestUtils;
import rs.teslaris.core.applicationevent.PublicVisibilityChangedEvent;
import rs.teslaris.core.converter.document.DocumentPublicationConverter;
import rs.teslaris.core.dto.commontypes.CrisContextInformationDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.document.DocumentIdentifierUpdateDTO;
import rs.teslaris.core.indexmodel.DocumentFileIndex;
import rs.teslaris.core.indexmodel.DocumentPublicationIndex;
import rs.teslaris.core.indexmodel.DocumentPublicationType;
import rs.teslaris.core.indexrepository.DocumentPublicationIndexRepository;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.document.AffiliationStatement;
import rs.teslaris.core.model.document.BibliographicFormat;
import rs.teslaris.core.model.document.Document;
import rs.teslaris.core.model.document.DocumentContributionType;
import rs.teslaris.core.model.document.DocumentFile;
import rs.teslaris.core.model.document.IntangibleProduct;
import rs.teslaris.core.model.document.IntellectualProperty;
import rs.teslaris.core.model.document.JournalPublication;
import rs.teslaris.core.model.document.License;
import rs.teslaris.core.model.document.MonographPublication;
import rs.teslaris.core.model.document.PersonDocumentContribution;
import rs.teslaris.core.model.document.ProceedingsPublication;
import rs.teslaris.core.model.document.ResourceType;
import rs.teslaris.core.model.document.Thesis;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.model.person.PersonName;
import rs.teslaris.core.model.person.PersonNameType;
import rs.teslaris.core.repository.document.DocumentRepository;
import rs.teslaris.core.repository.institution.AssessmentClassificationBasicInfo;
import rs.teslaris.core.repository.institution.CommissionRepository;
import rs.teslaris.core.repository.person.InvolvementRepository;
import rs.teslaris.core.service.impl.document.DocumentPublicationServiceImpl;
import rs.teslaris.core.service.interfaces.classification.AssessmentGroupResolver;
import rs.teslaris.core.service.interfaces.commontypes.CrisContextInformationService;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.commontypes.SearchService;
import rs.teslaris.core.service.interfaces.document.DocumentFileService;
import rs.teslaris.core.service.interfaces.document.DocumentLookupService;
import rs.teslaris.core.service.interfaces.document.JournalService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.person.PersonContributionService;
import rs.teslaris.core.util.exceptionhandling.exception.MissingDataException;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.core.util.exceptionhandling.exception.ThesisException;
import rs.teslaris.core.util.functional.Triple;
import rs.teslaris.core.util.institution.OrganisationUnitAssociationCalculator.Contribution;
import rs.teslaris.core.util.language.LanguageAbbreviations;
import rs.teslaris.core.util.search.ExpressionTransformer;
import rs.teslaris.core.util.search.SearchFieldsLoader;
import rs.teslaris.core.util.search.SearchRequestType;
import rs.teslaris.core.util.search.StringUtil;

@SpringBootTest
public class DocumentPublicationServiceTest {

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private DocumentFileService documentFileService;

    @Mock
    private MultilingualContentService multilingualContentService;

    @Mock
    private JournalService journalService;

    @Mock
    private SearchService<DocumentPublicationIndex> searchService;

    @Mock
    private ExpressionTransformer expressionTransformer;

    @Mock
    private PersonContributionService personContributionService;

    @Mock
    private DocumentPublicationIndexRepository documentPublicationIndexRepository;

    @Mock
    private CommissionRepository commissionRepository;

    @Mock
    private SearchFieldsLoader searchFieldsLoader;

    @Mock
    private OrganisationUnitService organisationUnitService;

    @Mock
    private InvolvementRepository involvementRepository;

    @Mock
    private DocumentLookupService documentLookupService;

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    @Mock
    private CrisContextInformationService crisContextInformationService;

    @Mock

    private AssessmentGroupResolver assessmentGroupResolver;


    @InjectMocks
    private DocumentPublicationServiceImpl documentPublicationService;


    static Stream<Arguments> shouldFindDocumentPublicationsWhenSearchingWithSimpleQuery() {
        return Stream.of(
            Arguments.of(null, null),
            Arguments.of(1, null),
            Arguments.of(null, 1),
            Arguments.of(1, 1)
        );
    }

    @BeforeEach
    public void setUp() {
        when(crisContextInformationService.readConfigurationForSystem()).thenReturn(
            new CrisContextInformationDTO(true, true, true, false,
                ".*", ".*", ".*", ".*", License.CC0, null,
                List.of(), List.of(), List.of(), List.of(), "", "", "", "", List.of(), false));
        ReflectionTestUtils.setField(documentPublicationService, "documentApprovedByDefault", true);
    }

    @Test
    public void shouldReadDocumentPublicationWhenItExists() {
        // given
        var expected = new MonographPublication();
        expected.setId(1);
        expected.setApproveStatus(ApproveStatus.APPROVED);
        when(documentLookupService.fastDocumentLookup(1)).thenReturn(expected);

        // when
        var result = documentPublicationService.readDocumentPublication(1);

        // then
        assertEquals(expected.getId(), result.getId());
    }

    @Test
    public void shouldNotReadHiddenDocumentPublicationWhenAnonymous() {
        // given
        var hidden = new MonographPublication();
        hidden.setId(1);
        hidden.setApproveStatus(ApproveStatus.APPROVED);
        hidden.setPublicationCandidate(false);
        when(documentLookupService.fastDocumentLookup(1)).thenReturn(hidden);

        // when / then
        assertThrows(NotFoundException.class,
            () -> documentPublicationService.readDocumentPublication(1));
        assertThrows(NotFoundException.class,
            () -> documentPublicationService.readBibliographicMetadataById(1,
                BibliographicFormat.BIBTEX));
    }

    @Test
    public void shouldReturnDocumentWhenItExists() {
        // given
        var expected = new MonographPublication();
        when(documentLookupService.fastDocumentLookup(1)).thenReturn(expected);

        // when
        var result = documentPublicationService.findOne(1);

        // then
        assertEquals(expected, result);
    }

    @Test
    public void shouldThrowNotFoundExceptionWhenDocumentDoesNotExist() {
        // given
        when(documentLookupService.fastDocumentLookup(1)).thenThrow(NotFoundException.class);

        // when
        assertThrows(NotFoundException.class, () -> documentPublicationService.findOne(1));

        // then (NotFoundException should be thrown)
    }

    @Test
    public void shouldDeleteDocumentFileWithProof() {
        // Given
        var documentId = 1;
        var documentFileId = 1;
        var document = new JournalPublication();
        document.setApproveStatus(ApproveStatus.REQUESTED);
        var documentFile = new DocumentFile();

        when(documentLookupService.fastDocumentLookup(documentId)).thenReturn(document);
        when(documentFileService.findOne(documentFileId)).thenReturn(documentFile);
        when(documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(
            any())).thenReturn(Optional.of(new DocumentPublicationIndex()));

        // When
        documentPublicationService.deleteDocumentFile(documentId, documentFileId);

        // Then
        verify(documentFileService, times(1)).deleteDocumentFile(any());
    }

    @Test
    public void shouldDeleteDocumentFileWithFileItem() {
        // Given
        var documentId = 1;
        var documentFileId = 1;
        var document = new JournalPublication();
        document.setApproveStatus(ApproveStatus.REQUESTED);
        var documentFile = new DocumentFile();

        when(documentLookupService.fastDocumentLookup(documentId)).thenReturn(document);
        when(documentFileService.findOne(documentFileId)).thenReturn(documentFile);
        when(documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(
            any())).thenReturn(Optional.of(new DocumentPublicationIndex()));

        // When
        documentPublicationService.deleteDocumentFile(documentId, documentFileId);

        // Then
        verify(documentFileService, times(1)).deleteDocumentFile(any());
    }

    @Test
    public void shouldAddDocumentFileWithProof() {
        // Given
        var documentId = 1;
        var isProof = true;
        var document = new JournalPublication();
        document.setApproveStatus(ApproveStatus.REQUESTED);
        var documentFile = new DocumentFile();

        when(documentLookupService.fastDocumentLookup(documentId)).thenReturn(document);
        when(documentFileService.saveNewPublicationDocument(any(DocumentFileDTO.class), eq(false),
            eq(document), anyBoolean())).thenReturn(
            documentFile);
        when(documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(
            any())).thenReturn(Optional.of(new DocumentPublicationIndex()));

        // When
        documentPublicationService.addDocumentFile(documentId, new DocumentFileDTO(), isProof);

        // Then
        verify(documentRepository, times(1)).save(document);
    }

    @Test
    public void shouldAddDocumentFileWithFileItem() {
        // Given
        var documentId = 1;
        var isProof = false;
        var document = new JournalPublication();
        document.setApproveStatus(ApproveStatus.REQUESTED);
        var documentFile = new DocumentFile();
        documentFile.setId(1);
        documentFile.setMimeType("text/xml");
        documentFile.setResourceType(ResourceType.OFFICIAL_PUBLICATION);

        when(documentLookupService.fastDocumentLookup(documentId)).thenReturn(document);
        when(documentFileService.saveNewPublicationDocument(any(DocumentFileDTO.class),
            eq(!isProof), eq(document), anyBoolean())).thenReturn(
            documentFile);
        when(documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(
            any())).thenReturn(Optional.of(new DocumentPublicationIndex()));
        when(documentFileService.findDocumentFileIndexByDatabaseId(any())).thenReturn(
            Optional.of(new DocumentFileIndex()));

        // When
        documentPublicationService.addDocumentFile(documentId, new DocumentFileDTO(), isProof);

        // Then
        verify(documentRepository, times(1)).save(document);
    }

    @Test
    public void shouldUpdateDocumentApprovalStatusToApproved() {
        // Given
        var documentId = 1;
        var isApproved = true;
        var document = new JournalPublication();
        document.setApproveStatus(ApproveStatus.REQUESTED);
        var index = new DocumentPublicationIndex();
        index.setIsApproved(false);
        index.setIsPubliclyVisible(false);

        when(documentLookupService.fastDocumentLookup(documentId)).thenReturn(document);
        when(documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(
            documentId)).thenReturn(Optional.of(index));

        // When
        documentPublicationService.updateDocumentApprovalStatus(documentId, isApproved);

        // Then
        assertEquals(ApproveStatus.APPROVED, document.getApproveStatus());
        assertTrue(index.getIsApproved());
        assertTrue(index.getIsPubliclyVisible());
        verify(documentRepository, times(1)).save(document);
        verify(documentPublicationIndexRepository).save(index);
        verify(applicationEventPublisher).publishEvent(new PublicVisibilityChangedEvent(
            DocumentPublicationType.JOURNAL_PUBLICATION.name(), documentId, true));
    }

    @Test
    public void shouldNotChangeApprovalStatusThatIsNotRequested() {
        // Given
        var documentId = 1;
        var document = new JournalPublication();
        document.setApproveStatus(ApproveStatus.DECLINED);

        when(documentLookupService.fastDocumentLookup(documentId)).thenReturn(document);

        // When
        documentPublicationService.updateDocumentApprovalStatus(documentId, true);

        // Then
        assertEquals(ApproveStatus.DECLINED, document.getApproveStatus());
        verify(documentPublicationIndexRepository, never()).save(any());
        verify(applicationEventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    public void shouldUpdateDocumentApprovalStatusToDeclined() {
        // Given
        var documentId = 1;
        var isApproved = false;
        var document = new JournalPublication();
        document.setApproveStatus(ApproveStatus.REQUESTED);

        when(documentLookupService.fastDocumentLookup(documentId)).thenReturn(document);

        // When
        documentPublicationService.updateDocumentApprovalStatus(documentId, isApproved);

        // Then
        assertEquals(ApproveStatus.DECLINED, document.getApproveStatus());
        verify(documentRepository, times(1)).save(document);
        verify(applicationEventPublisher).publishEvent(new PublicVisibilityChangedEvent(
            DocumentPublicationType.JOURNAL_PUBLICATION.name(), documentId, false));
    }

    @ParameterizedTest
    @MethodSource("shouldFindDocumentPublicationsWhenSearchingWithSimpleQuery")
    public void shouldFindDocumentPublicationsWhenSearchingWithSimpleQuery(Integer institutionId,
                                                                           Integer commissionId) {
        // given
        var tokens = Arrays.asList("ključna", "ријеч", "keyword");
        var pageable = PageRequest.of(0, 10);

        when(searchService.runQuery(any(), any(), any(), any())).thenReturn(
            new PageImpl<>(
                List.of(new DocumentPublicationIndex(), new DocumentPublicationIndex())));

        // when
        var result =
            documentPublicationService.searchDocumentPublications(new ArrayList<>(tokens),
                pageable, SearchRequestType.SIMPLE, institutionId, commissionId, false, false,
                null, false, false, false, null, null);

        // then
        assertEquals(result.getTotalElements(), 2L);
    }

    @Test
    public void shouldFindDocumentPublicationsWhenSearchingWithAdvancedQuery() {
        // given
        var tokens = List.of("keyword_sr:ključna ријеч");
        var pageable = PageRequest.of(0, 10);

        when(searchService.runQuery(any(), any(), any(), any())).thenReturn(
            new PageImpl<>(
                List.of(new DocumentPublicationIndex(), new DocumentPublicationIndex())));

        // when
        var result =
            documentPublicationService.searchDocumentPublications(new ArrayList<>(tokens),
                pageable, SearchRequestType.ADVANCED, null, null,
                null, null, new ArrayList<>(), false,
                false, false, null, null);

        // then
        assertEquals(result.getTotalElements(), 2L);
    }

    @Test
    public void shouldGetDocumentPublicationCount() {
        // Given
        var expectedCount = 42L;
        when(documentPublicationIndexRepository.countPubliclyVisiblePublications()).thenReturn(
            expectedCount);

        // When
        long actualCount = documentPublicationService.getPublicationCount();

        // Then
        assertEquals(expectedCount, actualCount);
        verify(documentPublicationIndexRepository, times(1)).countPubliclyVisiblePublications();
    }

    @Test
    public void testDeleteDocumentPublication() {
        // Given
        var documentId = 1;
        when(documentLookupService.fastDocumentLookup(documentId)).thenReturn(
            new JournalPublication());
        when(
            documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(documentId))
            .thenReturn(Optional.of(new DocumentPublicationIndex()));

        // When
        documentPublicationService.deleteDocumentPublication(documentId);

        // Then
        verify(documentRepository, times(1)).save(any());
        verify(documentPublicationIndexRepository, times(1)).delete(any());
    }

    @Test
    public void shouldNotRemoveDocumentPublicationIndexWhenNotIndexed() {
        // Given
        var documentId = 1;

        when(documentLookupService.fastDocumentLookup(documentId)).thenReturn(
            new JournalPublication());
        when(
            documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(documentId))
            .thenReturn(Optional.empty());

        // When
        documentPublicationService.deleteDocumentPublication(documentId);

        // Then
        verify(documentRepository, times(1)).save(any());
        verify(documentPublicationIndexRepository, never()).delete(any());
    }

    @Test
    public void shouldDeleteIndexes() {
        // Given: No need for any specific arrangement

        // When
        documentPublicationService.deleteIndexes();

        // Then
        verify(documentPublicationIndexRepository, times(1)).deleteAll();
    }

    @Test
    public void shouldFindResearcherPublications() {
        // given
        var authorId = 123;
        var pageable = PageRequest.of(0, 10);
        var expectedPage = new PageImpl<>(List.of(new DocumentPublicationIndex()));
        when(searchService.runQuery(any(), any(), any(), any())).thenReturn(expectedPage);

        // when
        var resultPage =
            documentPublicationService.findResearcherPublications(authorId, Collections.emptyList(),
                Collections.emptyList(), Collections.emptyList(), DocumentContributionType.AUTHOR,
                pageable);

        // then
        assertEquals(expectedPage, resultPage);
        verify(searchService).runQuery(any(), any(), any(), any());
    }

    @Test
    public void shouldReadPubliclyVisibleDocumentsForPublisherWhenAnonymous() {
        // given
        var expected = new DocumentPublicationIndex();
        var pageable = Pageable.ofSize(5);
        when(documentPublicationIndexRepository.findByPublisherIdAndIsPubliclyVisibleTrue(1,
            pageable)).thenReturn(new PageImpl<>(List.of(expected)));

        // when
        var result = documentPublicationService.findPublicationsForPublisher(1, pageable);

        // then
        assertEquals(1, result.getTotalElements());
    }

    @Test
    public void shouldReadAllDocumentsForPublisherWhenLoggedIn() {
        // given
        var expected = new DocumentPublicationIndex();
        var pageable = Pageable.ofSize(5);
        when(documentPublicationIndexRepository.findByPublisherId(1, pageable)).thenReturn(
            new PageImpl<>(List.of(expected)));
        SecurityContextHolder.setContext(new SecurityContextImpl(
            new TestingAuthenticationToken("user", "password", "ROLE_USER")));

        // when
        try {
            var result = documentPublicationService.findPublicationsForPublisher(1, pageable);

            // then
            assertEquals(1, result.getTotalElements());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    public void shouldFindDocumentDuplicates() {
        // given
        var titles = Arrays.asList("titleSr", "titleEn", "titleRu");

        when(searchService.runQuery(any(), any(), any(), any())).thenReturn(
            new PageImpl<>(
                List.of(new DocumentPublicationIndex(), new DocumentPublicationIndex())));

        // when
        var result =
            documentPublicationService.findDocumentDuplicates(titles, "DOI", "scopusId",
                "openAlexId", "webOfScienceId", List.of("internalId"));

        // then
        assertEquals(result.getTotalElements(), 2L);
    }

    @Test
    void shouldDoNothingWhenContributionDoesNotExist() {
        // Given
        var personId = 1;
        var documentId = 1;
        when(personContributionService.findContributionForResearcherAndDocument(personId,
            documentId))
            .thenReturn(null);

        // When
        documentPublicationService.unbindResearcherFromContribution(personId, documentId);

        // Then
        verify(personContributionService, never()).save(any());
        verify(documentRepository, never()).findById(any());
        verify(documentPublicationIndexRepository,
            never()).findDocumentPublicationIndexByDatabaseId(any());
    }

    @Test
    void shouldUpdateIndexWhenDocumentAndIndexExist() {
        // Given
        var personId = 1;
        var documentId = 1;

        var contribution = new PersonDocumentContribution();
        contribution.setPerson(new Person() {{
            setId(1);
        }});

        var document = new IntangibleProduct();
        var index = new DocumentPublicationIndex();

        when(personContributionService.findContributionForResearcherAndDocument(personId,
            documentId))
            .thenReturn(contribution);
        when(documentLookupService.fastDocumentLookup(documentId)).thenReturn(document);
        when(
            documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(documentId))
            .thenReturn(Optional.of(index));

        // When
        documentPublicationService.unbindResearcherFromContribution(personId, documentId);

        // Then
        verify(documentRepository).findById(documentId);
        verify(documentPublicationIndexRepository).findDocumentPublicationIndexByDatabaseId(
            documentId);
    }

    @Test
    void shouldNotUpdateIndexWhenDocumentDoesNotExist() {
        // Given
        var personId = 1;
        var documentId = 1;

        var contribution = new PersonDocumentContribution();
        contribution.setPerson(new Person() {{
            setId(1);
        }});

        when(personContributionService.findContributionForResearcherAndDocument(personId,
            documentId))
            .thenReturn(contribution);
        when(documentLookupService.fastDocumentLookup(documentId)).thenThrow(
            NotFoundException.class);

        // When
        documentPublicationService.unbindResearcherFromContribution(personId, documentId);

        // Then
        verify(documentPublicationIndexRepository, never()).save(any());
    }

    @Test
    void shouldNotUpdateIndexWhenIndexDoesNotExist() {
        // Given
        var personId = 1;
        var documentId = 1;

        var contribution = new PersonDocumentContribution();
        contribution.setPerson(new Person() {{
            setId(1);
        }});
        var document = new IntangibleProduct();

        when(personContributionService.findContributionForResearcherAndDocument(personId,
            documentId)).thenReturn(contribution);
        when(documentLookupService.fastDocumentLookup(documentId)).thenReturn(document);
        when(
            documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(documentId))
            .thenReturn(Optional.empty());

        // When
        documentPublicationService.unbindResearcherFromContribution(personId, documentId);

        // Then
        verify(documentPublicationIndexRepository, never()).save(any());
    }

    @Test
    void shouldReturnNonAffiliatedDocuments() {
        // Given
        var organisationUnitId = 1;
        var personId = 100;
        var pageable = PageRequest.of(0, 10);

        var nonAffiliatedDocumentIds = List.of(10, 20, 30);
        var documentPublicationIndexes = List.of(
            new DocumentPublicationIndex(),
            new DocumentPublicationIndex(),
            new DocumentPublicationIndex()
        );
        var expectedPage =
            new PageImpl<>(documentPublicationIndexes, pageable, documentPublicationIndexes.size());

        when(personContributionService.getIdsOfNonRelatedDocuments(organisationUnitId, personId))
            .thenReturn(nonAffiliatedDocumentIds);
        when(documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseIdIn(
            nonAffiliatedDocumentIds, pageable))
            .thenReturn(expectedPage);

        // When
        var result =
            documentPublicationService.findNonAffiliatedDocuments(organisationUnitId, personId,
                pageable);

        // Then
        assertEquals(expectedPage, result);
        verify(personContributionService, times(1)).getIdsOfNonRelatedDocuments(organisationUnitId,
            personId);
        verify(documentPublicationIndexRepository,
            times(1)).findDocumentPublicationIndexByDatabaseIdIn(nonAffiliatedDocumentIds,
            pageable);
    }

    @Test
    void shouldReturnEmptyPageWhenNoDocumentsFound() {
        // Given
        var organisationUnitId = 1;
        var personId = 100;
        var pageable = PageRequest.of(0, 10);

        when(personContributionService.getIdsOfNonRelatedDocuments(organisationUnitId, personId))
            .thenReturn(List.of());
        when(
            documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseIdIn(List.of(),
                pageable))
            .thenReturn(Page.empty());

        // When
        var result =
            documentPublicationService.findNonAffiliatedDocuments(organisationUnitId, personId,
                pageable);

        // Then
        assertTrue(result.isEmpty());
        verify(personContributionService, times(1)).getIdsOfNonRelatedDocuments(organisationUnitId,
            personId);
        verify(documentPublicationIndexRepository,
            times(1)).findDocumentPublicationIndexByDatabaseIdIn(List.of(), pageable);
    }

    @Test
    void shouldReturnFalseWhenNeitherDoiNorScopusIdExists() {
        // given
        var identifier = "10.1234/example-doi";
        var documentPublicationId = 1;
        when(documentRepository.existsByDoi(identifier, documentPublicationId)).thenReturn(false);
        when(documentRepository.existsByScopusId(identifier, documentPublicationId)).thenReturn(
            false);

        // when
        var result =
            documentPublicationService.isIdentifierInUse(identifier, documentPublicationId);

        // then
        assertFalse(result);
        verify(documentRepository).existsByDoi(identifier, documentPublicationId);
        verify(documentRepository).existsByScopusId(identifier, documentPublicationId);
    }

    @Test
    void shouldReturnTrueWhenIdentifierExists() {
        // given
        var identifier = "10.1234/example-doi";
        var documentPublicationId = 1;
        when(documentRepository.existsByDoi(identifier, documentPublicationId)).thenReturn(true);
        when(documentRepository.existsByScopusId(identifier, documentPublicationId)).thenReturn(
            false);

        // when
        var result =
            documentPublicationService.isIdentifierInUse(identifier, documentPublicationId);

        // then
        assertTrue(result);
        verify(documentRepository, atMostOnce()).existsByDoi(identifier, documentPublicationId);
        verify(documentRepository, atMostOnce()).existsByScopusId(identifier,
            documentPublicationId);
    }

    @Test
    void shouldReturnTrueWhenScopusIdExists() {
        // given
        var identifier = "SCOPUS123456";
        var documentPublicationId = 1;
        when(documentRepository.existsByDoi(identifier, documentPublicationId)).thenReturn(false);
        when(documentRepository.existsByScopusId(identifier, documentPublicationId)).thenReturn(
            true);

        // when
        var result =
            documentPublicationService.isIdentifierInUse(identifier, documentPublicationId);

        // then
        assertTrue(result);
        verify(documentRepository, atMostOnce()).existsByDoi(identifier, documentPublicationId);
        verify(documentRepository, atMostOnce()).existsByScopusId(identifier,
            documentPublicationId);
    }

    @Test
    void shouldReturnTrueWhenBothDoiAndScopusIdExist() {
        // given
        var identifier = "10.1234/example-doi";
        var documentPublicationId = 1;
        when(documentRepository.existsByDoi(identifier, documentPublicationId)).thenReturn(true);
        when(documentRepository.existsByScopusId(identifier, documentPublicationId)).thenReturn(
            true);

        // when
        var result =
            documentPublicationService.isIdentifierInUse(identifier, documentPublicationId);

        // then
        assertTrue(result);
        verify(documentRepository, atMostOnce()).existsByDoi(identifier, documentPublicationId);
        verify(documentRepository, atMostOnce()).existsByScopusId(identifier,
            documentPublicationId);
    }

    @Test
    void shouldUpdateAssessedByWhenReindexDocumentVolatileInformation() {
        // Given
        var documentId = 1;
        var documentIndex = mock(DocumentPublicationIndex.class);
        when(
            documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(documentId))
            .thenReturn(Optional.of(documentIndex));
        var assessments =
            List.of(new AssessmentClassificationBasicInfo(5, "M84", false),
                new AssessmentClassificationBasicInfo(4, "M83", true));
        when(commissionRepository.findAssessmentClassificationBasicInfoForDocument(
            documentId)).thenReturn(
            assessments);

        // When
        documentPublicationService.reindexDocumentVolatileInformation(documentId);

        // Then
        verify(documentIndex).setAssessedBy(any());
    }

    @Test
    void shouldReturnResearchOutputIdsWhenDocumentExists() {
        // given
        var documentId = 1;
        var expectedResearchOutputIds = List.of(101, 102, 103);
        var documentIndex = new DocumentPublicationIndex();
        documentIndex.setResearchOutputIds(expectedResearchOutputIds);

        when(
            documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(documentId))
            .thenReturn(Optional.of(documentIndex));

        // when
        var result = documentPublicationService.getResearchOutputIdsForDocument(documentId);

        // then
        assertEquals(expectedResearchOutputIds, result);
    }

    @Test
    void shouldThrowNotFoundExceptionWhenFetchingOutputsAndDocumentDoesNotExist() {
        // given
        var documentId = 999;
        when(
            documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(documentId))
            .thenReturn(Optional.empty());

        // when / then
        var exception = assertThrows(NotFoundException.class,
            () -> documentPublicationService.getResearchOutputIdsForDocument(documentId));

        assertEquals("Document with ID " + documentId + " does not exist.", exception.getMessage());
    }

    @Test
    void shouldReturnDocumentCountsBelongingToInstitution() {
        // given
        var institutionId = 1;
        when(documentPublicationIndexRepository.countAssessable()).thenReturn(200L);
        when(documentPublicationIndexRepository.countAssessableByOrganisationUnitIds(institutionId))
            .thenReturn(80L);

        // when
        var result =
            documentPublicationService.getDocumentCountsBelongingToInstitution(institutionId);

        // then
        assertEquals(200L, result.a);
        assertEquals(80L, result.b);
    }

    @Test
    void shouldReturnAssessedDocumentCountsForCommission() {
        // given
        var institutionId = 1;
        var commissionId = 2;
        when(documentPublicationIndexRepository.countByAssessedBy(commissionId)).thenReturn(60L);
        when(documentPublicationIndexRepository.countByOrganisationUnitIdsAndAssessedBy(
            institutionId, commissionId))
            .thenReturn(25L);

        // when
        var result =
            documentPublicationService.getAssessedDocumentCountsForCommission(institutionId,
                commissionId);

        // then
        assertEquals(60L, result.a);
        assertEquals(25L, result.b);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void shouldReturnSearchFields(Boolean onlyExportFields) {
        // Given
        var expectedFields = List.of(
            new Triple<>("field1", List.of(new MultilingualContentDTO()), "Type1"),
            new Triple<>("field2", List.of(new MultilingualContentDTO()), "Type2")
        );

        when(searchFieldsLoader.getSearchFields(any(), anyBoolean())).thenReturn(expectedFields);

        // When
        var result = documentPublicationService.getSearchFields(onlyExportFields);

        // Then
        assertNotNull(result);
        assertEquals(expectedFields.size(), result.size());
    }

    @Test
    public void shouldReturnSortedWordFrequenciesForDocumentInSerbian() {
        // given
        Integer documentId = 123;
        DocumentPublicationIndex mockDoc = mock(DocumentPublicationIndex.class);
        List<String> terms = List.of("abc", "def", "abc", "xyz", "xyz", "xyz");

        when(
            documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseIdAndType(
                documentId, DocumentPublicationType.JOURNAL_PUBLICATION.name()))
            .thenReturn(Optional.of(mockDoc));
        when(mockDoc.getWordcloudTokensSr()).thenReturn(terms);

        // when
        var result = documentPublicationService.getWordCloudForSingleDocument(documentId,
            DocumentPublicationType.JOURNAL_PUBLICATION,
            LanguageAbbreviations.SERBIAN);

        // then
        assertEquals(3, result.size());
        assertEquals("xyz", result.get(0).a);
        assertEquals(3L, result.get(0).b);
        assertEquals("abc", result.get(1).a);
        assertEquals(2L, result.get(1).b);
        assertEquals("def", result.get(2).a);
        assertEquals(1L, result.get(2).b);
    }

    @Test
    public void shouldReturnSortedWordFrequenciesForDocumentInSerbianCyrillic() {
        // given
        Integer documentId = 123;
        DocumentPublicationIndex mockDoc = mock(DocumentPublicationIndex.class);
        List<String> terms = List.of("abc", "def", "abc", "xyz", "xyz", "xyz");

        when(
            documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseIdAndType(
                documentId, DocumentPublicationType.PROCEEDINGS_PUBLICATION.name()))
            .thenReturn(Optional.of(mockDoc));
        when(mockDoc.getWordcloudTokensSr()).thenReturn(terms);
        when(mockDoc.getHasSrContent()).thenReturn(true);

        // when
        var result = documentPublicationService.getWordCloudForSingleDocument(documentId,
            DocumentPublicationType.PROCEEDINGS_PUBLICATION,
            LanguageAbbreviations.SERBIAN_CYRILLIC);

        // then
        assertEquals(3, result.size());
        assertEquals("xyз", result.get(0).a);
        assertEquals(3L, result.get(0).b);
        assertEquals("абц", result.get(1).a);
        assertEquals(2L, result.get(1).b);
        assertEquals("деф", result.get(2).a);
        assertEquals(1L, result.get(2).b);
    }

    @Test
    public void shouldThrowNotFoundExceptionForMissingDocument() {
        // given
        Integer documentId = 999;
        when(
            documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(documentId))
            .thenReturn(Optional.empty());

        // when & then
        assertThrows(NotFoundException.class, () -> {
            documentPublicationService.getWordCloudForSingleDocument(documentId,
                DocumentPublicationType.THESIS,
                LanguageAbbreviations.SERBIAN);
        });
    }

    @Test
    public void shouldUseForeignLanguageTokensWhenRequested() {
        // given
        Integer documentId = 456;
        DocumentPublicationIndex mockDoc = mock(DocumentPublicationIndex.class);
        List<String> foreignTerms = List.of("uno", "dos", "uno", "tres");

        when(
            documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseIdAndType(
                documentId, DocumentPublicationType.MONOGRAPH_PUBLICATION.name()))
            .thenReturn(Optional.of(mockDoc));
        when(mockDoc.getWordcloudTokensOther()).thenReturn(foreignTerms);

        // when
        var result = documentPublicationService.getWordCloudForSingleDocument(documentId,
            DocumentPublicationType.MONOGRAPH_PUBLICATION,
            LanguageAbbreviations.ENGLISH);

        // then
        assertEquals(3, result.size());
        assertEquals("uno", result.getFirst().a);
        assertEquals(2L, result.getFirst().b);
    }

    @Test
    void testFindDocumentByCommonIdentifier_WithValidIds() {
        // Given
        var doi = "https://doi.org/10.1234/test";
        var openAlexId = "https://openalex.org/W123456789";
        var mockDocument = new JournalPublication();
        Optional<Document> expected = Optional.of(mockDocument);

        when(documentRepository.findByOpenAlexIdOrDoiOrScopusIdOrWOSId("W123456789", "10.1234/test",
            "1234567", "123123123123123"))
            .thenReturn(expected);

        // When
        var result =
            documentPublicationService.findDocumentByCommonIdentifier(doi, openAlexId, "1234567",
                "WOS:123123123123123");

        // Then
        assertTrue(result.isPresent());
        assertEquals(mockDocument, result.get());
        verify(documentRepository).findByOpenAlexIdOrDoiOrScopusIdOrWOSId("W123456789",
            "10.1234/test",
            "1234567", "123123123123123");
    }

    @Test
    void testFindDocumentByCommonIdentifier_WithNullValues() {
        // Given
        when(documentRepository.findByOpenAlexIdOrDoiOrScopusIdOrWOSId("NOT_PRESENT", "NOT_PRESENT",
            "NOT_PRESENT", "NOT_PRESENT"))
            .thenReturn(Optional.empty());

        // When
        var result =
            documentPublicationService.findDocumentByCommonIdentifier(null, null, null, null);

        // Then
        assertTrue(result.isEmpty());
        verify(documentRepository).findByOpenAlexIdOrDoiOrScopusIdOrWOSId("NOT_PRESENT",
            "NOT_PRESENT",
            "NOT_PRESENT", "NOT_PRESENT");
    }

    @Test
    void testFindDocumentByCommonIdentifier_WithBlankValues() {
        // Given
        when(documentRepository.findByOpenAlexIdOrDoiOrScopusIdOrWOSId("NOT_PRESENT", "NOT_PRESENT",
            "NOT_PRESENT", "NOT_PRESENT"))
            .thenReturn(Optional.empty());

        // When
        var result = documentPublicationService.findDocumentByCommonIdentifier(" ", " ", " ", " ");

        // Then
        assertTrue(result.isEmpty());
        verify(documentRepository).findByOpenAlexIdOrDoiOrScopusIdOrWOSId("NOT_PRESENT",
            "NOT_PRESENT",
            "NOT_PRESENT", "NOT_PRESENT");
    }

    @Test
    void shouldReturnTrueWhenDoiExists() {
        // Given
        var doi = "10.1234/example";
        when(documentRepository.existsByDoi(doi, null)).thenReturn(true);

        // When
        boolean result = documentPublicationService.isDoiInUse(doi);

        // Then
        assertTrue(result);
        verify(documentRepository).existsByDoi(doi, null);
    }

    @Test
    void shouldReturnFalseWhenDoiDoesNotExist() {
        // Given
        var doi = "10.5678/unused";
        when(documentRepository.existsByDoi(doi, null)).thenReturn(false);

        // When
        boolean result = documentPublicationService.isDoiInUse(doi);

        // Then
        assertFalse(result);
        verify(documentRepository).existsByDoi(doi, null);
    }

    @Test
    void shouldArchiveDocument() {
        // Given
        var documentId = 1;
        var document = new IntellectualProperty();
        document.setId(documentId);
        document.setTitle(new HashSet<>(List.of(mock(MultiLingualContent.class))));
        document.setDocumentDate(new FlexibleDate(2023, 5, 1));

        when(documentLookupService.fastDocumentLookup(documentId)).thenReturn(document);

        // When
        documentPublicationService.archiveDocument(documentId);

        // Then
        assertTrue(document.getIsArchived());
        verify(documentRepository).save(document);
    }

    @Test
    void shouldThrowExceptionWhenArchivingThesis() {
        // Given
        var documentId = 2;
        var thesis = new Thesis();
        thesis.setId(documentId);

        when(documentLookupService.fastDocumentLookup(documentId)).thenReturn(thesis);

        // When & Then
        assertThrows(ThesisException.class,
            () -> documentPublicationService.archiveDocument(documentId));
        verify(documentRepository, never()).save(any());
    }

    @Test
    void shouldThrowExceptionWhenArchivingWithMissingData() {
        // Given
        var documentId = 3;
        var document = new IntangibleProduct();
        document.setId(documentId);
        document.setTitle(new HashSet<>());
        document.setDocumentDate(new FlexibleDate(2023, 6));

        when(documentLookupService.fastDocumentLookup(documentId)).thenReturn(document);

        // When & Then
        assertThrows(MissingDataException.class,
            () -> documentPublicationService.archiveDocument(documentId));
        verify(documentRepository, never()).save(any());
    }

    @Test
    void shouldUnarchiveDocument() {
        // Given
        var documentId = 4;
        var document = new IntangibleProduct();
        document.setId(documentId);
        document.setIsArchived(true);

        when(documentLookupService.fastDocumentLookup(documentId)).thenReturn(document);

        // When
        documentPublicationService.unarchiveDocument(documentId);

        // Then
        assertFalse(document.getIsArchived());
        verify(documentRepository).save(document);
    }

    @ParameterizedTest
    @EnumSource(value = BibliographicFormat.class, names = {"BIBTEX"})
    void shouldReadBibTeXMetadata(BibliographicFormat format) {
        // Given
        var documentId = 1;
        var documentPublication = mock(Document.class);
        when(documentPublication.getApproveStatus()).thenReturn(ApproveStatus.APPROVED);
        when(documentPublication.getPublicationCandidate()).thenReturn(true);
        when(documentLookupService.fastDocumentLookup(documentId)).thenReturn(documentPublication);

        try (MockedStatic<DocumentPublicationConverter> mockedConverter = mockStatic(
            DocumentPublicationConverter.class);
             MockedStatic<StringUtil> mockedStringUtil = mockStatic(StringUtil.class)) {

            var fakeEntry = mock(BibTeXEntry.class);
            mockedConverter.when(
                    () -> DocumentPublicationConverter.toBibTeXEntry(documentPublication,
                        LanguageAbbreviations.ENGLISH))
                .thenReturn(fakeEntry);
            mockedStringUtil.when(() -> StringUtil.bibTexEntryToString(fakeEntry))
                .thenReturn("bibtex-string");

            // When
            var result =
                documentPublicationService.readBibliographicMetadataById(documentId, format);

            // Then
            assertEquals("bibtex-string", result);
            verify(documentLookupService).fastDocumentLookup(documentId);
        }
    }

    @ParameterizedTest
    @EnumSource(value = BibliographicFormat.class, names = {"REFMAN"})
    void shouldReadRefmanMetadata(BibliographicFormat format) {
        // Given
        var documentId = 2;
        var documentPublication = mock(Document.class);
        when(documentPublication.getApproveStatus()).thenReturn(ApproveStatus.APPROVED);
        when(documentPublication.getPublicationCandidate()).thenReturn(true);
        when(documentLookupService.fastDocumentLookup(documentId)).thenReturn(documentPublication);

        try (MockedStatic<DocumentPublicationConverter> mockedConverter = mockStatic(
            DocumentPublicationConverter.class)) {
            mockedConverter.when(
                    () -> DocumentPublicationConverter.toTaggedFormat(documentPublication,
                        LanguageAbbreviations.ENGLISH, true))
                .thenReturn("refman-string");

            // When
            var result =
                documentPublicationService.readBibliographicMetadataById(documentId, format);

            // Then
            assertEquals("refman-string", result);
            verify(documentLookupService).fastDocumentLookup(documentId);
        }
    }

    @ParameterizedTest
    @EnumSource(value = BibliographicFormat.class, names = {"ENDNOTE"})
    void shouldReadEndnoteMetadata(BibliographicFormat format) {
        // Given
        var documentId = 3;
        var documentPublication = mock(Document.class);
        when(documentPublication.getApproveStatus()).thenReturn(ApproveStatus.APPROVED);
        when(documentPublication.getPublicationCandidate()).thenReturn(true);
        when(documentLookupService.fastDocumentLookup(documentId)).thenReturn(documentPublication);

        try (MockedStatic<DocumentPublicationConverter> mockedConverter = mockStatic(
            DocumentPublicationConverter.class)) {
            mockedConverter.when(
                    () -> DocumentPublicationConverter.toTaggedFormat(documentPublication,
                        LanguageAbbreviations.ENGLISH, false))
                .thenReturn("endnote-string");

            // When
            var result =
                documentPublicationService.readBibliographicMetadataById(documentId, format);

            // Then
            assertEquals("endnote-string", result);
            verify(documentLookupService).fastDocumentLookup(documentId);
        }
    }

    @Test
    void whenDocumentDoesNotExistThenNoInteractions() {
        // Given
        when(documentLookupService.fastDocumentLookup(1)).thenThrow(NotFoundException.class);

        // When & Then
        assertThrows(NotFoundException.class,
            () -> documentPublicationService.unbindInstitutionResearchersFromDocument(10, 1));

        verifyNoInteractions(
            involvementRepository,
            documentPublicationIndexRepository,
            personContributionService
        );
    }

    @Test
    void whenContributorWithoutPersonThenSkipProcessing() {
        // Given
        var doc = new MonographPublication();
        var contribution = new PersonDocumentContribution();
        doc.setContributors(Set.of(contribution));

        when(documentLookupService.fastDocumentLookup(1)).thenReturn(doc);
        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(10))
            .thenReturn(List.of(10, 20));

        // When
        documentPublicationService.unbindInstitutionResearchersFromDocument(10, 1);

        // Then
        verify(personContributionService, never()).save(any());
    }

    @Test
    void whenContributorHasEmploymentInInstitutionThenMigrateToUnmanaged() {
        // Given
        var doc = new ProceedingsPublication();
        var contribution = new PersonDocumentContribution();
        var person = new Person();
        person.setId(7);
        contribution.setPerson(person);
        doc.setContributors(Set.of(contribution));

        when(documentLookupService.fastDocumentLookup(1)).thenReturn(doc);
        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(10))
            .thenReturn(List.of(10, 20));
        when(involvementRepository.findActiveEmploymentInstitutionIds(7))
            .thenReturn(List.of(20));

        // When
        documentPublicationService.unbindInstitutionResearchersFromDocument(10, 1);

        // Then
        verify(personContributionService).save(contribution);
        assertNull(contribution.getPerson());
        assertTrue(contribution.getInstitutions().isEmpty());
        assertFalse(contribution.getIsCorrespondingContributor());
    }

    @Test
    void whenAllAuthorIdsAreNonPositiveThenNotifyAdmins() {
        // Given
        var doc = new IntangibleProduct();
        doc.setContributors(new HashSet<>(Set.of(new PersonDocumentContribution() {{
            setAffiliationStatement(new AffiliationStatement() {{
                setDisplayPersonName(
                    new PersonName("John", null, "Doe", null, null, PersonNameType.DISPLAY_NAME));
            }});
            setContributionType(DocumentContributionType.AUTHOR);
            setIsCorrespondingContributor(false);
            setIsMainContributor(false);
        }})));

        var index = new DocumentPublicationIndex();
        index.setAuthorIds(new ArrayList<>(List.of(-1, 0)));

        when(documentLookupService.fastDocumentLookup(1)).thenReturn(doc);
        when(documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(1))
            .thenReturn(Optional.of(index));

        // When
        documentPublicationService.unbindInstitutionResearchersFromDocument(10, 1);

        // Then
        verify(personContributionService).notifyAdminsAboutUnbindedContribution(doc);
    }

    @Test
    void whenAuthorIdsContainPositiveThenDoNotNotifyAdmins() {
        // Given
        var doc = new IntangibleProduct();
        doc.setContributors(Collections.emptySet());

        var index = new DocumentPublicationIndex();
        index.setAuthorIds(new ArrayList<>(List.of(-1, 2)));

        when(documentLookupService.fastDocumentLookup(1)).thenReturn(doc);
        when(documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(1))
            .thenReturn(Optional.of(index));

        // When
        documentPublicationService.unbindInstitutionResearchersFromDocument(10, 1);

        // Then
        verify(personContributionService, never())
            .notifyAdminsAboutUnbindedContribution(any());
    }

    @Test
    void whenNoDocumentsFoundThenDoNothing() {
        // Given
        var spyService = Mockito.spy(documentPublicationService);
        var emptyPage = new PageImpl<DocumentPublicationIndex>(List.of());
        doReturn(emptyPage)
            .when(spyService)
            .searchDocumentPublications(any(), any(), any(), any(), any(), any(), anyBoolean(),
                any(), any(), any(), any(), any(), any());

        // When
        spyService.deleteNonManagedDocuments();

        // Then
        verify(spyService, never()).deleteDocumentPublication(any());
    }

    @Test
    void whenSinglePageOfDocumentsThenDeleteEachOnce() {
        // Given
        var spyService = Mockito.spy(documentPublicationService);
        var doc1 = new DocumentPublicationIndex();
        doc1.setDatabaseId(1);
        var doc2 = new DocumentPublicationIndex();
        doc2.setDatabaseId(2);

        var page = new PageImpl<>(List.of(doc1, doc2), PageRequest.of(0, 100), 2);

        doReturn(page)
            .when(spyService)
            .searchDocumentPublications(any(), any(), any(), any(), any(), any(), anyBoolean(),
                any(), any(), any(), any(), any(), any());
        doNothing()
            .when(spyService)
            .deleteDocumentPublication(any());

        // When
        spyService.deleteNonManagedDocuments();

        // Then
        verify(spyService).deleteDocumentPublication(1);
        verify(spyService).deleteDocumentPublication(2);
    }

    @Test
    void whenMultiplePagesThenIterateThroughAll() {
        // Given
        var spyService = Mockito.spy(documentPublicationService);
        var doc1 = new DocumentPublicationIndex();
        doc1.setDatabaseId(10);
        var firstPage = new PageImpl<>(
            List.of(doc1),
            PageRequest.of(0, 100),
            2
        );

        doReturn(firstPage)
            .when(spyService)
            .searchDocumentPublications(any(), any(), any(), any(), any(), any(), anyBoolean(),
                any(), any(), any(), any(), any(), any());
        doNothing()
            .when(spyService)
            .deleteDocumentPublication(any());

        // When
        spyService.deleteNonManagedDocuments();

        // Then
        verify(spyService).deleteDocumentPublication(10);
        verify(spyService, times(1)).searchDocumentPublications(any(), any(), any(), any(), any(),
            any(), anyBoolean(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void shouldUpdateAllIdentifiersWhenValuesExist() {
        // Given
        var documentId = 1;
        var document = new IntangibleProduct();
        document.setId(documentId);

        var dto = new DocumentIdentifierUpdateDTO();
        dto.setDoi("10.1234/example");
        dto.setScopusId("SC12345");
        dto.setOpenAlexId("OA6789");
        dto.setWebOfScienceId("WOS999");

        when(documentLookupService.fastDocumentLookup(documentId)).thenReturn(document);

        // When
        documentPublicationService.updateDocumentIdentifiers(documentId, dto);

        // Then
        assertEquals("10.1234/example", document.getDoi());
        assertEquals("SC12345", document.getScopusId());
        assertEquals("OA6789", document.getOpenAlexId());
        assertEquals("WOS999", document.getWebOfScienceId());

        verify(documentRepository).save(document);
    }

    @Test
    void shouldUpdateOnlyNonEmptyIdentifiers() {
        // Given
        var documentId = 2;
        var document = new IntellectualProperty();
        document.setId(documentId);
        document.setDoi("old-doi");
        document.setScopusId("old-scopus");

        var dto = new DocumentIdentifierUpdateDTO();
        dto.setDoi(""); // empty -> should not overwrite
        dto.setScopusId(null); // null -> should not overwrite
        dto.setOpenAlexId("OA111");
        dto.setWebOfScienceId("WOS222");

        when(documentLookupService.fastDocumentLookup(documentId)).thenReturn(document);

        // When
        documentPublicationService.updateDocumentIdentifiers(documentId, dto);

        // Then
        assertEquals("old-doi", document.getDoi()); // unchanged
        assertEquals("old-scopus", document.getScopusId()); // unchanged
        assertEquals("OA111", document.getOpenAlexId());
        assertEquals("WOS222", document.getWebOfScienceId());

        verify(documentRepository).save(document);
    }

    @Test
    void shouldThrowWhenDocumentNotFound() {
        // Given
        var documentId = 99;
        var dto = new DocumentIdentifierUpdateDTO();
        dto.setDoi("10.5678/xyz");

        when(documentLookupService.fastDocumentLookup(documentId)).thenThrow(
            NotFoundException.class);

        // When / Then
        assertThrows(NotFoundException.class,
            () -> documentPublicationService.updateDocumentIdentifiers(documentId, dto));

        verify(documentRepository, never()).save(any());
    }

    @Test
    public void shouldMapContributionsForAssociation() {
        // given
        var person = new Person();
        person.setId(11);
        var institution = new OrganisationUnit();
        institution.setId(33);
        var contribution = new PersonDocumentContribution();
        contribution.setPerson(person);
        contribution.getInstitutions().add(institution);
        var publication = new JournalPublication();
        publication.getContributors().add(contribution);
        when(documentLookupService.fastDocumentLookup(7)).thenReturn(publication);

        // when
        var result = documentPublicationService.getContributionsForAssociation(7);

        // then
        assertEquals(List.of(new Contribution(11, Set.of(33), null, null)), result);
    }
}
