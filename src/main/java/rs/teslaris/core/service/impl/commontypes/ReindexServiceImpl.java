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
import rs.teslaris.core.indexmodel.DocumentPublicationType;
import rs.teslaris.core.indexmodel.EntityType;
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


    @Override
    public void reindexDatabase(List<EntityType> indexesToRepopulate,
                                Boolean reharvestCitationIndicators,
                                DocumentPublicationType concreteTypeToReindex) {
        List<CompletableFuture<Void>> futures = new ArrayList<>();

        if (indexesToRepopulate.contains(EntityType.USER_ACCOUNT)) {
            futures.add(userService.reindexUsers());
        }

        if (indexesToRepopulate.contains(EntityType.JOURNAL)) {
            futures.add(journalService.reindexJournals());
        }

        if (indexesToRepopulate.contains(EntityType.PUBLISHER)) {
            futures.add(publisherService.reindexPublishers());
        }

        if (indexesToRepopulate.contains(EntityType.PERSON)) {
            futures.add(personService.reindexPersons());
        }

        if (indexesToRepopulate.contains(EntityType.ORGANISATION_UNIT)) {
            futures.add(organisationUnitService.reindexOrganisationUnits());
        }

        if (indexesToRepopulate.contains(EntityType.BOOK_SERIES)) {
            futures.add(bookSeriesService.reindexBookSeries());
        }

        if (indexesToRepopulate.contains(EntityType.EVENT)) {
            eventService.deleteIndexes();
            futures.add(conferenceService.reindexConferences());
            futures.add(exhibitionService.reindexExhibitions());
            futures.add(courseService.reindexCourses());
            futures.add(otherEventService.reindexOtherEvents());
        }

        if (indexesToRepopulate.contains(EntityType.DOCUMENT_FILE)) {
            futures.add(reindexDocumentFiles());
        }

        if (indexesToRepopulate.contains(EntityType.PUBLICATION)) {
            if (Objects.nonNull(concreteTypeToReindex)) {
                futures.add(reindexConcretePublicationType(concreteTypeToReindex));
            } else {
                futures.add(reindexPublications());
            }
        }

        try {
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
            futures.clear();

            if (indexesToRepopulate.contains(EntityType.PRIZE)) {
                futures.add(prizeService.reindexPrizes());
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
                new ProjectEventReindexingEvent(indexesToRepopulate));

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
    public CompletableFuture<Void> reindexPublications() {
        var failures = new ArrayList<String>();
        safeReindex(documentPublicationService::deleteIndexes,
            "Error deleting document publication indexes", failures);
        safeReindex(thesisService::reindexTheses, "Error reindexing theses", failures);
        safeReindex(proceedingsService::reindexProceedings, "Error reindexing proceedings",
            failures);
        safeReindex(journalPublicationService::reindexJournalPublications,
            "Error reindexing journal publications", failures);
        safeReindex(proceedingsPublicationService::reindexProceedingsPublications,
            "Error reindexing proceedings publications", failures);
        safeReindex(intellectualPropertyService::reindexIntellectualProperties,
            "Error reindexing intellectual property", failures);
        safeReindex(intangibleProductService::reindexIntangibleProduct,
            "Error reindexing intangible products", failures);
        safeReindex(monographService::reindexMonographs, "Error reindexing monographs", failures);
        safeReindex(monographPublicationService::reindexMonographPublications,
            "Error reindexing monograph publications", failures);
        safeReindex(materialProductService::reindexMaterialProducts,
            "Error reindexing material products", failures);
        safeReindex(geneticMaterialService::reindexGeneticMaterials,
            "Error reindexing genetic materials", failures);
        safeReindex(performanceRelatedOutputService::reindexPerformanceRelatedOutputs,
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
    public CompletableFuture<Void> reindexConcretePublicationType(DocumentPublicationType type) {
        documentPublicationService.deleteIndexesByType(type);

        switch (type) {
            case JOURNAL_PUBLICATION -> journalPublicationService.reindexJournalPublications();
            case PROCEEDINGS -> proceedingsService.reindexProceedings();
            case PROCEEDINGS_PUBLICATION ->
                proceedingsPublicationService.reindexProceedingsPublications();
            case MONOGRAPH -> monographService.reindexMonographs();
            case INTELLECTUAL_PROPERTY ->
                intellectualPropertyService.reindexIntellectualProperties();
            case INTANGIBLE_PRODUCT -> intangibleProductService.reindexIntangibleProduct();
            case MONOGRAPH_PUBLICATION ->
                monographPublicationService.reindexMonographPublications();
            case MATERIAL_PRODUCT -> materialProductService.reindexMaterialProducts();
            case GENETIC_MATERIAL -> geneticMaterialService.reindexGeneticMaterials();
            case PERFORMANCE_RELATED_OUTPUT ->
                performanceRelatedOutputService.reindexPerformanceRelatedOutputs();
            case THESIS -> {
                thesisService.reindexTheses();
                applicationEventPublisher.publishEvent(new RegistryBookInfoReindexEvent());
            }
        }

        return CompletableFuture.completedFuture(null);
    }

    @Async("reindexExecutor")
    public CompletableFuture<Void> reindexDocumentFiles() {
        documentFileService.deleteIndexes();
        documentFileService.reindexDocumentFiles();

        return CompletableFuture.completedFuture(null);
    }
}
