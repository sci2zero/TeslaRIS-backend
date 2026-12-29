package rs.teslaris.project.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.anyInt;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import rs.teslaris.core.applicationevent.FundingReindexRequestEvent;
import rs.teslaris.core.applicationevent.RevisionCreateEvent;
import rs.teslaris.core.applicationevent.RevisionType;
import rs.teslaris.core.dto.commontypes.CrisContextInformationDTO;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.commontypes.MonetaryAmountDTO;
import rs.teslaris.core.dto.project.OrganisationUnitProjectContributionDTO;
import rs.teslaris.core.dto.project.PersonProjectContributionDTO;
import rs.teslaris.core.dto.project.ProjectDTO;
import rs.teslaris.core.dto.project.ProjectParticipationPeriodDTO;
import rs.teslaris.core.dto.project.ProjectsRelationDTO;
import rs.teslaris.core.indexmodel.EntityType;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.commontypes.ResearchArea;
import rs.teslaris.core.model.document.License;
import rs.teslaris.core.model.project.OrganisationUnitProjectContributionType;
import rs.teslaris.core.model.project.PersonProjectContributionType;
import rs.teslaris.core.model.project.PersonProjectInvestigationRole;
import rs.teslaris.core.model.project.ProjectCollaborationType;
import rs.teslaris.core.model.project.ProjectResearchType;
import rs.teslaris.core.model.project.ProjectStatus;
import rs.teslaris.core.model.project.ProjectsRelationType;
import rs.teslaris.core.repository.person.InvolvementRepository;
import rs.teslaris.core.service.interfaces.commontypes.CrisContextInformationService;
import rs.teslaris.core.service.interfaces.commontypes.CurrencyService;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.commontypes.ResearchAreaService;
import rs.teslaris.core.service.interfaces.commontypes.SearchService;
import rs.teslaris.core.dto.institution.OrganisationUnitAssociationConfigurationDTO;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitAssociationConfigurationService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.project.OrganisationUnitCollaborationLookup;
import rs.teslaris.core.service.interfaces.project.ProjectActivityLookup;
import rs.teslaris.core.service.interfaces.project.ProjectCollaborationLookup;
import rs.teslaris.core.util.exceptionhandling.exception.DateRangeException;
import rs.teslaris.core.util.institution.OrganisationUnitAssociationCalculator.OrganisationUnitAssociation;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.core.util.migration.MigrationContext;
import rs.teslaris.core.util.restoration.RestorationContext;
import rs.teslaris.project.indexmodel.project.ProjectIndex;
import rs.teslaris.project.indexrepository.project.ProjectIndexRepository;
import rs.teslaris.project.model.project.OrganisationUnitProjectContribution;
import rs.teslaris.project.model.project.PersonProjectContribution;
import rs.teslaris.project.model.project.Project;
import rs.teslaris.project.model.project.ProjectsRelation;
import rs.teslaris.project.repository.funding.FundingPartRepository;
import rs.teslaris.project.repository.project.ProjectRepository;
import rs.teslaris.project.repository.project.ProjectResearchInfrastructureRepository;
import rs.teslaris.project.service.impl.project.ProjectServiceImpl;
import rs.teslaris.project.service.interfaces.project.OrganisationUnitProjectContributionService;
import rs.teslaris.project.service.interfaces.project.PersonProjectContributionService;
import rs.teslaris.project.service.interfaces.project.ProjectsRelationService;
import rs.teslaris.project.util.ProjectScopeCalculator;

@SpringBootTest
public class ProjectServiceTest {

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private MultilingualContentService multilingualContentService;

    @Mock
    private ResearchAreaService researchAreaService;

    @Mock
    private CurrencyService currencyService;

    @Mock
    private ProjectIndexRepository projectIndexRepository;

    @Mock
    private SearchService<ProjectIndex> searchService;

    @Mock
    private PersonProjectContributionService personProjectContributionService;

    @Mock
    private OrganisationUnitProjectContributionService organisationUnitProjectContributionService;

    @Mock
    private ProjectsRelationService projectsRelationService;

    @Mock
    private OrganisationUnitService organisationUnitService;

    @Mock
    private OrganisationUnitAssociationConfigurationService associationConfigurationService;

    @Mock
    private InvolvementRepository involvementRepository;

    @Mock
    private CrisContextInformationService crisContextInformationService;

    @Mock
    private ProjectScopeCalculator projectScopeCalculator;

    @Mock
    private ProjectActivityLookup projectActivityLookup;

    @Mock
    private ProjectResearchInfrastructureRepository projectResearchInfrastructureRepository;

    @Mock
    private FundingPartRepository fundingPartRepository;

    @Mock
    private ProjectCollaborationLookup projectCollaborationLookup;

    @Mock
    private OrganisationUnitCollaborationLookup organisationUnitCollaborationLookup;

    @InjectMocks
    private ProjectServiceImpl projectService;


    private static ProjectDTO baseProjectDTO() {
        var dto = new ProjectDTO();
        dto.setName(List.of());
        dto.setDescription(List.of());
        dto.setNameAbbreviation(List.of());
        dto.setKeywords(List.of());
        dto.setResearchAreasId(Set.of());
        dto.setStatus(ProjectStatus.ONGOING);
        dto.setCollaborationType(ProjectCollaborationType.NATIONAL);
        dto.setResearchType(ProjectResearchType.INNOVATION);
        dto.setDateFrom(FlexibleDateDTO.of(LocalDate.now()));
        dto.setDateTo(FlexibleDateDTO.of(LocalDate.now().plusYears(1)));
        return dto;
    }

    private static ProjectsRelationDTO relationDTO(Integer targetProjectId) {
        var dto = new ProjectsRelationDTO();
        dto.setRelationType(ProjectsRelationType.PART_OF);
        dto.setDateFrom(LocalDate.now());
        dto.setDateTo(LocalDate.now().plusYears(1));
        dto.setTargetProjectId(targetProjectId);
        return dto;
    }

    @BeforeEach
    public void setUp() {
        when(crisContextInformationService.readConfigurationForSystem()).thenReturn(
            new CrisContextInformationDTO(true, true, true, false,
                ".*", ".*", ".*", ".*", License.CC0, null,
                List.of(), List.of(), List.of(), List.of(), "", "", "", "", List.of(), false));
        when(projectScopeCalculator.association(any(Project.class))).thenReturn(
            new OrganisationUnitAssociation(Set.of(), Set.of(), Set.of(), Set.of()));
    }

    @Test
    public void shouldReturnEmptyPageWhenNoProjectsFound() {
        // given
        var tokens = List.of("test");
        var dateFrom = LocalDate.now().minusMonths(6);
        var dateTo = LocalDate.now();
        var onlyActive = false;
        var onlyWithoutContributions = false;
        var allowedStatuses = new ArrayList<ProjectStatus>();
        var pageable = PageRequest.of(0, 10);

        when(searchService.runQuery(any(Query.class), eq(pageable),
            eq(ProjectIndex.class), eq("project")))
            .thenReturn(Page.empty());

        // when
        var result = projectService.searchProjects(tokens, dateFrom, dateTo, onlyActive,
            onlyWithoutContributions, allowedStatuses, pageable);

        // then
        assertNotNull(result);
        assertTrue(result.isEmpty());
        verify(searchService).runQuery(any(Query.class), eq(pageable),
            eq(ProjectIndex.class), eq("project"));
    }

    @Test
    public void shouldReturnProjectsPageWhenResultsExist() {
        // given
        var tokens = List.of("test");
        var dateFrom = LocalDate.now().minusMonths(6);
        var dateTo = LocalDate.now();
        var onlyActive = false;
        var onlyWithoutContributions = false;
        var allowedStatuses = new ArrayList<ProjectStatus>();
        var pageable = PageRequest.of(0, 10);

        var projectIndex = new ProjectIndex();
        projectIndex.setDatabaseId(1);
        projectIndex.setNameSr("Test Project");
        projectIndex.setNameOther("Test Project");

        var expectedPage = new PageImpl<>(
            List.of(projectIndex), pageable, 1);

        when(searchService.runQuery(any(Query.class), eq(pageable),
            eq(ProjectIndex.class), eq("project")))
            .thenReturn(expectedPage);

        // when
        var result = projectService.searchProjects(tokens, dateFrom, dateTo, onlyActive,
            onlyWithoutContributions, allowedStatuses, pageable);

        // then
        assertNotNull(result);
        assertFalse(result.isEmpty());
        assertEquals(1, result.getTotalElements());
        assertEquals(1, result.getContent().getFirst().getDatabaseId());
        assertEquals("Test Project", result.getContent().getFirst().getNameSr());
        verify(searchService).runQuery(any(Query.class), eq(pageable),
            eq(ProjectIndex.class), eq("project"));
    }

    @Test
    public void shouldFindProjectsForPerson() {
        // given
        var personId = 7;
        var pageable = PageRequest.of(0, 10);

        var projectIndex = new ProjectIndex();
        projectIndex.setDatabaseId(1);
        projectIndex.setPersonIds(List.of(personId));

        when(searchService.runQuery(any(Query.class), eq(pageable),
            eq(ProjectIndex.class), eq("project")))
            .thenReturn(new PageImpl<>(List.of(projectIndex), pageable, 1));

        // when
        var result = projectService.findProjectsForPerson(personId, null, false, List.of(),
            pageable);

        // then
        assertEquals(1, result.getTotalElements());
        assertEquals(1, result.getContent().getFirst().getDatabaseId());
        verify(searchService).runQuery(any(Query.class), eq(pageable),
            eq(ProjectIndex.class), eq("project"));
    }

    @Test
    public void shouldFindProjectsForOrganisationUnitFromWholeSubHierarchy() {
        // given
        var organisationUnitId = 3;
        var pageable = PageRequest.of(0, 10);

        when(associationConfigurationService.readConfigurationForOrganisationUnit(
            organisationUnitId)).thenReturn(
            new OrganisationUnitAssociationConfigurationDTO(true, true, true, true, true, true));
        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(organisationUnitId))
            .thenReturn(List.of(organisationUnitId, 4));
        when(searchService.runQuery(any(Query.class), eq(pageable),
            eq(ProjectIndex.class), eq("project")))
            .thenReturn(Page.empty());

        // when
        var result = projectService.findProjectsForOrganisationUnit(
            organisationUnitId, List.of("test"), true, List.of(ProjectStatus.ONGOING), pageable);

        // then
        assertNotNull(result);
        verify(organisationUnitService).getOrganisationUnitIdsFromSubHierarchy(organisationUnitId);
        verify(searchService).runQuery(any(Query.class), eq(pageable),
            eq(ProjectIndex.class), eq("project"));
    }

    @Test
    public void shouldReturnNoProjectsForOrganisationUnitWhenProjectsAreHidden() {
        // given
        var organisationUnitId = 3;
        var pageable = PageRequest.of(0, 10);

        when(associationConfigurationService.readConfigurationForOrganisationUnit(
            organisationUnitId)).thenReturn(
            new OrganisationUnitAssociationConfigurationDTO(true, false, true, true, true, true));

        // when
        var result = projectService.findProjectsForOrganisationUnit(
            organisationUnitId, List.of("test"), false, List.of(), pageable);

        // then
        assertTrue(result.isEmpty());
        verify(searchService, never()).runQuery(any(Query.class), any(), any(), any());
    }

    @Test
    public void shouldSearchOnlyDirectAssociationsWhenAllCriteriaAreDisabled() {
        // given
        var organisationUnitId = 3;
        var pageable = PageRequest.of(0, 10);

        when(associationConfigurationService.readConfigurationForOrganisationUnit(
            organisationUnitId)).thenReturn(
            new OrganisationUnitAssociationConfigurationDTO(true, true, true, false, false,
                false));
        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(organisationUnitId))
            .thenReturn(List.of(organisationUnitId));
        when(searchService.runQuery(any(Query.class), eq(pageable),
            eq(ProjectIndex.class), eq("project")))
            .thenReturn(Page.empty());

        // when
        projectService.findProjectsForOrganisationUnit(
            organisationUnitId, List.of("test"), false, List.of(), pageable);

        // then
        var queryCaptor = ArgumentCaptor.forClass(Query.class);
        verify(searchService).runQuery(queryCaptor.capture(), eq(pageable),
            eq(ProjectIndex.class), eq("project"));
        var query = queryCaptor.getValue().toString();
        assertTrue(query.contains("organisation_unit_ids_direct"));
        assertFalse(query.contains("organisation_unit_ids_specified"));
        assertFalse(query.contains("organisation_unit_ids_employment_during_contribution"));
        assertFalse(query.contains("organisation_unit_ids_active"));
    }

    @Test
    public void shouldSearchEnabledAssociationCriteriaForOrganisationUnit() {
        // given
        var organisationUnitId = 3;
        var pageable = PageRequest.of(0, 10);

        when(associationConfigurationService.readConfigurationForOrganisationUnit(
            organisationUnitId)).thenReturn(
            new OrganisationUnitAssociationConfigurationDTO(true, true, true, true, false, true));
        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(organisationUnitId))
            .thenReturn(List.of(organisationUnitId));
        when(searchService.runQuery(any(Query.class), eq(pageable),
            eq(ProjectIndex.class), eq("project")))
            .thenReturn(Page.empty());

        // when
        projectService.findProjectsForOrganisationUnit(
            organisationUnitId, List.of("test"), false, List.of(), pageable);

        // then
        var queryCaptor = ArgumentCaptor.forClass(Query.class);
        verify(searchService).runQuery(queryCaptor.capture(), eq(pageable),
            eq(ProjectIndex.class), eq("project"));
        var query = queryCaptor.getValue().toString();
        assertTrue(query.contains("organisation_unit_ids_direct"));
        assertTrue(query.contains("organisation_unit_ids_specified"));
        assertFalse(query.contains("organisation_unit_ids_employment_during_contribution"));
        assertTrue(query.contains("organisation_unit_ids_active"));
    }

    @Test
    public void shouldIndexTheScopeTheCalculatorAnswersWith() {
        // given
        var project = new Project();
        project.setId(1);
        project.setStatus(ProjectStatus.ONGOING);

        when(projectScopeCalculator.personIds(project)).thenReturn(List.of(11));
        when(projectScopeCalculator.organisationUnitIds(project)).thenReturn(List.of(22));
        when(projectScopeCalculator.association(project)).thenReturn(
            new OrganisationUnitAssociation(Set.of(1), Set.of(2), Set.of(3), Set.of(4)));

        var index = new ProjectIndex();

        // when
        projectService.indexProject(project, index);

        // then
        assertEquals(List.of(11), index.getPersonIds());
        assertEquals(List.of(22), index.getOrganisationUnitIds());
        assertEquals(List.of(1), index.getOrganisationUnitIdsDirect());
        assertEquals(List.of(2), index.getOrganisationUnitIdsSpecified());
        assertEquals(List.of(3), index.getOrganisationUnitIdsEmploymentDuringContribution());
        assertEquals(List.of(4), index.getOrganisationUnitIdsActive());
        verify(projectIndexRepository).save(index);
    }

    @Test
    public void shouldReturnProjectDTOWhenProjectExists() {
        // given
        var projectId = 1;
        var project = new Project();
        project.setId(projectId);
        project.setStatus(ProjectStatus.ONGOING);
        project.setCollaborationType(ProjectCollaborationType.INTERNAL);
        project.setResearchType(ProjectResearchType.INNOVATION);

        when(projectRepository.findById(projectId))
            .thenReturn(Optional.of(project));

        // when
        var result = projectService.readProject(projectId);

        // then
        assertNotNull(result);
        assertEquals(projectId, result.getId());
        verify(projectRepository).findById(any());
    }

    @Test
    public void shouldHideNonCandidateProjectFromAnonymousRequest() {
        // given
        var projectId = 1;
        var project = new Project();
        project.setId(projectId);
        project.setPublicationCandidate(false);

        when(projectRepository.findById(projectId))
            .thenReturn(Optional.of(project));
        RequestContextHolder.setRequestAttributes(
            new ServletRequestAttributes(new MockHttpServletRequest()));

        // when & then
        try {
            assertThrows(NotFoundException.class, () ->
                projectService.readProject(projectId));
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
    }

    @Test
    public void shouldReadNonCandidateProjectOutsideOfRequest() {
        // given
        RequestContextHolder.resetRequestAttributes();
        var projectId = 1;
        var project = new Project();
        project.setId(projectId);
        project.setPublicationCandidate(false);
        project.setStatus(ProjectStatus.ONGOING);
        project.setCollaborationType(ProjectCollaborationType.INTERNAL);
        project.setResearchType(ProjectResearchType.INNOVATION);

        when(projectRepository.findById(projectId))
            .thenReturn(Optional.of(project));

        // when
        var result = projectService.readProject(projectId);

        // then
        assertEquals(projectId, result.getId());
    }

    @Test
    public void shouldThrowExceptionWhenProjectNotFound() {
        // given
        var projectId = 999;

        when(projectRepository.findById(projectId))
            .thenReturn(Optional.empty());

        // when & then
        assertThrows(Exception.class, () ->
            projectService.readProject(projectId));
        verify(projectRepository).findById(projectId);
    }

    @Test
    public void shouldCreateProjectSuccessfully() {
        // given
        var projectDTO = new ProjectDTO();
        projectDTO.setName(List.of());
        projectDTO.setDescription(List.of());
        projectDTO.setNameAbbreviation(List.of());
        projectDTO.setKeywords(List.of());
        projectDTO.setResearchAreasId(Set.of(1, 2));
        projectDTO.setStatus(ProjectStatus.ONGOING);
        projectDTO.setCollaborationType(ProjectCollaborationType.NATIONAL);
        projectDTO.setResearchType(ProjectResearchType.INNOVATION);
        projectDTO.setDateFrom(FlexibleDateDTO.of(LocalDate.now()));
        projectDTO.setDateTo(FlexibleDateDTO.of(LocalDate.now().plusYears(1)));
        projectDTO.setUris(Set.of("https://example.com"));

        var monetaryAmountDTO = new MonetaryAmountDTO();
        monetaryAmountDTO.setCurrencyId(1);
        monetaryAmountDTO.setAmount(500000.0);
        projectDTO.setCosts(monetaryAmountDTO);

        var savedProject = new Project();
        savedProject.setId(1);
        savedProject.setStatus(ProjectStatus.ONGOING);
        savedProject.setCollaborationType(ProjectCollaborationType.NATIONAL);
        savedProject.setResearchType(ProjectResearchType.INNOVATION);

        when(multilingualContentService.getMultilingualContent(anyList()))
            .thenReturn(Set.of(new MultiLingualContent()));
        when(researchAreaService.getResearchAreasByIds(anyList()))
            .thenReturn(List.of());
        when(currencyService.findOne(1))
            .thenReturn(null);
        when(projectRepository.save(any(Project.class)))
            .thenReturn(savedProject);
        when(projectIndexRepository.save(any(ProjectIndex.class)))
            .thenReturn(new ProjectIndex());

        // when
        var result = projectService.createProject(projectDTO);

        // then
        assertNotNull(result);
        assertEquals(1, result.getId());
        verify(multilingualContentService, times(4)).getMultilingualContent(anyList());
        verify(researchAreaService).getResearchAreasByIds(anyList());
        verify(currencyService).findOne(1);
        verify(projectRepository).save(any(Project.class));
        verify(projectIndexRepository).save(any(ProjectIndex.class));
    }

    @Test
    public void shouldCreateProjectWithoutCosts() {
        // given
        var projectDTO = new ProjectDTO();
        projectDTO.setName(List.of());
        projectDTO.setDescription(List.of());
        projectDTO.setNameAbbreviation(List.of());
        projectDTO.setKeywords(List.of());
        projectDTO.setResearchAreasId(Set.of());
        projectDTO.setStatus(ProjectStatus.ONGOING);
        projectDTO.setCollaborationType(ProjectCollaborationType.NATIONAL);
        projectDTO.setResearchType(ProjectResearchType.INNOVATION);
        projectDTO.setDateFrom(FlexibleDateDTO.of(LocalDate.now()));
        projectDTO.setDateTo(FlexibleDateDTO.of(LocalDate.now().plusYears(1)));
        projectDTO.setCosts(null);

        var savedProject = new Project();
        savedProject.setId(1);
        savedProject.setStatus(ProjectStatus.ONGOING);
        savedProject.setCollaborationType(ProjectCollaborationType.NATIONAL);
        savedProject.setResearchType(ProjectResearchType.INNOVATION);

        when(multilingualContentService.getMultilingualContent(anyList()))
            .thenReturn(Set.of(new MultiLingualContent()));
        when(projectRepository.save(any(Project.class)))
            .thenReturn(savedProject);
        when(projectIndexRepository.save(any(ProjectIndex.class)))
            .thenReturn(new ProjectIndex());

        // when
        var result = projectService.createProject(projectDTO);

        // then
        assertNotNull(result);
        assertEquals(1, result.getId());
        verify(currencyService, never()).findOne(anyInt());
        verify(projectRepository).save(any(Project.class));
        verify(projectIndexRepository).save(any(ProjectIndex.class));
    }

    @Test
    public void shouldCreateProjectWithTeamMembers() {
        // given
        var projectDTO = new ProjectDTO();
        projectDTO.setName(List.of());
        projectDTO.setDescription(List.of());
        projectDTO.setNameAbbreviation(List.of());
        projectDTO.setKeywords(List.of());
        projectDTO.setResearchAreasId(Set.of());
        projectDTO.setStatus(ProjectStatus.ONGOING);
        projectDTO.setCollaborationType(ProjectCollaborationType.NATIONAL);
        projectDTO.setResearchType(ProjectResearchType.INNOVATION);
        projectDTO.setDateFrom(FlexibleDateDTO.of(LocalDate.now()));
        projectDTO.setDateTo(FlexibleDateDTO.of(LocalDate.now().plusYears(1)));

        var member1 = new PersonProjectContributionDTO();
        var member2 = new PersonProjectContributionDTO();
        projectDTO.setPersons(List.of(member1, member2));

        when(multilingualContentService.getMultilingualContent(anyList()))
            .thenReturn(Set.of(new MultiLingualContent()));
        when(personProjectContributionService.createContribution(any(), any()))
            .thenReturn(new PersonProjectContribution());
        when(projectRepository.save(any(Project.class)))
            .thenReturn(new Project());
        when(projectIndexRepository.save(any(ProjectIndex.class)))
            .thenReturn(new ProjectIndex());

        // when
        projectService.createProject(projectDTO);

        // then
        verify(personProjectContributionService, times(2))
            .createContribution(any(), any());
    }

    @Test
    public void shouldCreateProjectWithRelations() {
        // given
        var projectDTO = baseProjectDTO();
        projectDTO.setRelations(List.of(relationDTO(2), relationDTO(3)));

        var savedProject = new Project();
        savedProject.setId(1);

        when(multilingualContentService.getMultilingualContent(anyList()))
            .thenReturn(Set.of(new MultiLingualContent()));
        when(projectsRelationService.createRelation(any(), any()))
            .thenReturn(new ProjectsRelation());
        when(projectRepository.save(any(Project.class)))
            .thenReturn(savedProject);
        when(projectIndexRepository.save(any(ProjectIndex.class)))
            .thenReturn(new ProjectIndex());

        // when
        var result = projectService.createProject(projectDTO);

        // then
        assertNotNull(result);
        assertEquals(1, result.getId());
        verify(projectsRelationService, times(2)).createRelation(any(), eq(savedProject));
        verify(projectRepository, never()).findById(2);
        verify(projectRepository).save(any(Project.class));
    }

    @Test
    public void shouldCreateProjectWithAllCollections() {
        // given
        var projectDTO = baseProjectDTO();
        projectDTO.setPersons(List.of(new PersonProjectContributionDTO(),
            new PersonProjectContributionDTO()));
        projectDTO.setOrganisations(List.of(new OrganisationUnitProjectContributionDTO()));
        projectDTO.setRelations(List.of(relationDTO(2), relationDTO(3)));

        var savedProject = new Project();
        savedProject.setId(1);

        when(multilingualContentService.getMultilingualContent(anyList()))
            .thenReturn(Set.of(new MultiLingualContent()));
        when(personProjectContributionService.createContribution(any(), any()))
            .thenReturn(new PersonProjectContribution());
        when(organisationUnitProjectContributionService.createContribution(any(), any()))
            .thenReturn(new OrganisationUnitProjectContribution());
        when(projectsRelationService.createRelation(any(), any()))
            .thenReturn(new ProjectsRelation());
        when(projectRepository.save(any(Project.class)))
            .thenReturn(savedProject);
        when(projectIndexRepository.save(any(ProjectIndex.class)))
            .thenReturn(new ProjectIndex());

        // when
        var result = projectService.createProject(projectDTO);

        // then
        assertNotNull(result);
        assertEquals(1, result.getId());
        verify(personProjectContributionService, times(2))
            .createContribution(any(), eq(savedProject));
        verify(organisationUnitProjectContributionService)
            .createContribution(any(), eq(savedProject));
        verify(projectsRelationService, times(2)).createRelation(any(), eq(savedProject));
        verify(projectIndexRepository).save(any(ProjectIndex.class));
    }

    @Test
    public void shouldThrowWhenCreateAndDatesAreInvalid() {
        // given
        var projectDTO = new ProjectDTO();
        projectDTO.setName(List.of());
        projectDTO.setDescription(List.of());
        projectDTO.setNameAbbreviation(List.of());
        projectDTO.setKeywords(List.of());
        projectDTO.setResearchAreasId(Set.of());
        projectDTO.setStatus(ProjectStatus.ONGOING);
        projectDTO.setCollaborationType(ProjectCollaborationType.NATIONAL);
        projectDTO.setResearchType(ProjectResearchType.INNOVATION);
        projectDTO.setDateTo(FlexibleDateDTO.of(LocalDate.now()));
        projectDTO.setDateFrom(FlexibleDateDTO.of(LocalDate.now().plusYears(1)));

        // when & then
        assertThrows(DateRangeException.class,
            () -> projectService.createProject(projectDTO));

        verify(projectRepository, never()).save(any());
    }

    @Test
    public void shouldCreateProjectWithInvertedDatesDuringMigration() {
        // given
        var projectDTO = baseProjectDTO();
        projectDTO.setDateFrom(FlexibleDateDTO.of(LocalDate.now().plusYears(1)));
        projectDTO.setDateTo(FlexibleDateDTO.of(LocalDate.now()));

        var savedProject = new Project();
        savedProject.setId(1);

        when(projectRepository.save(any(Project.class))).thenReturn(savedProject);
        when(projectIndexRepository.save(any(ProjectIndex.class))).thenReturn(new ProjectIndex());

        // when
        MigrationContext.runDuring(() -> projectService.createProject(projectDTO));

        // then
        verify(projectRepository).save(any(Project.class));
    }

    @Test
    public void shouldUpdateProjectSuccessfully() {
        // given
        var projectId = 1;
        var existingProject = new Project();
        existingProject.setId(projectId);
        existingProject.setName(new HashSet<>());
        existingProject.setDescription(new HashSet<>());
        existingProject.setNameAbbreviation(new HashSet<>());
        existingProject.setKeywords(new HashSet<>());
        existingProject.setResearchAreas(new HashSet<>());
        existingProject.setStatus(ProjectStatus.ONGOING);
        existingProject.setCollaborationType(ProjectCollaborationType.NATIONAL);
        existingProject.setResearchType(ProjectResearchType.INNOVATION);

        var projectDTO = new ProjectDTO();
        projectDTO.setName(List.of());
        projectDTO.setDescription(List.of());
        projectDTO.setNameAbbreviation(List.of());
        projectDTO.setKeywords(List.of());
        projectDTO.setResearchAreasId(Set.of(1, 2));
        projectDTO.setStatus(ProjectStatus.ONGOING);
        projectDTO.setCollaborationType(ProjectCollaborationType.NATIONAL);
        projectDTO.setResearchType(ProjectResearchType.INNOVATION);
        projectDTO.setDateFrom(FlexibleDateDTO.of(LocalDate.now()));
        projectDTO.setDateTo(FlexibleDateDTO.of(LocalDate.now().plusYears(1)));

        var projectIndex = new ProjectIndex();
        projectIndex.setDatabaseId(projectId);

        when(projectRepository.findById(projectId))
            .thenReturn(Optional.of(existingProject));
        when(multilingualContentService.getMultilingualContent(anyList()))
            .thenReturn(Set.of(new MultiLingualContent()));
        when(researchAreaService.getResearchAreasByIds(anyList()))
            .thenReturn(List.of());
        when(projectIndexRepository.findProjectIndexByDatabaseId(projectId))
            .thenReturn(Optional.of(projectIndex));

        // when
        projectService.updateProject(projectId, projectDTO);

        // then
        verify(projectRepository).findById(projectId);
        verify(multilingualContentService, times(4)).getMultilingualContent(anyList());
        verify(researchAreaService).getResearchAreasByIds(anyList());
        verify(projectIndexRepository).findProjectIndexByDatabaseId(projectId);
        verify(projectIndexRepository).save(any(ProjectIndex.class));
    }

    @Test
    public void shouldUpdateProjectSuccessfullyWithCosts() {
        // given
        var projectId = 1;
        var existingProject = new Project();
        existingProject.setId(projectId);
        existingProject.setName(new HashSet<>());
        existingProject.setDescription(new HashSet<>());
        existingProject.setNameAbbreviation(new HashSet<>());
        existingProject.setKeywords(new HashSet<>());
        existingProject.setResearchAreas(new HashSet<>());
        existingProject.setStatus(ProjectStatus.ONGOING);
        existingProject.setCollaborationType(ProjectCollaborationType.NATIONAL);
        existingProject.setResearchType(ProjectResearchType.INNOVATION);

        var projectDTO = new ProjectDTO();
        projectDTO.setName(List.of());
        projectDTO.setDescription(List.of());
        projectDTO.setNameAbbreviation(List.of());
        projectDTO.setKeywords(List.of());
        projectDTO.setResearchAreasId(Set.of());
        projectDTO.setStatus(ProjectStatus.ONGOING);
        projectDTO.setCollaborationType(ProjectCollaborationType.NATIONAL);
        projectDTO.setResearchType(ProjectResearchType.INNOVATION);
        projectDTO.setDateFrom(FlexibleDateDTO.of(LocalDate.now()));
        projectDTO.setDateTo(FlexibleDateDTO.of(LocalDate.now().plusYears(1)));

        var monetaryAmountDTO = new MonetaryAmountDTO();
        monetaryAmountDTO.setCurrencyId(1);
        monetaryAmountDTO.setAmount(500000.0);
        projectDTO.setCosts(monetaryAmountDTO);

        var projectIndex = new ProjectIndex();
        projectIndex.setDatabaseId(projectId);

        when(projectRepository.findById(projectId))
            .thenReturn(Optional.of(existingProject));
        when(multilingualContentService.getMultilingualContent(anyList()))
            .thenReturn(Set.of(new MultiLingualContent()));
        when(researchAreaService.getResearchAreasByIds(anyList()))
            .thenReturn(List.of());
        when(currencyService.findOne(1))
            .thenReturn(null);
        when(projectIndexRepository.findProjectIndexByDatabaseId(projectId))
            .thenReturn(Optional.of(projectIndex));

        // when
        projectService.updateProject(projectId, projectDTO);

        // then
        verify(projectRepository).findById(projectId);
        verify(multilingualContentService, times(4)).getMultilingualContent(anyList());
        verify(researchAreaService).getResearchAreasByIds(anyList());
        verify(currencyService).findOne(1);
        verify(projectIndexRepository).findProjectIndexByDatabaseId(projectId);
        verify(projectIndexRepository).save(any(ProjectIndex.class));
    }

    @Test
    public void shouldRequestFundingReindexWhenProjectIsUpdated() {
        // given
        var projectId = 1;
        var existingProject = minimalProject(projectId);
        var projectDTO = minimalProjectDTO();

        when(projectRepository.findById(projectId)).thenReturn(Optional.of(existingProject));
        when(multilingualContentService.getMultilingualContent(anyList()))
            .thenReturn(Set.of(new MultiLingualContent()));
        when(researchAreaService.getResearchAreasByIds(anyList())).thenReturn(List.of());
        when(projectIndexRepository.findProjectIndexByDatabaseId(projectId))
            .thenReturn(Optional.empty());

        // when
        projectService.updateProject(projectId, projectDTO);

        // then
        verify(applicationEventPublisher).publishEvent(
            FundingReindexRequestEvent.forProject(projectId));
    }

    @Test
    public void shouldPublishRevisionEventWhenProjectIsUpdated() {
        // given
        var projectId = 1;
        var existingProject = minimalProject(projectId);
        var projectDTO = minimalProjectDTO();

        when(projectRepository.findById(projectId)).thenReturn(Optional.of(existingProject));
        when(multilingualContentService.getMultilingualContent(anyList()))
            .thenReturn(Set.of(new MultiLingualContent()));
        when(researchAreaService.getResearchAreasByIds(anyList())).thenReturn(List.of());
        when(projectIndexRepository.findProjectIndexByDatabaseId(projectId))
            .thenReturn(Optional.empty());

        // when
        projectService.updateProject(projectId, projectDTO);

        // then
        var captor = ArgumentCaptor.forClass(Object.class);
        verify(applicationEventPublisher, atLeastOnce()).publishEvent(captor.capture());

        var event = captor.getAllValues().stream()
            .filter(RevisionCreateEvent.class::isInstance)
            .map(RevisionCreateEvent.class::cast)
            .findFirst()
            .orElseThrow();
        assertEquals(EntityType.PROJECT.name(), event.entityType());
        assertEquals(projectId, event.entityId());
        assertEquals(RevisionType.UPDATE, event.revisionType());
        assertEquals(projectDTO, event.newObject());
        assertNotNull(event.oldObject());
    }

    @Test
    public void shouldDropCostsWhenCurrencyNoLongerExistsDuringRestoration() {
        // given
        var projectId = 1;
        var existingProject = minimalProject(projectId);
        var projectDTO = minimalProjectDTO();

        var costs = new MonetaryAmountDTO();
        costs.setCurrencyId(7);
        costs.setAmount(500000.0);
        projectDTO.setCosts(costs);

        when(projectRepository.findById(projectId)).thenReturn(Optional.of(existingProject));
        when(multilingualContentService.getMultilingualContent(anyList()))
            .thenReturn(Set.of(new MultiLingualContent()));
        when(researchAreaService.getResearchAreasByIds(anyList())).thenReturn(List.of());
        when(projectIndexRepository.findProjectIndexByDatabaseId(projectId))
            .thenReturn(Optional.empty());
        when(currencyService.exists(7)).thenReturn(false);

        // when
        var degradedReferences = RestorationContext.collectDuring(() -> {
            projectService.updateProject(projectId, projectDTO);
            return null;
        });

        // then (an amount without its currency is a number without a unit)
        assertNull(existingProject.getCosts());
        verify(currencyService, never()).findOne(anyInt());

        assertEquals(1, degradedReferences.size());
        assertEquals("restoreCurrencyMissingMessage",
            degradedReferences.getFirst().getMessageKey());
    }

    @Test
    public void shouldReportResearchAreasTheBulkLookupDidNotReturnDuringRestoration() {
        // given
        var projectId = 1;
        var existingProject = minimalProject(projectId);
        var projectDTO = minimalProjectDTO();
        projectDTO.setResearchAreasId(Set.of(4, 5));

        var survivingArea = new ResearchArea();
        survivingArea.setId(4);

        when(projectRepository.findById(projectId)).thenReturn(Optional.of(existingProject));
        when(multilingualContentService.getMultilingualContent(anyList()))
            .thenReturn(Set.of(new MultiLingualContent()));
        when(researchAreaService.getResearchAreasByIds(anyList()))
            .thenReturn(List.of(survivingArea));
        when(projectIndexRepository.findProjectIndexByDatabaseId(projectId))
            .thenReturn(Optional.empty());

        // when
        var degradedReferences = RestorationContext.collectDuring(() -> {
            projectService.updateProject(projectId, projectDTO);
            return null;
        });

        // then (only the id the lookup silently omitted is reported)
        assertEquals(1, degradedReferences.size());
        assertEquals("restoreResearchAreaMissingMessage",
            degradedReferences.getFirst().getMessageKey());
        assertEquals(List.of("5"), degradedReferences.getFirst().getParameters());
    }

    private Project minimalProject(Integer projectId) {
        var project = new Project();
        project.setId(projectId);
        project.setName(new HashSet<>());
        project.setDescription(new HashSet<>());
        project.setNameAbbreviation(new HashSet<>());
        project.setKeywords(new HashSet<>());
        project.setResearchAreas(new HashSet<>());
        project.setStatus(ProjectStatus.ONGOING);
        project.setCollaborationType(ProjectCollaborationType.NATIONAL);
        project.setResearchType(ProjectResearchType.INNOVATION);

        return project;
    }

    private ProjectDTO minimalProjectDTO() {
        var projectDTO = new ProjectDTO();
        projectDTO.setName(List.of());
        projectDTO.setDescription(List.of());
        projectDTO.setNameAbbreviation(List.of());
        projectDTO.setKeywords(List.of());
        projectDTO.setResearchAreasId(Set.of());
        projectDTO.setStatus(ProjectStatus.ONGOING);
        projectDTO.setCollaborationType(ProjectCollaborationType.NATIONAL);
        projectDTO.setResearchType(ProjectResearchType.INNOVATION);
        projectDTO.setDateFrom(FlexibleDateDTO.of(LocalDate.now()));
        projectDTO.setDateTo(FlexibleDateDTO.of(LocalDate.now().plusYears(1)));

        return projectDTO;
    }

    @Test
    public void shouldThrowExceptionWhenUpdatingNonExistentProject() {
        // given
        var projectId = 999;
        var projectDTO = new ProjectDTO();

        when(projectRepository.findById(projectId))
            .thenReturn(Optional.empty());

        // when & then
        assertThrows(Exception.class, () ->
            projectService.updateProject(projectId, projectDTO));
        verify(projectRepository).findById(projectId);
        verify(projectIndexRepository, never()).findProjectIndexByDatabaseId(anyInt());
    }

    @Test
    public void shouldThrowWhenUpdateAndDatesAreInvalid() {
        // given
        var projectId = 1;
        var existingProject = new Project();
        existingProject.setId(projectId);
        existingProject.setName(new HashSet<>());
        existingProject.setDescription(new HashSet<>());
        existingProject.setNameAbbreviation(new HashSet<>());
        existingProject.setKeywords(new HashSet<>());
        existingProject.setResearchAreas(new HashSet<>());
        existingProject.setStatus(ProjectStatus.ONGOING);
        existingProject.setCollaborationType(ProjectCollaborationType.NATIONAL);
        existingProject.setResearchType(ProjectResearchType.INNOVATION);

        var projectDTO = new ProjectDTO();
        projectDTO.setName(List.of());
        projectDTO.setDescription(List.of());
        projectDTO.setNameAbbreviation(List.of());
        projectDTO.setKeywords(List.of());
        projectDTO.setResearchAreasId(Set.of());
        projectDTO.setStatus(ProjectStatus.ONGOING);
        projectDTO.setCollaborationType(ProjectCollaborationType.NATIONAL);
        projectDTO.setResearchType(ProjectResearchType.INNOVATION);
        projectDTO.setDateTo(FlexibleDateDTO.of(LocalDate.now()));
        projectDTO.setDateFrom(FlexibleDateDTO.of(LocalDate.now().plusYears(1)));

        when(projectRepository.findById(projectId))
            .thenReturn(Optional.of(existingProject));

        // when & then
        assertThrows(DateRangeException.class,
            () -> projectService.updateProject(projectId, projectDTO));

        verify(projectRepository).findById(projectId);
        verify(projectIndexRepository, never()).findProjectIndexByDatabaseId(anyInt());
    }

    @Test
    public void shouldAddPersonToProject() {
        // given
        var projectId = 1;
        var project = new Project();
        project.setId(projectId);

        var contribution = new PersonProjectContribution();
        contribution.setId(10);
        contribution.setOrderNumber(1);
        contribution.setContributionType(PersonProjectContributionType.TEAM_MEMBER);
        contribution.setInvestigationRole(PersonProjectInvestigationRole.RESEARCHER);

        var dto = new PersonProjectContributionDTO();

        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        when(personProjectContributionService.createContribution(dto, project))
            .thenReturn(contribution);

        // when
        var result = projectService.addPerson(projectId, dto);

        // then
        assertNotNull(result);
        assertEquals(10, result.getId());
        assertEquals(PersonProjectContributionType.TEAM_MEMBER, result.getContributionType());
        assertEquals(PersonProjectInvestigationRole.RESEARCHER, result.getInvestigationRole());
        assertTrue(project.getPersons().contains(contribution));
        verify(projectRepository).save(project);
        verify(projectIndexRepository).save(any(ProjectIndex.class));
    }

    @Test
    public void shouldRemovePersonFromProject() {
        // given
        var projectId = 1;
        var contributionId = 10;

        var contribution = new PersonProjectContribution();
        contribution.setId(contributionId);

        var project = new Project();
        project.setId(projectId);
        project.getPersons().add(contribution);

        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        when(personProjectContributionService.findOne(contributionId)).thenReturn(contribution);

        // when
        projectService.removePerson(projectId, contributionId);

        // then
        assertTrue(project.getPersons().isEmpty());
        verify(projectRepository).save(project);
        verify(projectIndexRepository).save(any(ProjectIndex.class));
    }

    @Test
    public void shouldRequestFundingReindexWhenProjectContributorsChange() {
        // given
        var projectId = 1;
        var contributionId = 10;

        var contribution = new PersonProjectContribution();
        contribution.setId(contributionId);

        var project = new Project();
        project.setId(projectId);
        project.getPersons().add(contribution);

        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        when(personProjectContributionService.findOne(contributionId)).thenReturn(contribution);

        // when
        projectService.removePerson(projectId, contributionId);

        // then
        verify(applicationEventPublisher).publishEvent(
            FundingReindexRequestEvent.forProject(projectId));
    }

    @Test
    public void shouldAddOrganisationToProject() {
        // given
        var projectId = 1;
        var project = new Project();
        project.setId(projectId);

        var contribution = new OrganisationUnitProjectContribution();
        contribution.setId(20);
        contribution.setOrderNumber(1);
        contribution.setContributionType(OrganisationUnitProjectContributionType.PARTNER);

        var dto = new OrganisationUnitProjectContributionDTO();

        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        when(organisationUnitProjectContributionService.createContribution(dto, project))
            .thenReturn(contribution);

        // when
        var result = projectService.addOrganisation(projectId, dto);

        // then
        assertNotNull(result);
        assertEquals(20, result.getId());
        assertEquals(OrganisationUnitProjectContributionType.PARTNER,
            result.getContributionType());
        assertEquals(1, result.getOrderNumber());
        assertTrue(project.getOrganisations().contains(contribution));
        verify(projectRepository).save(project);
        verify(projectIndexRepository).save(any(ProjectIndex.class));
    }

    @Test
    public void shouldRemoveOrganisationFromProject() {
        // given
        var projectId = 1;
        var contributionId = 20;

        var contribution = new OrganisationUnitProjectContribution();
        contribution.setId(contributionId);

        var project = new Project();
        project.setId(projectId);
        project.getOrganisations().add(contribution);

        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        when(organisationUnitProjectContributionService.findOne(contributionId))
            .thenReturn(contribution);

        // when
        projectService.removeOrganisation(projectId, contributionId);

        // then
        assertTrue(project.getOrganisations().isEmpty());
        verify(projectRepository).save(project);
        verify(projectIndexRepository).save(any(ProjectIndex.class));
    }

    @Test
    public void shouldAddRelationToProject() {
        // given
        var projectId = 1;
        var project = new Project();
        project.setId(projectId);

        var targetProject = new Project();
        targetProject.setId(2);

        var relation = new ProjectsRelation();
        relation.setId(30);
        relation.setRelationType(ProjectsRelationType.PREDECESSOR);
        relation.setSourceProject(project);
        relation.setTargetProject(targetProject);

        var dto = relationDTO(2);

        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        when(projectsRelationService.createRelation(dto, project)).thenReturn(relation);

        // when
        var result = projectService.addProjectRelation(projectId, dto);

        // then
        assertNotNull(result);
        assertEquals(30, result.getId());
        assertEquals(1, result.getSourceProjectId());
        assertEquals(2, result.getTargetProjectId());
        assertEquals(ProjectsRelationType.PREDECESSOR, result.getRelationType());
        assertTrue(project.getRelatedProjects().contains(relation));
        verify(projectRepository).save(project);
    }

    @Test
    public void shouldRemoveRelationFromProject() {
        // given
        var projectId = 1;
        var relationId = 30;

        var relation = new ProjectsRelation();
        relation.setId(relationId);

        var project = new Project();
        project.setId(projectId);
        project.getRelatedProjects().add(relation);

        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        when(projectsRelationService.findOne(relationId)).thenReturn(relation);

        // when
        projectService.removeProjectRelation(projectId, relationId);

        // then
        assertTrue(project.getRelatedProjects().isEmpty());
        verify(projectRepository).save(project);
    }

    @Test
    public void shouldFindProjectsActiveInSelectedYearForPerson() {
        // given
        var pageable = PageRequest.of(0, 10);
        when(projectActivityLookup.findParticipationPeriodsForPerson(1)).thenReturn(List.of(
            new ProjectParticipationPeriodDTO(10, LocalDate.of(2021, 1, 1),
                LocalDate.of(2023, 12, 31), null, null),
            new ProjectParticipationPeriodDTO(20, LocalDate.of(2024, 1, 1),
                LocalDate.of(2024, 12, 31), null, null)));
        var expectedPage = new PageImpl<>(List.of(new ProjectIndex()), pageable, 1);
        when(searchService.runQuery(any(Query.class), eq(pageable), eq(ProjectIndex.class),
            eq("project"))).thenReturn(expectedPage);

        // when
        var result = projectService.findActiveProjectsForPerson(1, 2022, pageable);

        // then
        assertEquals(expectedPage, result);
    }

    @Test
    public void shouldReturnEmptyPageWhenNoProjectOfOrganisationUnitIsActiveInYear() {
        // given
        var pageable = PageRequest.of(0, 10);
        when(projectActivityLookup.findParticipationPeriodsForOrganisationUnit(1)).thenReturn(
            List.of(new ProjectParticipationPeriodDTO(20, LocalDate.of(2024, 1, 1),
                LocalDate.of(2024, 12, 31), null, null)));

        // when
        var result = projectService.findActiveProjectsForOrganisationUnit(1, 2022, pageable);

        // then
        assertTrue(result.isEmpty());
        verify(searchService, never()).runQuery(any(Query.class), any(), eq(ProjectIndex.class),
            eq("project"));
    }

    @Test
    public void shouldCalculateAssociationOfProject() {
        // given
        var project = new Project();
        var association =
            new OrganisationUnitAssociation(Set.of(1), Set.of(2), Set.of(3), Set.of(4));
        when(projectRepository.findById(5)).thenReturn(Optional.of(project));
        when(projectScopeCalculator.association(project)).thenReturn(association);

        // when
        var result = projectService.calculateAssociation(5);

        // then
        assertEquals(association, result);
    }

    @Test
    void shouldDeleteResearchInfrastructureLinksWhenProjectIsDeleted() {
        // given
        var project = new Project();
        project.setId(1);
        when(projectRepository.findById(1)).thenReturn(Optional.of(project));
        when(projectIndexRepository.findProjectIndexByDatabaseId(1))
            .thenReturn(Optional.empty());

        // when
        projectService.deleteProject(1);

        // then
        assertTrue(project.getDeleted());
        verify(fundingPartRepository).unlinkAllProjectResearchInfrastructuresOfProject(1);
        verify(projectResearchInfrastructureRepository).deleteAllForProject(1);
    }

    @Test
    public void shouldFindSharedProjectsOfCollaborators() {
        // given
        var pageable = PageRequest.of(0, 10);
        when(projectCollaborationLookup.findSharedProjectIds(1, 2, 2020, 2024))
            .thenReturn(Set.of(10, 11));
        var expectedPage = new PageImpl<>(List.of(new ProjectIndex()), pageable, 1);
        when(searchService.runQuery(any(Query.class), eq(pageable), eq(ProjectIndex.class),
            eq("project"))).thenReturn(expectedPage);

        // when
        var result = projectService.findSharedProjects(1, 2, 2020, 2024, pageable);

        // then
        assertEquals(expectedPage, result);
    }

    @Test
    public void shouldReturnEmptyPageWhenCollaboratorsShareNoProjects() {
        // given
        var pageable = PageRequest.of(0, 10);
        when(projectCollaborationLookup.findSharedProjectIds(1, 2, 2020, 2024))
            .thenReturn(Set.of());

        // when
        var result = projectService.findSharedProjects(1, 2, 2020, 2024, pageable);

        // then
        assertTrue(result.isEmpty());
        verify(searchService, never()).runQuery(any(Query.class), any(), eq(ProjectIndex.class),
            eq("project"));
    }

    @Test
    public void shouldFindSharedProjectsOfOrganisationUnits() {
        // given
        var pageable = PageRequest.of(0, 10);
        when(organisationUnitCollaborationLookup.findSharedProjectIds(1, 2, 2020, 2024))
            .thenReturn(Set.of(10, 11));
        var expectedPage = new PageImpl<>(List.of(new ProjectIndex()), pageable, 1);
        when(searchService.runQuery(any(Query.class), eq(pageable), eq(ProjectIndex.class),
            eq("project"))).thenReturn(expectedPage);

        // when
        var result =
            projectService.findSharedProjectsOfOrganisationUnits(1, 2, 2020, 2024, pageable);

        // then
        assertEquals(expectedPage, result);
    }
}
