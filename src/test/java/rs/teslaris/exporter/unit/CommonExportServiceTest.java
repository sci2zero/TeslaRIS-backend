package rs.teslaris.exporter.unit;

import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import rs.teslaris.core.export.ProjectExportSource;
import rs.teslaris.core.model.document.Conference;
import rs.teslaris.core.model.document.Course;
import rs.teslaris.core.model.document.Exhibition;
import rs.teslaris.core.model.document.OtherEvent;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.person.Contact;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.model.person.PersonName;
import rs.teslaris.core.model.person.PersonalInfo;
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
import rs.teslaris.exporter.model.common.ExportDocument;
import rs.teslaris.exporter.model.common.ExportEvent;
import rs.teslaris.exporter.model.common.ExportFunding;
import rs.teslaris.exporter.model.common.ExportOrganisationUnit;
import rs.teslaris.exporter.model.common.ExportPerson;
import rs.teslaris.exporter.model.common.ExportProject;
import rs.teslaris.exporter.model.common.ExportPublicationType;
import rs.teslaris.exporter.model.common.ExportResearchArea;
import rs.teslaris.exporter.service.impl.CommonExportServiceImpl;
import rs.teslaris.exporter.service.impl.CommonExportWorkerImpl;

@SpringBootTest
public class CommonExportServiceTest {

    @Mock
    private MongoTemplate mongoTemplate;

    @Mock
    private OrganisationUnitRepository organisationUnitRepository;

    @Mock
    private PersonRepository personRepository;

    @Mock
    private ConferenceRepository conferenceRepository;

    @Mock
    private ExhibitionRepository exhibitionRepository;

    @Mock
    private CourseRepository courseRepository;

    @Mock
    private OtherEventRepository otherEventRepository;

    @Mock
    private IntangibleProductRepository intangibleProductRepository;

    @Mock
    private IntellectualPropertyRepository intellectualPropertyRepository;

    @Mock
    private JournalRepository journalRepository;

    @Mock
    private JournalPublicationRepository journalPublicationRepository;

    @Mock
    private MonographRepository monographRepository;

    @Mock
    private MonographPublicationRepository monographPublicationRepository;

    @Mock
    private ProceedingsRepository proceedingsRepository;

    @Mock
    private ProceedingsPublicationRepository proceedingsPublicationRepository;

    @Mock
    private ThesisRepository thesisRepository;

    @Mock
    private PerformanceRelatedOutputRepository performanceRelatedOutputRepository;

    @Mock
    private BookSeriesRepository bookSeriesRepository;

    @Mock
    private GeneticMaterialRepository geneticMaterialRepository;

    @Mock
    private MaterialProductRepository materialProductRepository;

    @Mock
    private ResearchAreaRepository researchAreaRepository;

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private ProjectExportSource projectExportSource;

    @Mock
    private CommonExportWorkerImpl commonExportWorker;

    @InjectMocks
    private CommonExportServiceImpl commonExportService;


    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void shouldExportOrganisationUnits(boolean allTime) {
        // Given
        var orgUnit = new OrganisationUnit();
        orgUnit.setId(1);

        var page = new PageImpl<>(List.of(orgUnit));
        when(organisationUnitRepository.findAllModified(any(PageRequest.class),
            anyBoolean(), any(), any()))
            .thenReturn(page);

        // When
        commonExportService.exportOrganisationUnitsToCommonModel(allTime);

        // Then
        verify(commonExportWorker, times(1)).exportEntities(
            any(), any(), eq(ExportOrganisationUnit.class), any(), eq(allTime), eq(null),
            eq("ORGANISATION_UNIT"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void shouldExportPersons(boolean allTime) {
        // Given
        var person = new Person();
        person.setId(1);
        person.setName(new PersonName());
        var personalInfo = new PersonalInfo();
        personalInfo.setProfessionalContact(new Contact());
        person.setPersonalInfo(personalInfo);

        var page = new PageImpl<>(List.of(person));
        when(personRepository.findAllModified(any(PageRequest.class), anyBoolean(), any(), any()))
            .thenReturn(page);
        doCallRealMethod().when(commonExportWorker).exportEntities(
            any(), any(), eq(ExportPerson.class), any(), eq(true), eq(null),
            eq("PERSON"));

        // When
        commonExportService.exportPersonsToCommonModel(allTime);

        // Then
        verify(commonExportWorker, times(1)).exportEntities(
            any(), any(), eq(ExportPerson.class), any(), eq(allTime), eq(null),
            eq("PERSON"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void shouldExportProjects(boolean allTime) {
        // When
        commonExportService.exportProjectsToCommonModel(allTime);

        // Then
        verify(commonExportWorker, times(1)).exportEntities(
            any(), any(), eq(ExportProject.class), any(), eq(allTime), eq(null),
            eq("PROJECT"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void shouldExportResearchAreas(boolean allTime) {
        // When
        commonExportService.exportResearchAreasToCommonModel(allTime);

        // Then
        verify(commonExportWorker, times(1)).exportEntities(
            any(), any(), eq(ExportResearchArea.class), any(), eq(allTime), eq(null),
            eq("RESEARCH_AREA"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void shouldExportFundings(boolean allTime) {
        // When
        commonExportService.exportFundingsToCommonModel(allTime);

        // Then
        verify(commonExportWorker, times(1)).exportEntities(
            any(), any(), eq(ExportFunding.class), any(), eq(allTime), eq(null),
            eq("FUNDING"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void shouldExportConferences(boolean allTime) {
        // Given
        var conference = new Conference();
        conference.setId(1);

        var exhibition = new Exhibition();
        exhibition.setId(2);

        var course = new Course();
        course.setId(3);

        var otherEvent = new OtherEvent();
        otherEvent.setId(4);

        var page1 = new PageImpl<>(List.of(conference));
        var page2 = new PageImpl<>(List.of(exhibition));
        var page3 = new PageImpl<>(List.of(course));
        var page4 = new PageImpl<>(List.of(otherEvent));

        when(conferenceRepository.findAllModified(any(PageRequest.class), anyBoolean(), any(),
            any()))
            .thenReturn(page1);
        when(exhibitionRepository.findAllModified(any(PageRequest.class), anyBoolean(), any(),
            any()))
            .thenReturn(page2);
        when(courseRepository.findAllModified(any(PageRequest.class), anyBoolean(), any(),
            any()))
            .thenReturn(page3);
        when(otherEventRepository.findAllModified(any(PageRequest.class), anyBoolean(), any(),
            any()))
            .thenReturn(page4);

        // When
        commonExportService.exportEventsToCommonModel(allTime);

        // Then
        verify(commonExportWorker, times(4)).exportEntities(
            any(), any(), eq(ExportEvent.class), any(), eq(allTime), any(), any());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    public void shouldExportDocumentsToCommonModel(boolean allTime) {
        // Given
        var emptyPage = new PageImpl<>(List.of(), PageRequest.of(0, 10), 0);

        when(intangibleProductRepository.findAllModified(any(Pageable.class),
            anyBoolean(), any(), any())).thenReturn(
            (Page) emptyPage);
        when(intellectualPropertyRepository.findAllModified(any(Pageable.class),
            anyBoolean(), any(), any())).thenReturn(
            (Page) emptyPage);
        when(journalRepository.findAllModified(
            any(Pageable.class), anyBoolean(), any(), any())).thenReturn((Page) emptyPage);
        when(journalPublicationRepository.findAllModified(
            any(Pageable.class), anyBoolean(), any(), any())).thenReturn((Page) emptyPage);
        when(proceedingsRepository.findAllModified(any(Pageable.class),
            anyBoolean(), any(), any())).thenReturn(
            (Page) emptyPage);
        when(proceedingsPublicationRepository.findAllModified(
            any(Pageable.class), anyBoolean(), any(), any())).thenReturn((Page) emptyPage);
        when(monographRepository.findAllModified(any(Pageable.class),
            anyBoolean(), any(), any())).thenReturn(
            (Page) emptyPage);
        when(monographPublicationRepository.findAllModified(
            any(Pageable.class), anyBoolean(), any(), any())).thenReturn((Page) emptyPage);
        when(thesisRepository.findAllModified(any(Pageable.class),
            anyBoolean(), any(), any())).thenReturn(
            (Page) emptyPage);
        when(performanceRelatedOutputRepository.findAllModified(any(Pageable.class),
            anyBoolean(), any(), any())).thenReturn(
            (Page) emptyPage);

        // When
        commonExportService.exportDocumentsToCommonModel(allTime, Collections.emptyList());

        // Then
        verify(commonExportWorker, times(13)).exportEntities(
            any(), any(), eq(ExportDocument.class), any(), eq(allTime), any(), any());
    }

    @ParameterizedTest
    @EnumSource(ExportPublicationType.class)
    public void shouldExportDocumentsToCommonModel(ExportPublicationType exportPublicationType) {
        // Given
        var emptyPage = new PageImpl<>(List.of(), PageRequest.of(0, 10), 0);

        when(intangibleProductRepository.findAllModified(any(Pageable.class),
            anyBoolean(), any(), any())).thenReturn(
            (Page) emptyPage);
        when(intellectualPropertyRepository.findAllModified(any(Pageable.class),
            anyBoolean(), any(), any())).thenReturn(
            (Page) emptyPage);
        when(journalRepository.findAllModified(
            any(Pageable.class), anyBoolean(), any(), any())).thenReturn((Page) emptyPage);
        when(journalPublicationRepository.findAllModified(
            any(Pageable.class), anyBoolean(), any(), any())).thenReturn((Page) emptyPage);
        when(proceedingsRepository.findAllModified(any(Pageable.class),
            anyBoolean(), any(), any())).thenReturn(
            (Page) emptyPage);
        when(proceedingsPublicationRepository.findAllModified(
            any(Pageable.class), anyBoolean(), any(), any())).thenReturn((Page) emptyPage);
        when(monographRepository.findAllModified(any(Pageable.class),
            anyBoolean(), any(), any())).thenReturn(
            (Page) emptyPage);
        when(monographPublicationRepository.findAllModified(
            any(Pageable.class), anyBoolean(), any(), any())).thenReturn((Page) emptyPage);
        when(thesisRepository.findAllModified(any(Pageable.class),
            anyBoolean(), any(), any())).thenReturn(
            (Page) emptyPage);
        when(geneticMaterialRepository.findAllModified(any(Pageable.class),
            anyBoolean(), any(), any())).thenReturn(
            (Page) emptyPage);
        when(materialProductRepository.findAllModified(any(Pageable.class),
            anyBoolean(), any(), any())).thenReturn(
            (Page) emptyPage);
        when(bookSeriesRepository.findAllModified(any(Pageable.class),
            anyBoolean(), any(), any())).thenReturn(
            (Page) emptyPage);
        when(performanceRelatedOutputRepository.findAllModified(any(Pageable.class),
            anyBoolean(), any(), any())).thenReturn(
            (Page) emptyPage);

        // When
        commonExportService.exportDocumentsToCommonModel(true, List.of(exportPublicationType));

        // Then
        verify(commonExportWorker, times(1)).exportEntities(
            any(), any(), eq(ExportDocument.class), any(), eq(true), eq(exportPublicationType),
            eq(exportPublicationType.name()));
    }

    @ParameterizedTest
    @CsvSource({
        "PERSON, PERSON",
        "ORGANISATION_UNIT, ORGANISATION_UNIT",
        "CONFERENCE, EVENT",
        "OTHER_EVENT, EVENT",
        "PROJECT, PROJECT",
        "FUNDING, FUNDING"
    })
    void shouldMarkHiddenNonDocumentRecordAsDeletedInCommonModel(String entityType,
                                                                 String exportKind) {
        // Given
        var exportClass = switch (exportKind) {
            case "PERSON" -> ExportPerson.class;
            case "ORGANISATION_UNIT" -> ExportOrganisationUnit.class;
            case "EVENT" -> ExportEvent.class;
            case "PROJECT" -> ExportProject.class;
            default -> ExportFunding.class;
        };

        // When
        commonExportService.deleteHiddenRecordFromCommonModel(entityType, 5);

        // Then
        verify(commonExportWorker).markExportEntityDeleted(5, exportClass, null);
    }

    @ParameterizedTest
    @EnumSource(ExportPublicationType.class)
    void shouldMarkHiddenDocumentRecordAsDeletedInCommonModel(
        ExportPublicationType exportPublicationType) {
        // When
        commonExportService.deleteHiddenRecordFromCommonModel(exportPublicationType.name(), 5);

        // Then
        verify(commonExportWorker).markExportEntityDeleted(5, ExportDocument.class,
            exportPublicationType);
    }

    @Test
    void shouldIgnoreUnknownEntityTypeWhenHidingRecord() {
        // When
        commonExportService.deleteHiddenRecordFromCommonModel("PRIZE", 5);

        // Then
        verify(commonExportWorker, never()).markExportEntityDeleted(any(), any(), any());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void shouldRefreshContributionsWhenPersonVisibilityNoLongerMatchesExport(
        boolean publiclyVisible) {
        // Given
        when(commonExportWorker.isExportEntityDeleted(5, ExportPerson.class)).thenReturn(
            Optional.of(publiclyVisible));
        when(documentRepository.markContributionsOfPersonChanged(5)).thenReturn(3);
        when(projectExportSource.markProjectsOfPersonChanged(5)).thenReturn(1);

        // When
        commonExportService.refreshPersonContributions(5, publiclyVisible);

        // Then
        verify(documentRepository).markContributionsOfPersonChanged(5);
        verify(projectExportSource).markProjectsOfPersonChanged(5);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void shouldNotRefreshContributionsWhenExportAlreadyMatchesPersonVisibility(
        boolean publiclyVisible) {
        // Given
        when(commonExportWorker.isExportEntityDeleted(5, ExportPerson.class)).thenReturn(
            Optional.of(!publiclyVisible));

        // When
        commonExportService.refreshPersonContributions(5, publiclyVisible);

        // Then
        verify(documentRepository, never()).markContributionsOfPersonChanged(any());
        verify(projectExportSource, never()).markProjectsOfPersonChanged(any());
    }

    @Test
    void shouldNotRefreshContributionsWhenPersonWasNeverExported() {
        // Given
        when(commonExportWorker.isExportEntityDeleted(5, ExportPerson.class)).thenReturn(
            Optional.empty());

        // When
        commonExportService.refreshPersonContributions(5, true);

        // Then
        verify(documentRepository, never()).markContributionsOfPersonChanged(any());
        verify(projectExportSource, never()).markProjectsOfPersonChanged(any());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void shouldRefreshReferencesWhenOrganisationUnitVisibilityNoLongerMatchesExport(
        boolean publiclyVisible) {
        // Given
        when(commonExportWorker.isExportEntityDeleted(9, ExportOrganisationUnit.class))
            .thenReturn(Optional.of(publiclyVisible));
        when(projectExportSource.markProjectsAndFundingsOfOrganisationUnitChanged(9))
            .thenReturn(4);

        // When
        commonExportService.refreshOrganisationUnitReferences(9, publiclyVisible);

        // Then
        verify(projectExportSource).markProjectsAndFundingsOfOrganisationUnitChanged(9);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void shouldNotRefreshReferencesWhenExportAlreadyMatchesOrganisationUnitVisibility(
        boolean publiclyVisible) {
        // Given
        when(commonExportWorker.isExportEntityDeleted(9, ExportOrganisationUnit.class))
            .thenReturn(Optional.of(!publiclyVisible));

        // When
        commonExportService.refreshOrganisationUnitReferences(9, publiclyVisible);

        // Then
        verify(projectExportSource, never()).markProjectsAndFundingsOfOrganisationUnitChanged(
            any());
    }

    @Test
    void shouldNotRefreshReferencesWhenOrganisationUnitWasNeverExported() {
        // Given
        when(commonExportWorker.isExportEntityDeleted(9, ExportOrganisationUnit.class))
            .thenReturn(Optional.empty());

        // When
        commonExportService.refreshOrganisationUnitReferences(9, false);

        // Then
        verify(projectExportSource, never()).markProjectsAndFundingsOfOrganisationUnitChanged(
            any());
    }

    @Test
    void shouldMarkUnarchivedThesisAsDeletedInCommonModel() {
        // When
        commonExportService.deleteDocumentFromCommonModel(7, ExportPublicationType.THESIS);

        // Then
        verify(commonExportWorker).markExportEntityDeleted(7, ExportDocument.class,
            ExportPublicationType.THESIS);
        verify(commonExportWorker, never()).deleteExportEntity(any(), any(), any());
    }
}
