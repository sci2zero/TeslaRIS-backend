package rs.teslaris.core.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.atMostOnce;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import rs.teslaris.core.applicationevent.MonographDateChanged;
import rs.teslaris.core.dto.commontypes.CrisContextInformationDTO;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.document.MonographDTO;
import rs.teslaris.core.indexmodel.DocumentPublicationIndex;
import rs.teslaris.core.indexrepository.DocumentPublicationIndexRepository;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.document.License;
import rs.teslaris.core.model.document.Monograph;
import rs.teslaris.core.model.user.User;
import rs.teslaris.core.repository.document.DocumentRepository;
import rs.teslaris.core.repository.document.MonographPublicationRepository;
import rs.teslaris.core.repository.document.MonographRepository;
import rs.teslaris.core.repository.institution.CommissionRepository;
import rs.teslaris.core.service.impl.document.MonographServiceImpl;
import rs.teslaris.core.service.impl.document.cruddelegate.MonographJPAServiceImpl;
import rs.teslaris.core.service.interfaces.classification.AssessmentGroupResolver;
import rs.teslaris.core.service.interfaces.commontypes.CountryService;
import rs.teslaris.core.service.interfaces.commontypes.CrisContextInformationService;
import rs.teslaris.core.service.interfaces.commontypes.IndexBulkUpdateService;
import rs.teslaris.core.service.interfaces.commontypes.LanguageTagService;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.commontypes.ResearchAreaService;
import rs.teslaris.core.service.interfaces.commontypes.SearchService;
import rs.teslaris.core.service.interfaces.document.BookSeriesService;
import rs.teslaris.core.service.interfaces.document.CitationService;
import rs.teslaris.core.service.interfaces.document.DocumentLookupService;
import rs.teslaris.core.service.interfaces.document.EventService;
import rs.teslaris.core.service.interfaces.document.JournalService;
import rs.teslaris.core.service.interfaces.document.PublisherService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitTrustConfigurationService;
import rs.teslaris.core.service.interfaces.person.PersonContributionService;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.core.util.reindex.ReindexResumeState;

@SpringBootTest
public class MonographServiceTest {

    @Mock
    private MonographJPAServiceImpl monographJPAService;

    @Mock
    private LanguageTagService languageTagService;

    @Mock
    private JournalService journalService;

    @Mock
    private BookSeriesService bookSeriesService;

    @Mock
    private ResearchAreaService researchAreaService;

    @Mock
    private PersonContributionService personContributionService;

    @Mock
    private DocumentPublicationIndexRepository documentPublicationIndexRepository;

    @Mock
    private MultilingualContentService multilingualContentService;

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private MonographRepository monographRepository;

    @Mock
    private SearchService<DocumentPublicationIndex> searchService;

    @Mock
    private CommissionRepository commissionRepository;

    @Mock
    private OrganisationUnitTrustConfigurationService organisationUnitTrustConfigurationService;

    @Mock
    private CitationService citationService;

    @Mock
    private MonographPublicationRepository monographPublicationRepository;

    @Mock
    private IndexBulkUpdateService indexBulkUpdateService;

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    @Mock
    private DocumentLookupService documentLookupService;

    @Mock
    private CountryService countryService;


    @Mock

    private AssessmentGroupResolver assessmentGroupResolver;

    @Mock
    private EventService eventService;

    @Mock
    private PublisherService publisherService;

    @Mock
    private CrisContextInformationService crisContextInformationService;

    @InjectMocks
    private MonographServiceImpl monographService;


    @BeforeEach
    public void setUp() {
        when(crisContextInformationService.readConfigurationForSystem()).thenReturn(
            new CrisContextInformationDTO(true, true, true, false,
                ".*", ".*", ".*", ".*", License.CC0, null,
                List.of(), List.of(), List.of(), List.of(), "", "", "", "", List.of(), false));
        ReflectionTestUtils.setField(monographService, "documentApprovedByDefault", true);

        var authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(new User());
        var securityContext = mock(SecurityContext.class);
        when(securityContext.getAuthentication()).thenReturn(authentication);
        SecurityContextHolder.setContext(securityContext);
    }

    @Test
    void shouldReadMonographByIdWhenMonographIsApproved() {
        // Given
        var monographId = 1;
        var monograph = new Monograph();
        monograph.setId(monographId);
        monograph.setApproveStatus(ApproveStatus.APPROVED);

        when(monographJPAService.findOne(monographId)).thenReturn(monograph);

        // When
        var monographDTO = monographService.readMonographById(monographId);

        // Then
        assertNotNull(monographDTO);
        verify(monographJPAService, times(1)).findOne(monographId);
    }

    @Test
    void shouldThrowNotFoundExceptionWhenMonographIsDeclined() {
        // Given
        var monographId = 1;
        var monograph = new Monograph();
        monograph.setId(monographId);
        monograph.setApproveStatus(ApproveStatus.DECLINED);

        when(monographJPAService.findOne(monographId)).thenReturn(monograph);

        // When
        assertThrows(NotFoundException.class,
            () -> monographService.readMonographById(monographId));

        // Then (NotFoundException should be thrown)
        verify(monographJPAService, times(1)).findOne(monographId);
    }

    @Test
    void shouldCreateAndApproveMonographWhenDocumentApprovedByDefault() {
        // Given
        var monographDTO = new MonographDTO();
        monographDTO.setLanguageIds(new ArrayList<>());
        var newMonograph = new Monograph();
        newMonograph.setApproveStatus(ApproveStatus.APPROVED);

        when(monographJPAService.save(any(Monograph.class))).thenReturn(newMonograph);

        // When
        var result = monographService.createMonograph(monographDTO, true);

        // Then
        assertNotNull(result);
        assertEquals(ApproveStatus.APPROVED, result.getApproveStatus());
        verify(monographJPAService, times(1)).save(any(Monograph.class));
    }

    @Test
    void shouldCreateAndRequestMonographWhenDocumentNotApprovedByDefault() {
        // Given
        var monographDTO = new MonographDTO();
        monographDTO.setLanguageIds(new ArrayList<>());
        var newMonograph = new Monograph();
        newMonograph.setApproveStatus(ApproveStatus.REQUESTED);

        when(monographJPAService.save(any(Monograph.class))).thenReturn(newMonograph);

        ReflectionTestUtils.setField(monographService, "documentApprovedByDefault", false);

        // When
        var result = monographService.createMonograph(monographDTO, true);

        // Then
        assertNotNull(result);
        assertEquals(ApproveStatus.REQUESTED, result.getApproveStatus());
        verify(monographJPAService, times(1)).save(any(Monograph.class));
    }

    @Test
    void shouldNotIndexMonographWhenIndexIsFalse() {
        // Given
        var monographDTO = new MonographDTO();
        monographDTO.setLanguageIds(new ArrayList<>());
        var newMonograph = new Monograph();
        newMonograph.setApproveStatus(ApproveStatus.APPROVED);

        when(monographJPAService.save(any(Monograph.class))).thenReturn(newMonograph);

        // When
        var result = monographService.createMonograph(monographDTO, false);

        // Then
        assertNotNull(result);
        assertEquals(ApproveStatus.APPROVED, result.getApproveStatus());
        verify(monographJPAService, times(1)).save(any(Monograph.class));
    }

    @Test
    void shouldUpdateMonographAndIndexWhenApproved() {
        // Given
        var monographId = 1;
        var monographDTO = new MonographDTO();
        monographDTO.setLanguageIds(new ArrayList<>());
        monographDTO.setDocumentDate(new FlexibleDateDTO(2025, null, null, null));
        var monographToUpdate = new Monograph();
        monographToUpdate.setId(monographId);
        monographToUpdate.setApproveStatus(ApproveStatus.APPROVED);

        when(monographJPAService.findOne(monographId)).thenReturn(monographToUpdate);
        when(documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(
            monographId)).thenReturn(Optional.of(new DocumentPublicationIndex()));

        // When
        monographService.editMonograph(monographId, monographDTO);

        // Then
        verify(monographJPAService, times(1)).findOne(monographId);
        verify(monographJPAService, times(1)).save(monographToUpdate);
        verify(monographPublicationRepository).setDateToAggregatedPublications(any(), any());
        verify(indexBulkUpdateService).setYearForAggregatedRecord(any(), any(), any());
        verify(applicationEventPublisher).publishEvent(any(MonographDateChanged.class));
    }

    @Test
    void shouldUpdateMonographAndNotIndexWhenNotApproved() {
        // Given
        var monographId = 1;
        var monographDTO = new MonographDTO();
        monographDTO.setLanguageIds(new ArrayList<>());
        monographDTO.setDocumentDate(new FlexibleDateDTO(2025, null, null, null));
        var monographToUpdate = new Monograph();
        monographToUpdate.setId(monographId);
        monographToUpdate.setApproveStatus(ApproveStatus.REQUESTED);

        when(monographJPAService.findOne(monographId)).thenReturn(monographToUpdate);

        // When
        monographService.editMonograph(monographId, monographDTO);

        // Then
        verify(monographJPAService, times(1)).findOne(monographId);
        verify(monographJPAService, times(1)).save(monographToUpdate);
        verify(monographPublicationRepository).setDateToAggregatedPublications(any(), any());
        verify(indexBulkUpdateService).setYearForAggregatedRecord(any(), any(), any());
        verify(applicationEventPublisher).publishEvent(any(MonographDateChanged.class));
    }

    @Test
    void shouldDeleteMonographAndIndexWhenApproved() {
        // Given
        var monographId = 1;
        var monographToDelete = new Monograph();
        monographToDelete.setId(monographId);
        monographToDelete.setApproveStatus(ApproveStatus.APPROVED);

        var monographIndex = new DocumentPublicationIndex();

        when(monographJPAService.findOne(monographId)).thenReturn(monographToDelete);
        when(documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(
            monographId)).thenReturn(Optional.of(monographIndex));

        // When
        monographService.deleteMonograph(monographId);

        // Then
        verify(monographJPAService, times(1)).findOne(monographId);
        verify(monographJPAService, times(1)).delete(monographId);
        verify(documentPublicationIndexRepository, times(1)).delete(monographIndex);
    }

    @Test
    void shouldDeleteMonographWhenNotApproved() {
        // Given
        var monographId = 1;
        var monographToDelete = new Monograph();
        monographToDelete.setId(monographId);
        monographToDelete.setApproveStatus(ApproveStatus.REQUESTED);

        when(monographJPAService.findOne(monographId)).thenReturn(monographToDelete);

        // When
        monographService.deleteMonograph(monographId);

        // Then
        verify(monographJPAService, times(1)).findOne(monographId);
        verify(monographJPAService, times(1)).delete(monographId);
        verify(documentPublicationIndexRepository, times(1)).delete(
            any(DocumentPublicationIndex.class));
    }

    @Test
    void shouldThrowNotFoundExceptionWhenMonographNotFound() {
        // Given
        var monographId = 1;

        when(monographJPAService.findOne(monographId)).thenThrow(NotFoundException.class);

        // When
        assertThrows(NotFoundException.class, () -> monographService.deleteMonograph(monographId));

        // Then
        verify(monographJPAService, times(1)).findOne(monographId);
        verify(monographJPAService, times(0)).delete(anyInt());
        verify(documentPublicationIndexRepository, times(0)).delete(
            any(DocumentPublicationIndex.class));
    }

    @Test
    public void shouldReindexMonographs() {
        // Given
        var monograph1 = new Monograph();
        var monograph2 = new Monograph();
        var monograph3 = new Monograph();
        var monographs = Arrays.asList(monograph1, monograph2, monograph3);
        var page1 =
            new PageImpl<>(monographs.subList(0, 2), PageRequest.of(0, 10), monographs.size());
        var page2 =
            new PageImpl<>(monographs.subList(2, 3), PageRequest.of(1, 10), monographs.size());

        when(monographJPAService.findAll(any(PageRequest.class))).thenReturn(page1, page2);

        // When
        monographService.reindexMonographs(ReindexResumeState.fresh());

        // Then
        verify(monographJPAService, atLeastOnce()).findAll(any(PageRequest.class));
        verify(documentPublicationIndexRepository, atLeastOnce()).save(
            any(DocumentPublicationIndex.class));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    public void shouldFindMonographsWhenSearchingWithSimpleQuery(boolean onlyBooks) {
        // given
        var tokens = Arrays.asList("ključna", "ријеч", "keyword");

        when(searchService.runQuery(any(), any(), any(), any())).thenReturn(
            new PageImpl<>(
                List.of(new DocumentPublicationIndex(), new DocumentPublicationIndex())));

        // when
        var result =
            monographService.searchMonographs(new ArrayList<>(tokens), onlyBooks);

        // then
        assertEquals(result.getTotalElements(), 2L);
    }

    @Test
    void shouldForceDeleteMonograph() {
        // Given
        var monographId = 1;

        when(documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(
            monographId))
            .thenReturn(Optional.empty());

        // When
        monographService.forceDeleteMonograph(monographId);

        // Then
        verify(monographRepository).deleteAllPublicationsInMonograph(monographId);
        verify(monographJPAService).delete(monographId);
        verify(documentPublicationIndexRepository).deleteByMonographId(monographId);
        verify(documentPublicationIndexRepository, never()).delete(any());
    }

    @Test
    void shouldReturnTrueWhenEISBNExists() {
        // given
        var identifier = "1234-5678";
        var publicationSeriesId = 1;
        when(monographRepository.existsByeISBN(identifier, publicationSeriesId)).thenReturn(
            true);
        when(monographRepository.existsByPrintISBN(identifier, publicationSeriesId)).thenReturn(
            false);

        // when
        var result = monographService.isIdentifierInUse(identifier, publicationSeriesId);

        // then
        assertTrue(result);
        verify(monographRepository, atMostOnce()).existsByeISBN(identifier,
            publicationSeriesId);
        verify(monographRepository, atMostOnce()).existsByPrintISBN(identifier,
            publicationSeriesId);
    }

    @Test
    void shouldReturnTrueWhenPrintISBNExists() {
        // given
        var identifier = "1234-5678";
        var publicationSeriesId = 1;
        when(monographRepository.existsByeISBN(identifier, publicationSeriesId)).thenReturn(
            false);
        when(monographRepository.existsByPrintISBN(identifier, publicationSeriesId)).thenReturn(
            true);

        // when
        var result = monographService.isIdentifierInUse(identifier, publicationSeriesId);

        // then
        assertTrue(result);
        verify(monographRepository).existsByeISBN(identifier, publicationSeriesId);
        verify(monographRepository).existsByPrintISBN(identifier, publicationSeriesId);
    }

    @Test
    void shouldReturnTrueWhenBothISBNsExist() {
        // given
        var identifier = "1234-5678";
        var publicationSeriesId = 1;
        when(monographRepository.existsByeISBN(identifier, publicationSeriesId)).thenReturn(
            true);
        when(monographRepository.existsByPrintISBN(identifier, publicationSeriesId)).thenReturn(
            true);

        // when
        var result = monographService.isIdentifierInUse(identifier, publicationSeriesId);

        // then
        assertTrue(result);
        verify(monographRepository, atMostOnce()).existsByeISBN(identifier,
            publicationSeriesId);
        verify(monographRepository, atMostOnce()).existsByPrintISBN(identifier,
            publicationSeriesId);
    }

    @Test
    void shouldReturnFalseWhenNeitherISBNExists() {
        // given
        var identifier = "1234-5678";
        var publicationSeriesId = 1;
        when(monographRepository.existsByeISBN(identifier, publicationSeriesId)).thenReturn(
            false);
        when(monographRepository.existsByPrintISBN(identifier, publicationSeriesId)).thenReturn(
            false);

        // when
        var result = monographService.isIdentifierInUse(identifier, publicationSeriesId);

        // then
        assertFalse(result);
        verify(monographRepository).existsByeISBN(identifier, publicationSeriesId);
        verify(monographRepository).existsByPrintISBN(identifier, publicationSeriesId);
    }

    @Test
    void shouldReturnRawMonograph() {
        // Given
        var entityId = 123;
        var expected = new Monograph();
        expected.setId(entityId);
        when(monographRepository.findRaw(entityId)).thenReturn(Optional.of(expected));

        // When
        var actual = monographService.findRaw(entityId);

        // Then
        assertEquals(expected, actual);
        verify(monographRepository).findRaw(entityId);
    }

    @Test
    void shouldThrowsNotFoundExceptionWhenMonographDoesNotExist() {
        // Given
        var entityId = 123;
        when(monographRepository.findRaw(entityId)).thenReturn(Optional.empty());

        // When & Then
        var exception = assertThrows(NotFoundException.class,
            () -> monographService.findRaw(entityId));

        assertEquals("Monograph with given ID does not exist.", exception.getMessage());
        verify(monographRepository).findRaw(entityId);
    }

    @Test
    void shouldReturnNullWhenBothIsbnsAreBlank() {
        // Given
        var eIsbn = "";
        String printIsbn = null;

        // When
        var result = monographService.findMonographByIsbn(eIsbn, printIsbn);

        // Then
        assertNull(result);
    }

    @Test
    void shouldCallRepositoryWithPrintIsbnWhenEIsbnIsBlank() {
        // Given
        var eIsbn = " ";
        var printIsbn = "1234567890";
        var expected = new Monograph();
        when(monographRepository.findByISBN(printIsbn, printIsbn))
            .thenReturn(Collections.singletonList(expected));

        // When
        var result = monographService.findMonographByIsbn(eIsbn, printIsbn);

        // Then
        assertEquals(expected, result);
        verify(monographRepository).findByISBN(printIsbn, printIsbn);
    }

    @Test
    void shouldCallRepositoryWithEIsbnWhenPrintIsbnIsBlank() {
        // Given
        var eIsbn = "0987654321";
        String printIsbn = null;
        var expected = new Monograph();
        when(monographRepository.findByISBN(eIsbn, eIsbn))
            .thenReturn(Collections.singletonList(expected));

        // When
        var result = monographService.findMonographByIsbn(eIsbn, printIsbn);

        // Then
        assertEquals(expected, result);
        verify(monographRepository).findByISBN(eIsbn, eIsbn);
    }

    @Test
    void shouldReturnNullWhenRepositoryReturnsEmpty() {
        // Given
        var eIsbn = "1111";
        var printIsbn = "2222";
        when(monographRepository.findByISBN(eIsbn, printIsbn))
            .thenReturn(Collections.emptyList());

        // When
        var result = monographService.findMonographByIsbn(eIsbn, printIsbn);

        // Then
        assertNull(result);
    }

    @Test
    void shouldAddOldIdAndSaveMonograph() {
        // Given
        var id = 1;
        var oldId = 99;
        var monograph = spy(new Monograph());
        when(documentLookupService.fastDocumentLookup(id)).thenReturn(monograph);

        // When
        monographService.addOldId(id, oldId);

        // Then
        assertTrue(monograph.getOldIds().contains(oldId));
        verify(documentRepository).save(monograph);
    }

    @Test
    void shouldReturnTrueIfEIsbnExists() {
        // Given
        var identifier = "12345";
        var monographId = 1;
        doReturn(true).when(monographRepository).existsByeISBN(identifier, monographId);

        // When
        var result = monographService.isIdentifierInUse(identifier, monographId);

        // Then
        assertTrue(result);
        verify(monographRepository).existsByeISBN(identifier, monographId);
        verify(monographRepository, never()).existsByPrintISBN(any(), any());
    }

    @Test
    void shouldReturnTrueIfPrintIsbnExists() {
        // Given
        var identifier = "67890";
        var monographId = 2;
        doReturn(false).when(monographRepository).existsByeISBN(identifier, monographId);
        doReturn(true).when(monographRepository).existsByPrintISBN(identifier, monographId);

        // When
        var result = monographService.isIdentifierInUse(identifier, monographId);

        // Then
        assertTrue(result);
        verify(monographRepository).existsByeISBN(identifier, monographId);
        verify(monographRepository).existsByPrintISBN(identifier, monographId);
    }

    @Test
    void shouldReturnTrueIfSuperMethodReturnsTrue() {
        // Given
        var identifier = "abcde";
        var monographId = 3;
        doReturn(false).when(monographRepository).existsByeISBN(identifier, monographId);
        doReturn(false).when(monographRepository).existsByPrintISBN(identifier, monographId);
        doReturn(false).when(documentRepository).existsByDoi(identifier, monographId);
        doReturn(false).when(documentRepository).existsByScopusId(identifier, monographId);
        doReturn(true).when(documentRepository).existsByOpenAlexId(identifier, monographId);
        doReturn(false).when(documentRepository).existsByWebOfScienceId(identifier, monographId);

        // When
        var result = monographService.isIdentifierInUse(identifier, monographId);

        // Then
        assertTrue(result);
        verify(monographRepository).existsByeISBN(identifier, monographId);
        verify(monographRepository).existsByPrintISBN(identifier, monographId);
    }

    @Test
    void shouldReturnFalseIfNoIdentifierExists() {
        // Given
        var identifier = "xyz";
        var monographId = 4;
        doReturn(false).when(monographRepository).existsByeISBN(identifier, monographId);
        doReturn(false).when(monographRepository).existsByPrintISBN(identifier, monographId);

        // When
        var result = monographService.isIdentifierInUse(identifier, monographId);

        // Then
        assertFalse(result);
    }

    @Test
    void shouldThrowNotFoundWhenMonographDoesNotExist() {
        // Given
        var oldId = 123;
        when(monographRepository.findMonographByOldIdsContains(oldId)).thenReturn(Optional.empty());

        // When / Then
        assertThrows(NotFoundException.class, () -> monographService.readMonographByOldId(oldId));
        verify(monographRepository).findMonographByOldIdsContains(oldId);
    }

    @Test
    void shouldThrowNotFoundWhenMonographIsNotApproved() {
        // Given
        var oldId = 456;
        var monograph = new Monograph();
        monograph.setApproveStatus(ApproveStatus.REQUESTED);
        when(monographRepository.findMonographByOldIdsContains(oldId)).thenReturn(
            Optional.of(monograph));

        // When / Then
        assertThrows(NotFoundException.class, () -> monographService.readMonographByOldId(oldId));
        verify(monographRepository).findMonographByOldIdsContains(oldId);
    }

    @Test
    void shouldReturnDtoWhenMonographIsApproved() {
        // Given
        var oldId = 789;
        var monograph = new Monograph();
        monograph.setApproveStatus(ApproveStatus.APPROVED);

        when(monographRepository.findMonographByOldIdsContains(oldId)).thenReturn(
            Optional.of(monograph));

        // When
        var result = monographService.readMonographByOldId(oldId);

        // Then
        assertNotNull(result);
        verify(monographRepository).findMonographByOldIdsContains(oldId);
    }
}
