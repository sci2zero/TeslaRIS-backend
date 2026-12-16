package rs.teslaris.core.unit;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import rs.teslaris.core.applicationevent.AllResearcherPointsReindexingEvent;
import rs.teslaris.core.applicationevent.HarvestExternalIndicatorsEvent;
import rs.teslaris.core.indexmodel.EntityType;
import rs.teslaris.core.service.impl.commontypes.ReindexServiceImpl;
import rs.teslaris.core.service.interfaces.document.BookSeriesService;
import rs.teslaris.core.service.interfaces.document.ConferenceService;
import rs.teslaris.core.service.interfaces.document.CourseService;
import rs.teslaris.core.service.interfaces.document.DocumentFileService;
import rs.teslaris.core.service.interfaces.document.DocumentPublicationService;
import rs.teslaris.core.service.interfaces.document.EventService;
import rs.teslaris.core.service.interfaces.document.ExhibitionService;
import rs.teslaris.core.service.interfaces.document.GeneticMaterialService;
import rs.teslaris.core.service.interfaces.document.IntangibleProductService;
import rs.teslaris.core.service.interfaces.document.IntellectualPropertyService;
import rs.teslaris.core.service.interfaces.document.JournalPublicationService;
import rs.teslaris.core.service.interfaces.document.JournalService;
import rs.teslaris.core.service.interfaces.document.MaterialProductService;
import rs.teslaris.core.service.interfaces.document.MonographPublicationService;
import rs.teslaris.core.service.interfaces.document.MonographService;
import rs.teslaris.core.service.interfaces.document.OtherEventService;
import rs.teslaris.core.service.interfaces.document.PerformanceRelatedOutputService;
import rs.teslaris.core.service.interfaces.document.ProceedingsPublicationService;
import rs.teslaris.core.service.interfaces.document.ProceedingsService;
import rs.teslaris.core.service.interfaces.document.PublisherService;
import rs.teslaris.core.service.interfaces.document.ThesisService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.person.PersonService;
import rs.teslaris.core.service.interfaces.user.UserService;
import rs.teslaris.core.util.functional.Pair;
import rs.teslaris.core.util.reindex.ReindexResumeSupport;

@SpringBootTest
public class ReindexServiceTest {

    @Mock
    private UserService userService;

    @Mock
    private PublisherService publisherService;

    @Mock
    private PersonService personService;

    @Mock
    private OrganisationUnitService organisationUnitService;

    @Mock
    private JournalService journalService;

    @Mock
    private BookSeriesService bookSeriesService;

    @Mock
    private ConferenceService conferenceService;

    @Mock
    private DocumentPublicationService documentPublicationService;

    @Mock
    private DocumentFileService documentFileService;

    @Mock
    private JournalPublicationService journalPublicationService;

    @Mock
    private ProceedingsService proceedingsService;

    @Mock
    private ProceedingsPublicationService proceedingsPublicationService;

    @Mock
    private IntellectualPropertyService intellectualPropertyService;

    @Mock
    private IntangibleProductService intangibleProductService;

    @Mock
    private MonographService monographService;

    @Mock
    private MonographPublicationService monographPublicationService;

    @Mock
    private ThesisService thesisService;

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    @Mock
    private MaterialProductService materialProductService;

    @Mock
    private GeneticMaterialService geneticMaterialService;

    @Mock
    private ExhibitionService exhibitionService;

    @Mock
    private CourseService courseService;

    @Mock
    private OtherEventService otherEventService;

    @Mock
    private EventService eventService;

    @Mock
    private PerformanceRelatedOutputService performanceRelatedOutputService;

    @Spy
    private ReindexResumeSupport reindexResumeSupport = new ReindexResumeSupport(null);

    @InjectMocks
    private ReindexServiceImpl reindexService;


    static Stream<Pair<EntityType, Boolean>> indexTypeProvider() {
        return Stream.of(
            new Pair<>(EntityType.USER_ACCOUNT, false),
            new Pair<>(EntityType.JOURNAL, false),
            new Pair<>(EntityType.PUBLISHER, false),
            new Pair<>(EntityType.PERSON, false),
            new Pair<>(EntityType.ORGANISATION_UNIT, false),
            new Pair<>(EntityType.BOOK_SERIES, false),
            new Pair<>(EntityType.EVENT, false),
            new Pair<>(EntityType.PUBLICATION, false),
            new Pair<>(EntityType.DOCUMENT_FILE, false),
            new Pair<>(EntityType.USER_ACCOUNT, true),
            new Pair<>(EntityType.JOURNAL, true),
            new Pair<>(EntityType.PUBLISHER, true),
            new Pair<>(EntityType.PERSON, true),
            new Pair<>(EntityType.ORGANISATION_UNIT, true),
            new Pair<>(EntityType.BOOK_SERIES, true),
            new Pair<>(EntityType.EVENT, true),
            new Pair<>(EntityType.PUBLICATION, true),
            new Pair<>(EntityType.DOCUMENT_FILE, true)
        );
    }

    @ParameterizedTest
    @MethodSource("indexTypeProvider")
    void testReindexDatabase(Pair<EntityType, Boolean> indexType) {
        // Given
        var indexesToRepopulate = List.of(indexType.a);

        // Return completed futures for all mocked services
        when(userService.reindexUsers(any())).thenReturn(CompletableFuture.completedFuture(null));
        when(journalService.reindexJournals(any())).thenReturn(
            CompletableFuture.completedFuture(null));
        when(publisherService.reindexPublishers(any())).thenReturn(
            CompletableFuture.completedFuture(null));
        when(personService.reindexPersons(any())).thenReturn(
            CompletableFuture.completedFuture(null));
        when(organisationUnitService.reindexOrganisationUnits(any())).thenReturn(
            CompletableFuture.completedFuture(null));
        when(bookSeriesService.reindexBookSeries(any())).thenReturn(
            CompletableFuture.completedFuture(null));
        when(conferenceService.reindexConferences(any())).thenReturn(
            CompletableFuture.completedFuture(null));
        when(exhibitionService.reindexExhibitions(any())).thenReturn(
            CompletableFuture.completedFuture(null));
        when(courseService.reindexCourses(any())).thenReturn(
            CompletableFuture.completedFuture(null));
        when(otherEventService.reindexOtherEvents(any())).thenReturn(
            CompletableFuture.completedFuture(null));
        when(documentFileService.reindexDocumentFiles(any())).thenReturn(
            CompletableFuture.completedFuture(null));

        // When
        reindexService.reindexDatabase(indexesToRepopulate, indexType.b, null, false);

        // Then
        verify(userService,
            indexType.a.equals(EntityType.USER_ACCOUNT) ? times(1) : never()).reindexUsers(any());
        verify(publisherService,
            indexType.a.equals(EntityType.PUBLISHER) ? times(1) : never()).reindexPublishers(any());
        verify(personService,
            indexType.a.equals(EntityType.PERSON) ? times(1) : never()).reindexPersons(any());
        verify(organisationUnitService,
            indexType.a.equals(EntityType.ORGANISATION_UNIT) ? times(1) :
                never()).reindexOrganisationUnits(any());
        verify(journalService,
            indexType.a.equals(EntityType.JOURNAL) ? times(1) : never()).reindexJournals(any());
        verify(bookSeriesService,
            indexType.a.equals(EntityType.BOOK_SERIES) ? times(1) : never()).reindexBookSeries(
            any());
        verify(conferenceService,
            indexType.a.equals(EntityType.EVENT) ? times(1) : never()).reindexConferences(any());
        verify(exhibitionService,
            indexType.a.equals(EntityType.EVENT) ? times(1) : never()).reindexExhibitions(any());
        verify(courseService,
            indexType.a.equals(EntityType.EVENT) ? times(1) : never()).reindexCourses(any());
        verify(otherEventService,
            indexType.a.equals(EntityType.EVENT) ? times(1) : never()).reindexOtherEvents(any());
        verify(eventService,
            indexType.a.equals(EntityType.EVENT) ? times(1) : never()).deleteIndexes();
        verify(documentFileService,
            indexType.a.equals(EntityType.DOCUMENT_FILE) ? times(1) :
                never()).reindexDocumentFiles(any());

        if (indexType.a.equals(EntityType.PUBLICATION)) {
            verify(documentPublicationService).deleteIndexes();
            verify(journalPublicationService).reindexJournalPublications(any());
            verify(proceedingsPublicationService).reindexProceedingsPublications(any());
            verify(intellectualPropertyService).reindexIntellectualProperties(any());
            verify(intangibleProductService).reindexIntangibleProduct(any());
            verify(monographService).reindexMonographs(any());
            verify(monographPublicationService).reindexMonographPublications(any());
            verify(proceedingsService).reindexProceedings(any());
            verify(thesisService).reindexTheses(any());
            verify(geneticMaterialService).reindexGeneticMaterials(any());
            verify(materialProductService).reindexMaterialProducts(any());
            verify(performanceRelatedOutputService).reindexPerformanceRelatedOutputs(any());
            verify(applicationEventPublisher).publishEvent(
                any(AllResearcherPointsReindexingEvent.class));
        } else if (indexType.a.equals(EntityType.DOCUMENT_FILE)) {
            verify(documentFileService).deleteIndexes();
            verify(documentFileService).reindexDocumentFiles(any());
        } else if (indexType.a.equals(EntityType.PERSON)) {
            verify(applicationEventPublisher).publishEvent(
                any(AllResearcherPointsReindexingEvent.class));
        } else {
            verify(documentFileService, never()).deleteIndexes();
            verify(documentPublicationService, never()).deleteIndexes();
            verify(journalPublicationService, never()).reindexJournalPublications(any());
            verify(proceedingsPublicationService, never()).reindexProceedingsPublications(any());
            verify(intellectualPropertyService, never()).reindexIntellectualProperties(any());
            verify(intangibleProductService, never()).reindexIntangibleProduct(any());
            verify(monographService, never()).reindexMonographs(any());
            verify(monographPublicationService, never()).reindexMonographPublications(any());
            verify(proceedingsService, never()).reindexProceedings(any());
            verify(thesisService, never()).reindexTheses(any());
        }

        if (indexType.b) {
            applicationEventPublisher.publishEvent(any(HarvestExternalIndicatorsEvent.class));
        }
    }
}
