package rs.teslaris.core.service.impl.commontypes;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.applicationevent.AllResearcherPointsReindexingEvent;
import rs.teslaris.core.applicationevent.DataQualityAssessmentReindexEvent;
import rs.teslaris.core.applicationevent.HarvestExternalIndicatorsEvent;
import rs.teslaris.core.applicationevent.ProjectEventReindexingEvent;
import rs.teslaris.core.applicationevent.RegistryBookInfoReindexEvent;
import rs.teslaris.core.applicationevent.ResearchInfrastructureReindexingEvent;
import rs.teslaris.core.indexmodel.BookSeriesIndex;
import rs.teslaris.core.indexmodel.DocumentFileIndex;
import rs.teslaris.core.indexmodel.DocumentPublicationIndex;
import rs.teslaris.core.indexmodel.DocumentPublicationType;
import rs.teslaris.core.indexmodel.EntityType;
import rs.teslaris.core.indexmodel.EventIndex;
import rs.teslaris.core.indexmodel.JournalIndex;
import rs.teslaris.core.indexmodel.OrganisationUnitIndex;
import rs.teslaris.core.indexmodel.PersonIndex;
import rs.teslaris.core.indexmodel.PrizeIndex;
import rs.teslaris.core.indexmodel.PublisherIndex;
import rs.teslaris.core.indexmodel.UserAccountIndex;
import rs.teslaris.core.service.interfaces.commontypes.ReindexService;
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
import rs.teslaris.core.service.interfaces.person.PrizeService;
import rs.teslaris.core.service.interfaces.user.UserService;
import rs.teslaris.core.util.reindex.ReindexResumeState;
import rs.teslaris.core.util.reindex.ReindexResumeSupport;

@Service
@RequiredArgsConstructor
@Slf4j
@Traceable
public class ReindexServiceImpl implements ReindexService {

    private final UserService userService;

    private final PublisherService publisherService;

    private final PersonService personService;

    private final OrganisationUnitService organisationUnitService;

    private final JournalService journalService;

    private final BookSeriesService bookSeriesService;

    private final ConferenceService conferenceService;

    private final ExhibitionService exhibitionService;

    private final CourseService courseService;

    private final OtherEventService otherEventService;

    private final EventService eventService;

    private final DocumentPublicationService documentPublicationService;

    private final DocumentFileService documentFileService;

    private final JournalPublicationService journalPublicationService;

    private final ProceedingsPublicationService proceedingsPublicationService;

    private final ProceedingsService proceedingsService;

    private final IntellectualPropertyService intellectualPropertyService;

    private final IntangibleProductService intangibleProductService;

    private final MonographService monographService;

    private final MonographPublicationService monographPublicationService;

    private final ThesisService thesisService;

    private final MaterialProductService materialProductService;

    private final GeneticMaterialService geneticMaterialService;

    private final PerformanceRelatedOutputService performanceRelatedOutputService;

    private final ApplicationEventPublisher applicationEventPublisher;

    private final PrizeService prizeService;

    private final ReindexResumeSupport reindexResumeSupport;


    @Override
    public void reindexDatabase(List<EntityType> indexesToRepopulate,
                                Boolean reharvestCitationIndicators,
                                DocumentPublicationType concreteTypeToReindex,
                                boolean resume) {
        List<CompletableFuture<Void>> futures = new ArrayList<>();

        if (indexesToRepopulate.contains(EntityType.USER_ACCOUNT)) {
            futures.add(userService.reindexUsers(
                reindexResumeSupport.resolveState(resume, UserAccountIndex.class,
                    UserAccountIndex::getDatabaseId)));
        }

        if (indexesToRepopulate.contains(EntityType.JOURNAL)) {
            futures.add(journalService.reindexJournals(
                reindexResumeSupport.resolveState(resume, JournalIndex.class,
                    JournalIndex::getDatabaseId)));
        }

        if (indexesToRepopulate.contains(EntityType.PUBLISHER)) {
            futures.add(publisherService.reindexPublishers(
                reindexResumeSupport.resolveState(resume, PublisherIndex.class,
                    PublisherIndex::getDatabaseId)));
        }

        if (indexesToRepopulate.contains(EntityType.PERSON)) {
            futures.add(personService.reindexPersons(
                reindexResumeSupport.resolveState(resume, PersonIndex.class,
                    PersonIndex::getDatabaseId)));
        }

        if (indexesToRepopulate.contains(EntityType.ORGANISATION_UNIT)) {
            futures.add(organisationUnitService.reindexOrganisationUnits(
                reindexResumeSupport.resolveState(resume, OrganisationUnitIndex.class,
                    OrganisationUnitIndex::getDatabaseId)));
        }

        if (indexesToRepopulate.contains(EntityType.BOOK_SERIES)) {
            futures.add(bookSeriesService.reindexBookSeries(
                reindexResumeSupport.resolveState(resume, BookSeriesIndex.class,
                    BookSeriesIndex::getDatabaseId)));
        }

        if (indexesToRepopulate.contains(EntityType.EVENT)) {
            if (!resume) {
                eventService.deleteIndexes();
            }

            // All event types share one index and one ID sequence
            var eventResumeState = reindexResumeSupport.resolveState(resume, EventIndex.class,
                EventIndex::getDatabaseId);
            futures.add(conferenceService.reindexConferences(eventResumeState));
            futures.add(exhibitionService.reindexExhibitions(eventResumeState));
            futures.add(courseService.reindexCourses(eventResumeState));
            futures.add(otherEventService.reindexOtherEvents(eventResumeState));
        }

        if (indexesToRepopulate.contains(EntityType.DOCUMENT_FILE)) {
            futures.add(reindexDocumentFiles(
                reindexResumeSupport.resolveState(resume, DocumentFileIndex.class,
                    DocumentFileIndex::getDatabaseId)));
        }

        if (indexesToRepopulate.contains(EntityType.PUBLICATION)) {
            var publicationResumeState =
                reindexResumeSupport.resolveState(resume, DocumentPublicationIndex.class,
                    DocumentPublicationIndex::getDatabaseId);

            if (Objects.nonNull(concreteTypeToReindex)) {
                futures.add(reindexConcretePublicationType(concreteTypeToReindex,
                    publicationResumeState));
            } else {
                futures.add(reindexPublications(publicationResumeState));
            }
        }

        try {
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
            futures.clear();

            if (indexesToRepopulate.contains(EntityType.PRIZE)) {
                futures.add(prizeService.reindexPrizes(
                    reindexResumeSupport.resolveState(resume, PrizeIndex.class,
                        PrizeIndex::getDatabaseId)));
            }

            if (!futures.isEmpty()) {
                CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
            }

            if (indexesToRepopulate.contains(EntityType.PUBLICATION) ||
                indexesToRepopulate.contains(EntityType.PERSON) ||
                indexesToRepopulate.contains(EntityType.ASSESSMENT_POINTS)) {
                applicationEventPublisher.publishEvent(new AllResearcherPointsReindexingEvent());
            }

            if (reharvestCitationIndicators) {
                applicationEventPublisher.publishEvent(new HarvestExternalIndicatorsEvent());
            }

            applicationEventPublisher.publishEvent(
                new ProjectEventReindexingEvent(indexesToRepopulate, resume));

            applicationEventPublisher.publishEvent(
                new ResearchInfrastructureReindexingEvent(indexesToRepopulate));

            if (indexesToRepopulate.contains(EntityType.QUALITY_ASSESSMENT)) {
                applicationEventPublisher.publishEvent(new DataQualityAssessmentReindexEvent());
            }
        } catch (CompletionException e) {
            log.error("Error during parallel reindexing of core entities. Reason: ", e);
            throw e;
        }
    }

    @Async("reindexExecutor")
    public CompletableFuture<Void> reindexPublications(ReindexResumeState resumeState) {
        var failures = new ArrayList<String>();
        if (!resumeState.resume()) {
            safeReindex(documentPublicationService::deleteIndexes,
                "Error deleting document publication indexes", failures);
        }
        safeReindex(() -> thesisService.reindexTheses(resumeState), "Error reindexing theses",
            failures);
        safeReindex(() -> proceedingsService.reindexProceedings(resumeState),
            "Error reindexing proceedings", failures);
        safeReindex(() -> journalPublicationService.reindexJournalPublications(resumeState),
            "Error reindexing journal publications", failures);
        safeReindex(
            () -> proceedingsPublicationService.reindexProceedingsPublications(resumeState),
            "Error reindexing proceedings publications", failures);
        safeReindex(() -> intellectualPropertyService.reindexIntellectualProperties(resumeState),
            "Error reindexing intellectual property", failures);
        safeReindex(() -> intangibleProductService.reindexIntangibleProduct(resumeState),
            "Error reindexing intangible products", failures);
        safeReindex(() -> monographService.reindexMonographs(resumeState),
            "Error reindexing monographs", failures);
        safeReindex(() -> monographPublicationService.reindexMonographPublications(resumeState),
            "Error reindexing monograph publications", failures);
        safeReindex(() -> materialProductService.reindexMaterialProducts(resumeState),
            "Error reindexing material products", failures);
        safeReindex(() -> geneticMaterialService.reindexGeneticMaterials(resumeState),
            "Error reindexing genetic materials", failures);
        safeReindex(
            () -> performanceRelatedOutputService.reindexPerformanceRelatedOutputs(resumeState),
            "Error reindexing performance related outputs", failures);

        if (!failures.isEmpty()) {
            return CompletableFuture.failedFuture(
                new IllegalStateException(String.join("; ", failures)));
        }
        applicationEventPublisher.publishEvent(new RegistryBookInfoReindexEvent());

        return CompletableFuture.completedFuture(null);
    }

    private void safeReindex(Runnable reindexOperation, String errorMessage,
                             List<String> failures) {
        try {
            reindexOperation.run();
        } catch (Exception e) {
            log.error("Error during publication reindexing: {}", errorMessage, e);
            failures.add(errorMessage + ": " + e.getMessage());
        }
    }

    @Async("reindexExecutor")
    public CompletableFuture<Void> reindexConcretePublicationType(DocumentPublicationType type,
                                                                  ReindexResumeState resumeState) {
        if (!resumeState.resume()) {
            documentPublicationService.deleteIndexesByType(type);
        }

        switch (type) {
            case JOURNAL_PUBLICATION ->
                journalPublicationService.reindexJournalPublications(resumeState);
            case PROCEEDINGS -> proceedingsService.reindexProceedings(resumeState);
            case PROCEEDINGS_PUBLICATION ->
                proceedingsPublicationService.reindexProceedingsPublications(resumeState);
            case MONOGRAPH -> monographService.reindexMonographs(resumeState);
            case INTELLECTUAL_PROPERTY ->
                intellectualPropertyService.reindexIntellectualProperties(resumeState);
            case INTANGIBLE_PRODUCT ->
                intangibleProductService.reindexIntangibleProduct(resumeState);
            case MONOGRAPH_PUBLICATION ->
                monographPublicationService.reindexMonographPublications(resumeState);
            case MATERIAL_PRODUCT -> materialProductService.reindexMaterialProducts(resumeState);
            case GENETIC_MATERIAL -> geneticMaterialService.reindexGeneticMaterials(resumeState);
            case PERFORMANCE_RELATED_OUTPUT ->
                performanceRelatedOutputService.reindexPerformanceRelatedOutputs(resumeState);
            case THESIS -> {
                thesisService.reindexTheses(resumeState);
                applicationEventPublisher.publishEvent(new RegistryBookInfoReindexEvent());
            }
        }

        return CompletableFuture.completedFuture(null);
    }

    @Async("reindexExecutor")
    public CompletableFuture<Void> reindexDocumentFiles(ReindexResumeState resumeState) {
        if (!resumeState.resume()) {
            documentFileService.deleteIndexes();
        }
        documentFileService.reindexDocumentFiles(resumeState);

        return CompletableFuture.completedFuture(null);
    }
}
