package rs.teslaris.exporter.service.impl;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.BiFunction;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.export.ProjectExportSource;
import rs.teslaris.core.model.commontypes.ResearchArea;
import rs.teslaris.core.model.document.BookSeries;
import rs.teslaris.core.model.document.Conference;
import rs.teslaris.core.model.document.Course;
import rs.teslaris.core.model.document.Exhibition;
import rs.teslaris.core.model.document.GeneticMaterial;
import rs.teslaris.core.model.document.IntangibleProduct;
import rs.teslaris.core.model.document.IntellectualProperty;
import rs.teslaris.core.model.document.Journal;
import rs.teslaris.core.model.document.JournalPublication;
import rs.teslaris.core.model.document.MaterialProduct;
import rs.teslaris.core.model.document.Monograph;
import rs.teslaris.core.model.document.MonographPublication;
import rs.teslaris.core.model.document.OtherEvent;
import rs.teslaris.core.model.document.PerformanceRelatedOutput;
import rs.teslaris.core.model.document.Proceedings;
import rs.teslaris.core.model.document.ProceedingsPublication;
import rs.teslaris.core.model.document.Thesis;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.repository.commontypes.ResearchAreaRepository;
import rs.teslaris.core.repository.document.BookSeriesRepository;
import rs.teslaris.core.repository.document.ConferenceRepository;
import rs.teslaris.core.repository.document.CourseRepository;
import rs.teslaris.core.repository.document.DocumentRepository;
import rs.teslaris.core.repository.document.ExhibitionRepository;
import rs.teslaris.core.repository.document.GeneticMaterialRepository;
import rs.teslaris.core.repository.document.IntangibleProductRepository;
import rs.teslaris.core.repository.document.IntellectualPropertyRepository;
import rs.teslaris.core.repository.document.JournalPublicationRepository;
import rs.teslaris.core.repository.document.JournalRepository;
import rs.teslaris.core.repository.document.MaterialProductRepository;
import rs.teslaris.core.repository.document.MonographPublicationRepository;
import rs.teslaris.core.repository.document.MonographRepository;
import rs.teslaris.core.repository.document.OtherEventRepository;
import rs.teslaris.core.repository.document.PerformanceRelatedOutputRepository;
import rs.teslaris.core.repository.document.ProceedingsPublicationRepository;
import rs.teslaris.core.repository.document.ProceedingsRepository;
import rs.teslaris.core.repository.document.ThesisRepository;
import rs.teslaris.core.repository.institution.OrganisationUnitRepository;
import rs.teslaris.core.repository.person.PersonRepository;
import rs.teslaris.core.util.visibility.ClientVisibility;
import rs.teslaris.exporter.model.common.ExportDocument;
import rs.teslaris.exporter.model.common.ExportEvent;
import rs.teslaris.exporter.model.common.ExportFunding;
import rs.teslaris.exporter.model.common.ExportOrganisationUnit;
import rs.teslaris.exporter.model.common.ExportPerson;
import rs.teslaris.exporter.model.common.ExportProject;
import rs.teslaris.exporter.model.common.ExportPublicationType;
import rs.teslaris.exporter.model.common.ExportResearchArea;
import rs.teslaris.exporter.model.converter.ExportDocumentConverter;
import rs.teslaris.exporter.model.converter.ExportEventConverter;
import rs.teslaris.exporter.model.converter.ExportFundingConverter;
import rs.teslaris.exporter.model.converter.ExportOrganisationUnitConverter;
import rs.teslaris.exporter.model.converter.ExportPersonConverter;
import rs.teslaris.exporter.model.converter.ExportProjectConverter;
import rs.teslaris.exporter.model.converter.ExportPublicationSeriesConverter;
import rs.teslaris.exporter.model.converter.ExportResearchAreaConverter;
import rs.teslaris.exporter.service.interfaces.CommonExportService;
import rs.teslaris.exporter.util.ModifiedEntitySource;

@Service
@RequiredArgsConstructor
@Traceable
@Slf4j
public class CommonExportServiceImpl implements CommonExportService {

    private final CommonExportWorkerImpl commonExportWorker;

    private final OrganisationUnitRepository organisationUnitRepository;

    private final PersonRepository personRepository;

    private final DocumentRepository documentRepository;

    private final ConferenceRepository conferenceRepository;

    private final ExhibitionRepository exhibitionRepository;

    private final CourseRepository courseRepository;

    private final OtherEventRepository otherEventRepository;

    private final IntangibleProductRepository intangibleProductRepository;

    private final IntellectualPropertyRepository intellectualPropertyRepository;

    private final JournalRepository journalRepository;

    private final BookSeriesRepository bookSeriesRepository;

    private final JournalPublicationRepository journalPublicationRepository;

    private final MonographRepository monographRepository;

    private final ProceedingsRepository proceedingsRepository;

    private final ProceedingsPublicationRepository proceedingsPublicationRepository;

    private final MonographPublicationRepository monographPublicationRepository;

    private final ThesisRepository thesisRepository;

    private final GeneticMaterialRepository geneticMaterialRepository;

    private final PerformanceRelatedOutputRepository performanceRelatedOutputRepository;

    private final MaterialProductRepository materialProductRepository;

    private final ProjectExportSource projectExportSource;

    private final ResearchAreaRepository researchAreaRepository;

    private final ReentrantLock organisationUnitExportLock = new ReentrantLock();

    private final ReentrantLock personExportLock = new ReentrantLock();

    private final ReentrantLock eventExportLock = new ReentrantLock();

    private final ReentrantLock documentExportLock = new ReentrantLock();

    private final ReentrantLock projectExportLock = new ReentrantLock();

    private final ReentrantLock fundingExportLock = new ReentrantLock();

    private final ReentrantLock researchAreaExportLock = new ReentrantLock();

    @Value("${export-to-common.allowed}")
    private Boolean exportAllowed;


    @Override
    @Transactional(readOnly = true)
    public void exportOrganisationUnitsToCommonModel(boolean allTime) {
        if (!organisationUnitExportLock.tryLock()) {
            log.info("OU export already in progress, skipping this run.");
            return;
        }

        try {
            commonExportWorker.exportEntities(
                organisationUnitRepository::findAllModified,
                ExportOrganisationUnitConverter::toCommonExportModel,
                ExportOrganisationUnit.class,
                OrganisationUnit::getId,
                allTime,
                null,
                "ORGANISATION_UNIT"
            );
        } catch (Exception e) {
            log.error("Organisation Unit export set not completed due to an error.", e);
        } finally {
            organisationUnitExportLock.unlock();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public void exportPersonsToCommonModel(boolean allTime) {
        if (!personExportLock.tryLock()) {
            log.info("Person export already in progress, skipping this run.");
            return;
        }

        try {
            commonExportWorker.exportEntities(
                personRepository::findAllModified,
                ExportPersonConverter::toCommonExportModel,
                ExportPerson.class,
                Person::getId,
                allTime,
                null,
                "PERSON"
            );
        } catch (Exception e) {
            log.error("Person export set not completed due to an error.", e);
        } finally {
            personExportLock.unlock();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public void exportEventsToCommonModel(boolean allTime) {
        if (!eventExportLock.tryLock()) {
            log.info("Event export already in progress, skipping this run.");
            return;
        }

        try {
            commonExportWorker.exportEntities(
                conferenceRepository::findAllModified,
                ExportEventConverter::toCommonExportModel,
                ExportEvent.class,
                Conference::getId,
                allTime,
                null,
                "CONFERENCE"
            );

            commonExportWorker.exportEntities(
                exhibitionRepository::findAllModified,
                ExportEventConverter::toCommonExportModel,
                ExportEvent.class,
                Exhibition::getId,
                allTime,
                null,
                "EXHIBITION"
            );

            commonExportWorker.exportEntities(
                courseRepository::findAllModified,
                ExportEventConverter::toCommonExportModel,
                ExportEvent.class,
                Course::getId,
                allTime,
                null,
                "COURSE"
            );

            commonExportWorker.exportEntities(
                otherEventRepository::findAllModified,
                ExportEventConverter::toCommonExportModel,
                ExportEvent.class,
                OtherEvent::getId,
                allTime,
                null,
                "OTHER_EVENT"
            );
        } catch (Exception e) {
            log.error("Event export set not completed due to an error.", e);
        } finally {
            eventExportLock.unlock();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public void exportDocumentsToCommonModel(boolean allTime,
                                             List<ExportPublicationType> exportTypes) {
        if (!documentExportLock.tryLock()) {
            log.info("Document export already in progress, skipping this run.");
            return;
        }

        if (Objects.isNull(exportTypes) || exportTypes.isEmpty()) {
            exportTypes = Arrays.asList(ExportPublicationType.values());
        }

        try {
            List<CompletableFuture<Void>> futures = exportTypes.stream()
                .map(exportType -> createExportFuture(exportType, allTime))
                .filter(Objects::nonNull)
                .toList();

            if (!futures.isEmpty()) {
                CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
                log.info("Completed export for types: {}", exportTypes);
            } else {
                log.info("No valid export types specified, skipping export.");
            }

        } catch (Exception e) {
            log.error("Document export set not completed due to an error.", e);
        } finally {
            documentExportLock.unlock();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public void exportProjectsToCommonModel(boolean allTime) {
        if (!projectExportLock.tryLock()) {
            log.info("Project export already in progress, skipping this run.");
            return;
        }

        try {
            commonExportWorker.exportEntities(
                projectExportSource::findAllModifiedProjects,
                ExportProjectConverter::toCommonExportModel,
                ExportProject.class,
                ProjectExportSource.ProjectRecord::id,
                allTime,
                null,
                "PROJECT"
            );
            linkFundings();
        } catch (Exception e) {
            log.error("Project export set not completed due to an error.", e);
        } finally {
            projectExportLock.unlock();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public void exportFundingsToCommonModel(boolean allTime) {
        if (!fundingExportLock.tryLock()) {
            log.info("Funding export already in progress, skipping this run.");
            return;
        }

        try {
            commonExportWorker.exportEntities(
                projectExportSource::findAllModifiedFundings,
                ExportFundingConverter::toCommonExportModel,
                ExportFunding.class,
                ProjectExportSource.FundingRecord::id,
                allTime,
                null,
                "FUNDING"
            );
            linkFundings();
        } catch (Exception e) {
            log.error("Funding export set not completed due to an error.", e);
        } finally {
            fundingExportLock.unlock();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public void exportResearchAreasToCommonModel(boolean allTime) {
        if (!researchAreaExportLock.tryLock()) {
            log.info("Research area export already in progress, skipping this run.");
            return;
        }

        try {
            commonExportWorker.exportEntities(
                researchAreaRepository::findAllModified,
                ExportResearchAreaConverter::toCommonExportModel,
                ExportResearchArea.class,
                ResearchArea::getId,
                allTime,
                null,
                "RESEARCH_AREA"
            );
        } catch (Exception e) {
            log.error("Research area export set not completed due to an error.", e);
        } finally {
            researchAreaExportLock.unlock();
        }
    }

    private void linkFundings() {
        var linkedProjectCount = commonExportWorker.linkProjectFundings();

        if (linkedProjectCount > 0) {
            log.info("Linked grants to {} project export record(s).", linkedProjectCount);
        }
    }

    @Override
    public void deleteDocumentFromCommonModel(Integer documentId,
                                              ExportPublicationType exportType) {
        var deletedCount = commonExportWorker.markExportEntityDeleted(
            documentId, ExportDocument.class, exportType
        );

        if (deletedCount > 0) {
            log.info("Marked {} export record(s) of type {} for document with ID {} as deleted.",
                deletedCount, exportType, documentId);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public void deleteHiddenRecordFromCommonModel(String entityType, Integer entityId) {
        if (isReadableThesis(entityType, entityId)) {
            return;
        }

        var deletedCount = switch (entityType) {
            case "PERSON" ->
                commonExportWorker.markExportEntityDeleted(entityId, ExportPerson.class, null);
            case "ORGANISATION_UNIT" ->
                commonExportWorker.markExportEntityDeleted(entityId, ExportOrganisationUnit.class,
                    null);
            case "CONFERENCE", "EXHIBITION", "COURSE", "OTHER_EVENT" ->
                commonExportWorker.markExportEntityDeleted(entityId, ExportEvent.class, null);
            case "PROJECT" ->
                commonExportWorker.markExportEntityDeleted(entityId, ExportProject.class, null);
            case "FUNDING" ->
                commonExportWorker.markExportEntityDeleted(entityId, ExportFunding.class, null);
            default -> Arrays.stream(ExportPublicationType.values())
                .filter(type -> type.name().equals(entityType))
                .findFirst()
                .map(type -> commonExportWorker.markExportEntityDeleted(entityId,
                    ExportDocument.class, type))
                .orElse(0L);
        };

        if (deletedCount > 0) {
            log.info("Marked {} export record(s) of hidden {} with ID {} as deleted.",
                deletedCount, entityType, entityId);
        }
    }

    private boolean isReadableThesis(String entityType, Integer entityId) {
        return ExportPublicationType.THESIS.name().equals(entityType) &&
            thesisRepository.findById(entityId).filter(ClientVisibility::isReadable).isPresent();
    }

    @Override
    @Transactional
    public void refreshPersonContributions(Integer personId, boolean publiclyVisible) {
        var personIsTombstone =
            commonExportWorker.isExportEntityDeleted(personId, ExportPerson.class);

        if (personIsTombstone.isEmpty()) {
            return;
        }

        var exportIsCurrent = personIsTombstone.get() != publiclyVisible;
        if (exportIsCurrent) {
            return;
        }

        var documentCount = documentRepository.markContributionsOfPersonChanged(personId);
        var projectCount = projectExportSource.markProjectsOfPersonChanged(personId);

        if (documentCount > 0 || projectCount > 0) {
            log.info("Marked {} document(s) and {} project(s) of {} person with ID {} as " +
                    "changed.", documentCount, projectCount,
                publiclyVisible ? "public" : "hidden", personId);
        }
    }

    @Override
    @Transactional
    public void refreshOrganisationUnitReferences(Integer organisationUnitId,
                                                  boolean publiclyVisible) {
        var organisationUnitIsTombstone = commonExportWorker.isExportEntityDeleted(
            organisationUnitId, ExportOrganisationUnit.class);

        if (organisationUnitIsTombstone.isEmpty()) {
            return;
        }

        var exportIsCurrent = organisationUnitIsTombstone.get() != publiclyVisible;
        if (exportIsCurrent) {
            return;
        }

        var count = projectExportSource.markProjectsAndFundingsOfOrganisationUnitChanged(
            organisationUnitId);

        if (count > 0) {
            log.info("Marked {} funding(s) and project(s) of {} organisation unit with ID {} as " +
                "changed.", count, publiclyVisible ? "public" : "hidden", organisationUnitId);
        }
    }

    private CompletableFuture<Void> createExportFuture(ExportPublicationType exportType,
                                                       boolean allTime) {
        try {
            return switch (exportType) {
                case INTANGIBLE_PRODUCT -> exportEntitiesAsync(
                    intangibleProductRepository::findAllModified,
                    ExportDocumentConverter::toCommonExportModel,
                    ExportDocument.class,
                    IntangibleProduct::getId,
                    allTime,
                    ExportPublicationType.INTANGIBLE_PRODUCT
                );
                case INTELLECTUAL_PROPERTY -> exportEntitiesAsync(
                    intellectualPropertyRepository::findAllModified,
                    ExportDocumentConverter::toCommonExportModel,
                    ExportDocument.class,
                    IntellectualProperty::getId,
                    allTime,
                    ExportPublicationType.INTELLECTUAL_PROPERTY
                );
                case JOURNAL -> exportEntitiesAsync(
                    journalRepository::findAllModified,
                    ExportPublicationSeriesConverter::toCommonExportModel,
                    ExportDocument.class,
                    Journal::getId,
                    allTime,
                    ExportPublicationType.JOURNAL
                );
                case BOOK_SERIES -> exportEntitiesAsync(
                    bookSeriesRepository::findAllModified,
                    ExportPublicationSeriesConverter::toCommonExportModel,
                    ExportDocument.class,
                    BookSeries::getId,
                    allTime,
                    ExportPublicationType.BOOK_SERIES
                );
                case JOURNAL_PUBLICATION -> exportEntitiesAsync(
                    journalPublicationRepository::findAllModified,
                    ExportDocumentConverter::toCommonExportModel,
                    ExportDocument.class,
                    JournalPublication::getId,
                    allTime,
                    ExportPublicationType.JOURNAL_PUBLICATION
                );
                case PROCEEDINGS -> exportEntitiesAsync(
                    proceedingsRepository::findAllModified,
                    ExportDocumentConverter::toCommonExportModel,
                    ExportDocument.class,
                    Proceedings::getId,
                    allTime,
                    ExportPublicationType.PROCEEDINGS
                );
                case PROCEEDINGS_PUBLICATION -> exportEntitiesAsync(
                    proceedingsPublicationRepository::findAllModified,
                    ExportDocumentConverter::toCommonExportModel,
                    ExportDocument.class,
                    ProceedingsPublication::getId,
                    allTime,
                    ExportPublicationType.PROCEEDINGS_PUBLICATION
                );
                case MONOGRAPH -> exportEntitiesAsync(
                    monographRepository::findAllModified,
                    ExportDocumentConverter::toCommonExportModel,
                    ExportDocument.class,
                    Monograph::getId,
                    allTime,
                    ExportPublicationType.MONOGRAPH
                );
                case MONOGRAPH_PUBLICATION -> exportEntitiesAsync(
                    monographPublicationRepository::findAllModified,
                    ExportDocumentConverter::toCommonExportModel,
                    ExportDocument.class,
                    MonographPublication::getId,
                    allTime,
                    ExportPublicationType.MONOGRAPH_PUBLICATION
                );
                case THESIS -> exportEntitiesAsync(
                    thesisRepository::findAllModified,
                    ExportDocumentConverter::toCommonExportModel,
                    ExportDocument.class,
                    Thesis::getId,
                    allTime,
                    ExportPublicationType.THESIS
                );
                case MATERIAL_PRODUCT -> exportEntitiesAsync(
                    materialProductRepository::findAllModified,
                    ExportDocumentConverter::toCommonExportModel,
                    ExportDocument.class,
                    MaterialProduct::getId,
                    allTime,
                    ExportPublicationType.MATERIAL_PRODUCT
                );
                case GENETIC_MATERIAL -> exportEntitiesAsync(
                    geneticMaterialRepository::findAllModified,
                    ExportDocumentConverter::toCommonExportModel,
                    ExportDocument.class,
                    GeneticMaterial::getId,
                    allTime,
                    ExportPublicationType.GENETIC_MATERIAL
                );
                case PERFORMANCE_RELATED_OUTPUT -> exportEntitiesAsync(
                    performanceRelatedOutputRepository::findAllModified,
                    ExportDocumentConverter::toCommonExportModel,
                    ExportDocument.class,
                    PerformanceRelatedOutput::getId,
                    allTime,
                    ExportPublicationType.PERFORMANCE_RELATED_OUTPUT
                );
            };
        } catch (Exception e) {
            log.error("Failed to create export future for type: {}", exportType, e);
            return null;
        }
    }

    @Async("taskExecutor")
    public <T, E> CompletableFuture<Void> exportEntitiesAsync(
        ModifiedEntitySource<T> repositoryFunction,
        BiFunction<T, Boolean, E> converter,
        Class<E> exportClass,
        Function<T, Integer> idGetter,
        boolean allTime,
        ExportPublicationType exportPublicationType
    ) {
        try {
            commonExportWorker.exportEntities(repositoryFunction, converter, exportClass, idGetter,
                allTime, exportPublicationType, exportPublicationType.name());
        } catch (Exception e) {
            log.error("{} export set not completed in async thread due to an error. Reason: {}",
                exportClass.getName(), e.getMessage(), e);
        }

        return CompletableFuture.completedFuture(null);
    }

    @Scheduled(cron = "${export-to-common.schedule.documents}")
    protected void performScheduledDocumentExport() {
        if (!exportAllowed) {
            return;
        }

        exportDocumentsToCommonModel(false, Arrays.asList(ExportPublicationType.values()));
    }

    @Scheduled(cron = "${export-to-common.schedule.event}")
    protected void performScheduledEventExport() {
        if (!exportAllowed) {
            return;
        }

        exportEventsToCommonModel(false);
    }

    @Scheduled(cron = "${export-to-common.schedule.person}")
    protected void performScheduledPersonExport() {
        if (!exportAllowed) {
            return;
        }

        exportPersonsToCommonModel(false);
    }

    @Scheduled(cron = "${export-to-common.schedule.ou}")
    protected void performScheduledOrganisationUnitExport() {
        if (!exportAllowed) {
            return;
        }

        exportOrganisationUnitsToCommonModel(false);
    }

    @Scheduled(cron = "${export-to-common.schedule.project}")
    protected void performScheduledProjectExport() {
        if (!exportAllowed) {
            return;
        }

        exportProjectsToCommonModel(false);
    }

    @Scheduled(cron = "${export-to-common.schedule.funding}")
    protected void performScheduledFundingExport() {
        if (!exportAllowed) {
            return;
        }

        exportFundingsToCommonModel(false);
    }

    @Scheduled(cron = "${export-to-common.schedule.research-area}")
    protected void performScheduledResearchAreaExport() {
        if (!exportAllowed) {
            return;
        }

        exportResearchAreasToCommonModel(false);
    }
}
