package rs.teslaris.project.service.impl.project;

import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch._types.query_dsl.TermQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.TermsQuery;
import co.elastic.clients.json.JsonData;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.applicationevent.FundingReindexRequestEvent;
import rs.teslaris.core.applicationevent.RevisionCreateEvent;
import rs.teslaris.core.applicationevent.RevisionType;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.dto.project.OrganisationUnitProjectContributionDTO;
import rs.teslaris.core.dto.project.PersonProjectContributionDTO;
import rs.teslaris.core.dto.project.ProjectDTO;
import rs.teslaris.core.dto.project.ProjectsRelationDTO;
import rs.teslaris.core.indexmodel.EntityType;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.MonetaryAmount;
import rs.teslaris.core.model.commontypes.ResearchArea;
import rs.teslaris.core.model.commontypes.SdgClassificationTarget;
import rs.teslaris.core.model.document.OrganisationUnitContribution;
import rs.teslaris.core.model.document.PersonContribution;
import rs.teslaris.core.model.person.InvolvementType;
import rs.teslaris.core.model.project.ProjectStatus;
import rs.teslaris.core.repository.person.InvolvementRepository;
import rs.teslaris.core.sdg.SdgTextBuilders;
import rs.teslaris.core.sdg.SdgTextChanges;
import rs.teslaris.core.service.impl.JPAServiceImpl;
import rs.teslaris.core.service.interfaces.commontypes.CrisContextInformationService;
import rs.teslaris.core.service.interfaces.commontypes.CurrencyService;
import rs.teslaris.core.service.interfaces.commontypes.IndexBulkUpdateService;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.commontypes.ResearchAreaService;
import rs.teslaris.core.service.interfaces.commontypes.SearchService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitAssociationConfigurationService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.project.OrganisationUnitCollaborationLookup;
import rs.teslaris.core.service.interfaces.project.ProjectActivityLookup;
import rs.teslaris.core.service.interfaces.project.ProjectCollaborationLookup;
import rs.teslaris.core.util.exceptionhandling.exception.DateRangeException;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.core.util.functional.FunctionalUtil;
import rs.teslaris.core.util.institution.OrganisationUnitAssociationCalculator.OrganisationUnitAssociation;
import rs.teslaris.core.util.migration.MigrationContext;
import rs.teslaris.core.util.persistence.IdentifierUtil;
import rs.teslaris.core.util.project.ProjectActivityCalculator;
import rs.teslaris.core.util.reindex.ReindexResumeState;
import rs.teslaris.core.util.restoration.RestorationSupport;
import rs.teslaris.core.util.sdg.SdgGoalScoreUtil;
import rs.teslaris.core.util.search.StringUtil;
import rs.teslaris.core.util.visibility.PublicVisibility;
import rs.teslaris.core.util.visibility.PublicVisibilityQueries;
import rs.teslaris.core.util.visibility.VisibilityFilter;
import rs.teslaris.project.converter.project.OrganisationUnitProjectContributionConverter;
import rs.teslaris.project.converter.project.PersonProjectContributionConverter;
import rs.teslaris.project.converter.project.ProjectConverter;
import rs.teslaris.project.converter.project.ProjectsRelationConverter;
import rs.teslaris.project.indexmodel.project.ProjectIndex;
import rs.teslaris.project.indexrepository.project.ProjectIndexRepository;
import rs.teslaris.project.model.project.OrganisationUnitProjectContribution;
import rs.teslaris.project.model.project.PersonProjectContribution;
import rs.teslaris.project.model.project.Project;
import rs.teslaris.project.repository.funding.FundingPartRepository;
import rs.teslaris.project.repository.project.OrganisationUnitProjectContributionRepository;
import rs.teslaris.project.repository.project.PersonProjectContributionRepository;
import rs.teslaris.project.repository.project.ProjectDocumentRepository;
import rs.teslaris.project.repository.project.ProjectEventRepository;
import rs.teslaris.project.repository.project.ProjectRepository;
import rs.teslaris.project.repository.project.ProjectResearchInfrastructureRepository;
import rs.teslaris.project.sdg.ProjectSdgTextBuilders;
import rs.teslaris.project.service.interfaces.project.OrganisationUnitProjectContributionService;
import rs.teslaris.project.service.interfaces.project.PersonProjectContributionService;
import rs.teslaris.project.service.interfaces.project.ProjectService;
import rs.teslaris.project.service.interfaces.project.ProjectsRelationService;
import rs.teslaris.project.util.ProjectScopeCalculator;

@Service
@RequiredArgsConstructor
public class ProjectServiceImpl extends JPAServiceImpl<Project> implements ProjectService {

    private final ApplicationEventPublisher applicationEventPublisher;

    private final ProjectRepository projectRepository;

    private final CrisContextInformationService crisContextInformationService;

    private final PersonProjectContributionRepository personProjectContributionRepository;

    private final OrganisationUnitProjectContributionRepository
        organisationUnitProjectContributionRepository;

    private final MultilingualContentService multilingualContentService;

    private final ResearchAreaService researchAreaService;

    private final CurrencyService currencyService;

    private final ProjectIndexRepository projectIndexRepository;

    private final SearchService<ProjectIndex> searchService;

    private final OrganisationUnitProjectContributionService
        organisationUnitProjectContributionService;

    private final ProjectDocumentRepository projectDocumentRepository;

    private final IndexBulkUpdateService indexBulkUpdateService;

    private final ProjectEventRepository projectEventRepository;

    private final PersonProjectContributionService personProjectContributionService;

    private final ProjectsRelationService projectsRelationService;

    private final OrganisationUnitService organisationUnitService;

    private final InvolvementRepository involvementRepository;

    private final ProjectScopeCalculator projectScopeCalculator;

    private final ProjectActivityLookup projectActivityLookup;

    private final ProjectResearchInfrastructureRepository projectResearchInfrastructureRepository;

    private final FundingPartRepository fundingPartRepository;

    private final OrganisationUnitAssociationConfigurationService associationConfigurationService;

    private final ProjectCollaborationLookup projectCollaborationLookup;

    private final OrganisationUnitCollaborationLookup organisationUnitCollaborationLookup;

    @Override
    protected JpaRepository<Project, Integer> getEntityRepository() {
        return projectRepository;
    }

    @Override
    public Page<ProjectIndex> searchProjects(List<String> tokens,
                                             LocalDate dateFrom,
                                             LocalDate dateTo,
                                             boolean onlyActive,
                                             boolean onlyWithoutContributions,
                                             List<ProjectStatus> allowedStatuses,
                                             Pageable pageable,
                                             VisibilityFilter visibilityFilter) {
        return searchService.runQuery(
            PublicVisibilityQueries.restrictForCurrentUser(
                buildSimpleSearchQuery(tokens, dateFrom, dateTo, onlyActive,
                    onlyWithoutContributions, allowedStatuses), visibilityFilter),
            pageable, ProjectIndex.class, "project");
    }

    @Override
    public Page<ProjectIndex> findProjectsForPerson(Integer personId, List<String> tokens,
                                                    boolean onlyActive,
                                                    List<ProjectStatus> allowedStatuses,
                                                    Pageable pageable) {
        var contributionFilter = TermQuery.of(t -> t
            .field("person_ids")
            .value(personId)
        )._toQuery();

        return runContributorFilteredQuery(tokens, onlyActive, allowedStatuses, contributionFilter,
            pageable);
    }

    @Override
    public Page<ProjectIndex> findProjectsForOrganisationUnit(Integer organisationUnitId,
                                                              List<String> tokens,
                                                              boolean onlyActive,
                                                              List<ProjectStatus> allowedStatuses,
                                                              Pageable pageable) {
        var configuration =
            associationConfigurationService.readConfigurationForOrganisationUnit(
                organisationUnitId);

        if (!configuration.showProjects()) {
            return Page.empty(pageable);
        }

        var associationFields = new ArrayList<>(List.of("organisation_unit_ids_direct"));

        if (configuration.includeBySpecifiedAffiliation()) {
            associationFields.add("organisation_unit_ids_specified");
        }

        if (configuration.includeByEmploymentDuringContribution()) {
            associationFields.add("organisation_unit_ids_employment_during_contribution");
        }

        if (configuration.includeByCurrentEmployment()) {
            associationFields.add("organisation_unit_ids_active");
        }

        var organisationUnitIds =
            organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(organisationUnitId)
                .stream()
                .map(String::valueOf)
                .map(FieldValue::of)
                .toList();

        var contributionFilter = BoolQuery.of(bq -> {
            associationFields.forEach(field -> bq.should(TermsQuery.of(t -> t
                .field(field)
                .terms(v -> v.value(organisationUnitIds))
            )._toQuery()));
            return bq.minimumShouldMatch("1");
        })._toQuery();

        return runContributorFilteredQuery(tokens, onlyActive, allowedStatuses, contributionFilter,
            pageable);
    }

    @Override
    public Page<ProjectIndex> findActiveProjectsForPerson(Integer personId, Integer year,
                                                          Pageable pageable) {
        var projectIds = ProjectActivityCalculator.projectIdsForYear(
            projectActivityLookup.findParticipationPeriodsForPerson(personId), year,
            LocalDate.now().getYear());

        return findProjectsByDatabaseIds(projectIds, pageable);
    }

    @Override
    public Page<ProjectIndex> findActiveProjectsForOrganisationUnit(Integer organisationUnitId,
                                                                    Integer year,
                                                                    Pageable pageable) {
        var projectIds = ProjectActivityCalculator.projectIdsForYear(
            projectActivityLookup.findParticipationPeriodsForOrganisationUnit(organisationUnitId),
            year, LocalDate.now().getYear());

        return findProjectsByDatabaseIds(projectIds, pageable);
    }

    @Override
    public Page<ProjectIndex> findSharedProjects(Integer sourcePersonId, Integer targetPersonId,
                                                 Integer yearFrom, Integer yearTo,
                                                 Pageable pageable) {
        return findProjectsByDatabaseIds(
            projectCollaborationLookup.findSharedProjectIds(sourcePersonId, targetPersonId,
                yearFrom, yearTo), pageable);
    }

    @Override
    public Page<ProjectIndex> findSharedProjectsOfOrganisationUnits(
        Integer sourceOrganisationUnitId, Integer targetOrganisationUnitId, Integer yearFrom,
        Integer yearTo, Pageable pageable) {
        return findProjectsByDatabaseIds(
            organisationUnitCollaborationLookup.findSharedProjectIds(sourceOrganisationUnitId,
                targetOrganisationUnitId, yearFrom, yearTo), pageable);
    }

    private Page<ProjectIndex> findProjectsByDatabaseIds(Collection<Integer> projectIds,
                                                         Pageable pageable) {
        if (Objects.isNull(projectIds) || projectIds.isEmpty()) {
            return Page.empty(pageable);
        }

        var idFilter = TermsQuery.of(t -> t
            .field("databaseId")
            .terms(v -> v.value(projectIds.stream()
                .map(String::valueOf)
                .map(FieldValue::of)
                .toList()))
        )._toQuery();

        return searchService.runQuery(PublicVisibilityQueries.restrictForAnonymous(idFilter),
            pageable, ProjectIndex.class, "project");
    }

    private Page<ProjectIndex> runContributorFilteredQuery(List<String> tokens,
                                                           boolean onlyActive,
                                                           List<ProjectStatus> allowedStatuses,
                                                           Query contributionFilter,
                                                           Pageable pageable) {
        var searchTokens =
            (Objects.isNull(tokens) || tokens.isEmpty()) ? List.of("*") : tokens;

        var combinedQuery = BoolQuery.of(bq -> bq
            .must(buildSimpleSearchQuery(searchTokens, null, null, onlyActive, false,
                allowedStatuses))
            .must(contributionFilter)
        )._toQuery();

        return searchService.runQuery(PublicVisibilityQueries.restrictForAnonymous(combinedQuery),
            pageable, ProjectIndex.class, "project");
    }

    @Override
    @Transactional
    public Long getProjectCount() {
        if (PublicVisibility.isAnonymousRequest()) {
            return projectIndexRepository.countByIsPubliclyVisibleTrue();
        }

        return projectIndexRepository.count();
    }

    @Override
    @Transactional(readOnly = true)
    public ProjectDTO readProject(Integer projectId) {
        var project = findOne(projectId);

        if (PublicVisibility.isHiddenFromCurrentUser(project.getPublicationCandidate())) {
            throw new NotFoundException("Project with given ID does not exist.");
        }

        return ProjectConverter.toDTO(project);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Integer> getContributorIds(Integer projectId) {
        return personProjectContributionRepository.findPersonIdsByProjectId(projectId);
    }

    @Override
    @Transactional(readOnly = true)
    public OrganisationUnitAssociation calculateAssociation(Integer projectId) {
        return projectScopeCalculator.association(findOne(projectId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Integer> getContributingOrganisationUnitIds(Integer projectId) {
        return organisationUnitProjectContributionRepository
            .findOrganisationUnitIdsByProjectId(projectId);
    }

    @Override
    @Transactional
    public Project createProject(ProjectDTO projectDTO) {
        var newProject = new Project();

        setCommonFields(newProject, projectDTO);
        setProvenance(newProject, projectDTO);

        var savedProject = save(newProject);

        buildCollections(savedProject, projectDTO);

        SdgTextChanges.onSave(applicationEventPublisher, SdgClassificationTarget.PROJECT,
            savedProject, null, ProjectSdgTextBuilders.forProject(savedProject));
        savedProject.getPersons().forEach(this::notifyContributionSdgText);
        savedProject.getOrganisations().forEach(this::notifyContributionSdgText);

        projectIndexRepository.save(
            indexCommonFields(savedProject, new ProjectIndex()));

        if (!MigrationContext.isActive()) {
            applicationEventPublisher.publishEvent(
                new RevisionCreateEvent(
                    EntityType.PROJECT.name(),
                    savedProject.getId(),
                    null,
                    ProjectConverter.toDTO(savedProject),
                    RevisionType.CREATE
                )
            );
        }

        return savedProject;
    }

    @Override
    @Transactional
    public void updateProject(Integer projectId,
                              ProjectDTO projectDTO) {
        var projectToUpdate = findOne(projectId);

        applicationEventPublisher.publishEvent(
            new RevisionCreateEvent(
                EntityType.PROJECT.name(),
                projectId,
                ProjectConverter.toDTO(projectToUpdate),
                projectDTO,
                RevisionType.UPDATE
            )
        );

        var sdgTextBefore = ProjectSdgTextBuilders.forProject(projectToUpdate);

        clearCommonFields(projectToUpdate);
        setCommonFields(projectToUpdate, projectDTO);

        SdgTextChanges.onSave(applicationEventPublisher, SdgClassificationTarget.PROJECT,
            projectToUpdate, sdgTextBefore, ProjectSdgTextBuilders.forProject(projectToUpdate));

        projectIndexRepository.findProjectIndexByDatabaseId(projectId)
            .ifPresent(index -> {
                indexCommonFields(projectToUpdate, index);
                projectIndexRepository.save(index);
            });

        applicationEventPublisher.publishEvent(FundingReindexRequestEvent.forProject(projectId));
    }

    @Override
    @Transactional
    public void deleteProject(Integer projectId) {
        delete(projectId);
        fundingPartRepository.unlinkAllProjectResearchInfrastructuresOfProject(projectId);
        projectResearchInfrastructureRepository.deleteAllForProject(projectId);

        var index = projectIndexRepository.findProjectIndexByDatabaseId(projectId);
        index.ifPresent(projectIndexRepository::delete);
    }

    @Override
    @Transactional
    public void unbindResearcherFromProject(Integer personId, Integer projectId) {
        var project = findOne(projectId);

        project.getPersons().stream()
            .filter(contribution -> Objects.nonNull(contribution.getPerson()) &&
                contribution.getPerson().getId().equals(personId))
            .forEach(this::migratePersonContributionToUnmanaged);

        save(project);
        refreshProjectIndex(project);
    }

    @Override
    @Transactional
    public void unbindInstitutionResearchersFromProject(Integer institutionId,
                                                        Integer projectId) {
        var project = findOne(projectId);
        var allPossibleInstitutions =
            organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(institutionId);

        project.getPersons().stream()
            .filter(contribution -> Objects.nonNull(contribution.getPerson()))
            .filter(contribution -> involvementRepository.findEmploymentsForPerson(
                    contribution.getPerson().getId()).stream()
                .anyMatch(employment -> InvolvementType.EMPLOYED_AT.equals(
                    employment.getInvolvementType()) &&
                    allPossibleInstitutions.contains(employment.getOrganisationUnit().getId())))
            .forEach(this::migratePersonContributionToUnmanaged);

        project.getOrganisations().stream()
            .filter(contribution -> Objects.nonNull(contribution.getOrganisationUnit()) &&
                allPossibleInstitutions.contains(contribution.getOrganisationUnit().getId()))
            .forEach(contribution -> {
                contribution.setDisplayOrganisationUnit(multilingualContentService.deepCopy(
                    contribution.getOrganisationUnit().getName()));
                contribution.setOrganisationUnit(null);
            });

        save(project);
        refreshProjectIndex(project);
    }

    private void migratePersonContributionToUnmanaged(PersonProjectContribution contribution) {
        contribution.setPerson(null);
        contribution.getInstitutions().clear();
    }

    @Override
    @Transactional(readOnly = true)
    public CompletableFuture<Void> reindexProject(ReindexResumeState resumeState) {
        if (!resumeState.resume()) {
            projectIndexRepository.deleteAll();
        }

        FunctionalUtil.processAllPages(
            100,
            Sort.by(Sort.Direction.ASC, "id"),
            this::findAll,
            project -> {
                // Document and event links are cheap and may be missing from records indexed
                // after this project was, so they are restored even when the project is skipped
                if (!resumeState.isIndexed(project.getId())) {
                    indexProject(project, new ProjectIndex());
                }
                indexProjectDocuments(project.getId());
                indexProjectEvents(project.getId());
            }
        );

        return CompletableFuture.completedFuture(null);
    }

    @Override
    @Transactional
    public void indexProject(Project project, ProjectIndex index) {
        indexCommonFields(project, index);
        projectIndexRepository.save(index);
    }

    @Override
    @Transactional
    public void refreshProjectIndex(Integer projectId) {
        projectRepository.findById(projectId).ifPresent(this::refreshProjectIndex);
    }

    private void refreshProjectIndex(Project project) {
        var index = projectIndexRepository.findProjectIndexByDatabaseId(project.getId())
            .orElseGet(ProjectIndex::new);

        indexProject(project, index);
        applicationEventPublisher.publishEvent(
            FundingReindexRequestEvent.forProject(project.getId()));
    }

    private void indexProjectDocuments(Integer projectId) {
        List<Integer> documentIds = projectDocumentRepository.findDocumentIdsByProjectId(projectId);
        documentIds.forEach(documentId ->
            indexBulkUpdateService.setIdFieldForRecord(
                "document_publication",
                "databaseId",
                documentId,
                "project_id",
                projectId
            )
        );
    }

    private void indexProjectEvents(Integer projectId) {
        List<Integer> eventIds = projectEventRepository.findEventIdsByProjectId(projectId);
        eventIds.forEach(eventId ->
            indexBulkUpdateService.setIdFieldForRecord(
                "events",
                "databaseId",
                eventId,
                "project_id",
                projectId
            )
        );
    }

    // Only on creation: updates do not carry provenance and must not erase it
    private void setProvenance(Project project, ProjectDTO projectDTO) {
        if (Objects.nonNull(projectDTO.getOldIds())) {
            project.getOldIds().addAll(projectDTO.getOldIds());
        }

        project.setImportSource(projectDTO.getImportSource());
    }

    private void setCommonFields(Project project, ProjectDTO projectDTO) {
        if (!MigrationContext.isActive() &&
            !FlexibleDate.isRangeOrdered(
                FlexibleDateConverter.fromDTONullable(projectDTO.getDateFrom()),
                FlexibleDateConverter.fromDTONullable(projectDTO.getDateTo()))) {
            throw new DateRangeException(
                "Project must start before it ends.");
        }

        project.setName(
            multilingualContentService.getMultilingualContent(projectDTO.getName()));
        project.setDescription(
            multilingualContentService.getMultilingualContent(projectDTO.getDescription()));
        project.setNameAbbreviation(
            multilingualContentService.getMultilingualContent(projectDTO.getNameAbbreviation()));
        project.setKeywords(
            multilingualContentService.getMultilingualContent(projectDTO.getKeywords()));

        var requestedResearchAreaIds = projectDTO.getResearchAreasId().stream().toList();
        var researchAreas = researchAreaService.getResearchAreasByIds(requestedResearchAreaIds);

        RestorationSupport.reportMissingFromBulkLookup(requestedResearchAreaIds,
            researchAreas.stream().map(ResearchArea::getId).toList(), "researchAreasId",
            "restoreResearchAreaMissingMessage");

        project.setResearchAreas(new HashSet<>(researchAreas));

        project.setSdgs(
            SdgGoalScoreUtil.applyUserSelection(project.getSdgs(), projectDTO.getSdgs()));

        project.setUris(projectDTO.getUris());
        IdentifierUtil.validateAndSetIdentifier(
            projectDTO.getDoi(),
            project.getId(),
            "^10\\.\\d{4,9}\\/[-,._;()/:A-Z0-9]+$",
            projectRepository::existsByDoi,
            project::setDoi,
            "doiFormatError",
            "doiExistsError"
        );

        IdentifierUtil.validateAndSetIdentifier(
            projectDTO.getRaid(),
            project.getId(),
            "^10\\.\\d{4,9}\\/[-,._;()/:A-Z0-9]+$",
            projectRepository::existsByRaid,
            project::setRaid,
            "raidFormatError",
            "raidExistsError"
        );

        IdentifierUtil.validateAndSetIdentifier(
            projectDTO.getNationalId(),
            project.getId(),
            crisContextInformationService.readConfigurationForSystem()
                .projectNationalIdRegularExpression(),
            projectRepository::existsByNationalId,
            project::setNationalId,
            "nationalIdFormatError",
            "nationalIdExistsError"
        );
        project.setDateFrom(FlexibleDateConverter.fromDTONullable(projectDTO.getDateFrom()));
        project.setDateTo(FlexibleDateConverter.fromDTONullable(projectDTO.getDateTo()));
        project.setStatus(projectDTO.getStatus());
        project.setCollaborationType(projectDTO.getCollaborationType());
        project.setResearchType(projectDTO.getResearchType());
        project.setNotFunded(projectDTO.getNotFunded());
        project.setInternalIdentifiers(projectDTO.getInternalIdentifiers());

        // An amount without its currency is a number without a unit, so the whole amount goes.
        var currency = Objects.nonNull(projectDTO.getCosts())
            ? RestorationSupport.resolveOptional(projectDTO.getCosts().getCurrencyId(),
            currencyService, currencyService::findOne, "costs.currencyId",
            "restoreCurrencyMissingMessage")
            : null;

        if (Objects.nonNull(projectDTO.getCosts()) && Objects.nonNull(currency)) {
            if (Objects.isNull(project.getCosts())) {
                project.setCosts(new MonetaryAmount());
            }
            project.getCosts().setCurrency(currency);
            project.getCosts().setAmount(projectDTO.getCosts().getAmount());
        } else {
            project.setCosts(null);
        }
    }

    private void notifyContributionSdgText(PersonContribution contribution) {
        if (Objects.nonNull(contribution) && Objects.isNull(contribution.getSdgs())) {
            SdgTextChanges.onSave(applicationEventPublisher,
                SdgClassificationTarget.PERSON_CONTRIBUTION, contribution, null,
                SdgTextBuilders.forPersonContribution(contribution));
        }
    }

    private void notifyContributionSdgText(OrganisationUnitContribution contribution) {
        if (Objects.nonNull(contribution) && Objects.isNull(contribution.getSdgs())) {
            SdgTextChanges.onSave(applicationEventPublisher,
                SdgClassificationTarget.ORGANISATION_UNIT_CONTRIBUTION, contribution, null,
                SdgTextBuilders.forOrganisationUnitContribution(contribution));
        }
    }

    private void clearCommonFields(Project project) {
        project.getName().clear();
        project.getDescription().clear();
        project.getNameAbbreviation().clear();
        project.getKeywords().clear();
        project.getResearchAreas().clear();
    }

    private void buildCollections(Project project, ProjectDTO projectDTO) {
        if (Objects.isNull(project.getPersons())) {
            project.setPersons(new HashSet<>());
        }

        projectDTO.getPersons().forEach(personDto -> project.getPersons().add(
            personProjectContributionService.createContribution(personDto, project)));

        if (Objects.isNull(project.getOrganisations())) {
            project.setOrganisations(new HashSet<>());
        }

        projectDTO.getOrganisations().forEach(organisationDto -> {
            project.getOrganisations().add(
                organisationUnitProjectContributionService.createContribution(organisationDto,
                    project));
        });

        if (Objects.isNull(project.getRelatedProjects())) {
            project.setRelatedProjects(new HashSet<>());
        }

        projectDTO.getRelations().forEach(relationDto -> {
            project.getRelatedProjects()
                .add(projectsRelationService.createRelation(relationDto, project));
        });
    }

    @Override
    @Transactional
    public PersonProjectContributionDTO addPerson(Integer projectId,
                                                  PersonProjectContributionDTO personDto) {
        var project = findOne(projectId);
        var person = personProjectContributionService.createContribution(personDto, project);

        project.getPersons().add(person);
        save(project);
        refreshProjectIndex(project);
        notifyContributionSdgText(person);

        return PersonProjectContributionConverter.toDTO(person);
    }

    @Override
    @Transactional
    public void removePerson(Integer projectId, Integer personId) {
        var project = findOne(projectId);
        var person = personProjectContributionService.findOne(personId);

        project.getPersons().remove(person);
        save(project);
        refreshProjectIndex(project);
    }

    @Override
    @Transactional
    public OrganisationUnitProjectContributionDTO addOrganisation(Integer projectId,
                                                                  OrganisationUnitProjectContributionDTO organisationDto) {
        var project = findOne(projectId);
        var organisation =
            organisationUnitProjectContributionService.createContribution(organisationDto, project);

        project.getOrganisations().add(organisation);
        save(project);
        refreshProjectIndex(project);
        notifyContributionSdgText(organisation);

        return OrganisationUnitProjectContributionConverter.toDTO(organisation);
    }

    @Override
    @Transactional
    public void removeOrganisation(Integer projectId, Integer organisationId) {
        var project = findOne(projectId);
        var organisation = organisationUnitProjectContributionService.findOne(organisationId);

        project.getOrganisations().remove(organisation);
        save(project);
        refreshProjectIndex(project);
    }

    @Override
    @Transactional
    public ProjectsRelationDTO addProjectRelation(Integer projectId,
                                                  ProjectsRelationDTO relationDto) {
        var project = findOne(projectId);
        var relation = projectsRelationService.createRelation(relationDto, project);

        project.getRelatedProjects().add(relation);
        save(project);

        return ProjectsRelationConverter.toDTO(relation);
    }

    @Override
    @Transactional
    public void removeProjectRelation(Integer projectId, Integer relationId) {
        var project = findOne(projectId);
        var relation = projectsRelationService.findOne(relationId);

        project.getRelatedProjects().remove(relation);
        save(project);
    }

    private ProjectIndex indexCommonFields(Project project, ProjectIndex index) {
        index.setSdgs(SdgGoalScoreUtil.goalNames(project.getSdgs()));

        var srContent = new StringBuilder();
        var otherContent = new StringBuilder();

        multilingualContentService.buildLanguageStrings(srContent, otherContent,
            project.getName(), true);

        if (srContent.isEmpty() && !otherContent.isEmpty()) {
            srContent.append(otherContent);
        } else if (!srContent.isEmpty() && otherContent.isEmpty()) {
            otherContent.append(srContent);
        }

        multilingualContentService.buildLanguageStrings(srContent, otherContent,
            project.getNameAbbreviation(), false);

        StringUtil.removeTrailingDelimiters(srContent, otherContent);
        index.setNameSr(!srContent.isEmpty() ? srContent.toString() : otherContent.toString());
        index.setNameSrSortable(index.getNameSr());
        index.setNameOther(
            !otherContent.isEmpty() ? otherContent.toString() : srContent.toString());
        index.setNameOtherSortable(index.getNameOther());

        index.setDateFrom(FlexibleDate.toLocalDate(project.getDateFrom()));
        index.setDateFromDisplay(FlexibleDate.toISOString(project.getDateFrom()));
        index.setDateTo(FlexibleDate.toLocalDateEnd(project.getDateTo()));
        index.setDateToDisplay(FlexibleDate.toISOString(project.getDateTo()));
        index.setDatabaseId(project.getId());
        index.setIsPubliclyVisible(
            PublicVisibility.isPubliclyVisible(project.getPublicationCandidate()));
        index.setStatus(project.getStatus());
        index.setHasContributions(project.hasContributions());

        indexContributorIds(project, index);
        indexCoordinatorFields(project, index);
        index.setActivitiesCount(countActivities(project));

        return index;
    }

    /**
     * A contribution counts as an activity once it says when it happened or what it was about,
     * which is the same rule the document index and the quality assessment apply.
     */
    private Integer countActivities(Project project) {
        var personActivities = project.getPersons().stream()
            .filter(contribution -> isActivity(contribution.getDateFrom(),
                contribution.getDateTo(), contribution.getResearchAreas()))
            .count();

        var organisationActivities = project.getOrganisations().stream()
            .filter(contribution -> isActivity(contribution.getDateFrom(),
                contribution.getDateTo(), null))
            .count();

        return Math.toIntExact(personActivities + organisationActivities);
    }

    private boolean isActivity(FlexibleDate dateFrom, FlexibleDate dateTo,
                               Set<ResearchArea> researchAreas) {
        return Objects.nonNull(dateFrom) || Objects.nonNull(dateTo) ||
            (Objects.nonNull(researchAreas) && !researchAreas.isEmpty());
    }

    private void indexContributorIds(Project project, ProjectIndex index) {
        index.setPersonIds(projectScopeCalculator.personIds(project));
        index.setOrganisationUnitIds(projectScopeCalculator.organisationUnitIds(project));
        index.setParticipations(projectScopeCalculator.participations(project));

        var association = projectScopeCalculator.association(project);
        index.setOrganisationUnitIdsDirect(new ArrayList<>(association.direct()));
        index.setOrganisationUnitIdsSpecified(new ArrayList<>(association.specified()));
        index.setOrganisationUnitIdsEmploymentDuringContribution(
            new ArrayList<>(association.employmentDuringContribution()));
        index.setOrganisationUnitIdsActive(new ArrayList<>(association.currentEmployment()));
    }

    private void indexCoordinatorFields(Project project, ProjectIndex index) {
        var coordinator = project.getCoordinator()
            .map(OrganisationUnitProjectContribution::getOrganisationUnit)
            .orElse(null);

        if (Objects.isNull(coordinator)) {
            index.setCoordinatorNameSr("");
            index.setCoordinatorNameSrSortable("");
            index.setCoordinatorNameOther("");
            index.setCoordinatorNameOtherSortable("");
            index.setCoordinatorId(null);
            return;
        }

        var srContent = new StringBuilder();
        var otherContent = new StringBuilder();

        multilingualContentService.buildLanguageStrings(srContent, otherContent,
            coordinator.getName(), true);

        if (srContent.isEmpty() && !otherContent.isEmpty()) {
            srContent.append(otherContent);
        } else if (!srContent.isEmpty() && otherContent.isEmpty()) {
            otherContent.append(srContent);
        }

        StringUtil.removeTrailingDelimiters(srContent, otherContent);

        index.setCoordinatorNameSr(
            !srContent.isEmpty() ? srContent.toString() : otherContent.toString());
        index.setCoordinatorNameSrSortable(index.getCoordinatorNameSr());
        index.setCoordinatorNameOther(
            !otherContent.isEmpty() ? otherContent.toString() : srContent.toString());
        index.setCoordinatorNameOtherSortable(index.getCoordinatorNameOther());
        index.setCoordinatorId(coordinator.getId());
    }

    private Query buildSimpleSearchQuery(List<String> tokens,
                                         LocalDate dateFrom,
                                         LocalDate dateTo,
                                         boolean onlyActive,
                                         boolean onlyWithoutContributions,
                                         List<ProjectStatus> allowedStatuses) {
        var minShouldMatch = (Objects.isNull(tokens) || tokens.isEmpty())
            ? 0
            : (int) Math.ceil(tokens.size() * 0.8);

        return BoolQuery.of(q -> q.must(mb -> mb.bool(b -> {
            if (Objects.nonNull(tokens) && !tokens.isEmpty()) {
                b.must(bq -> {
                    bq.bool(eq -> {
                        tokens.forEach(token -> {
                            if (token.startsWith("\"") && token.endsWith("\"")) {
                                eq.must(mp ->
                                    mp.bool(m -> m
                                        .should(sb -> sb.matchPhrase(
                                            mq -> mq.field("name_sr")
                                                .query(token.replace("\"", ""))))
                                        .should(sb -> sb.matchPhrase(
                                            mq -> mq.field("name_other")
                                                .query(token.replace("\"", ""))))
                                        .should(sb -> sb.matchPhrase(
                                            mq -> mq.field("coordinator_name_sr")
                                                .query(token.replace("\"", ""))))
                                        .should(sb -> sb.matchPhrase(
                                            mq -> mq.field("coordinator_name_other")
                                                .query(token.replace("\"", ""))))
                                    )
                                );
                            } else if (token.endsWith("*")) {
                                var wildcard = token.replace("*", "").replace(".", "");

                                eq.should(mp -> mp.bool(m -> m
                                    .should(sb -> sb.wildcard(
                                        mq -> mq.field("name_sr")
                                            .value(StringUtil.performSimpleLatinPreprocessing(
                                                wildcard) + "*")
                                            .caseInsensitive(true)))
                                    .should(sb -> sb.wildcard(
                                        mq -> mq.field("name_other")
                                            .value(wildcard + "*")
                                            .caseInsensitive(true)))
                                    .should(sb -> sb.wildcard(
                                        mq -> mq.field("coordinator_name_sr")
                                            .value(StringUtil.performSimpleLatinPreprocessing(
                                                wildcard) + "*")
                                            .caseInsensitive(true)))
                                    .should(sb -> sb.wildcard(
                                        mq -> mq.field("coordinator_name_other")
                                            .value(wildcard + "*")
                                            .caseInsensitive(true)))
                                ));
                            } else {
                                var wildcard = token + "*";

                                eq.should(mp -> mp.bool(m -> m
                                    .should(sb -> sb.wildcard(
                                        mq -> mq.field("name_sr")
                                            .value(
                                                StringUtil.performSimpleLatinPreprocessing(token) +
                                                    "*")
                                            .caseInsensitive(true)))
                                    .should(sb -> sb.wildcard(
                                        mq -> mq.field("name_other")
                                            .value(wildcard)
                                            .caseInsensitive(true)))
                                    .should(sb -> sb.match(
                                        mq -> mq.field("name_sr")
                                            .query(token)))
                                    .should(sb -> sb.match(
                                        mq -> mq.field("name_other")
                                            .query(token)))
                                    .should(sb -> sb.wildcard(
                                        mq -> mq.field("coordinator_name_sr")
                                            .value(
                                                StringUtil.performSimpleLatinPreprocessing(token) +
                                                    "*")
                                            .caseInsensitive(true)))
                                    .should(sb -> sb.wildcard(
                                        mq -> mq.field("coordinator_name_other")
                                            .value(wildcard)
                                            .caseInsensitive(true)))
                                    .should(sb -> sb.match(
                                        mq -> mq.field("coordinator_name_sr")
                                            .query(token)))
                                    .should(sb -> sb.match(
                                        mq -> mq.field("coordinator_name_other")
                                            .query(token)))
                                ));
                            }
                        });

                        return eq.minimumShouldMatch(Integer.toString(minShouldMatch));
                    });
                    return bq;
                });
            }

            if (Objects.nonNull(dateFrom) || Objects.nonNull(dateTo)) {
                b.must(sb -> sb.bool(dateBool -> {
                    if (Objects.nonNull(dateFrom)) {
                        dateBool.must(m -> m.range(r ->
                            r.field("date_from")
                                .gte(JsonData.of(dateFrom.toString()))
                        ));
                    }
                    if (Objects.nonNull(dateTo)) {
                        dateBool.must(m -> m.range(r ->
                            r.field("date_to")
                                .lte(JsonData.of(dateTo.toString()))
                        ));
                    }
                    return dateBool;
                }));
            }

            if (onlyActive) {
                var today = LocalDate.now().toString();
                b.must(sb -> sb.bool(activeBool -> activeBool
                    .must(m -> m.range(r -> r.field("date_from").lte(JsonData.of(today))))
                    .must(m -> m.range(r -> r.field("date_to").gte(JsonData.of(today))))
                ));
            }

            if (onlyWithoutContributions) {
                b.filter(sb -> sb.term(t -> t
                    .field("has_contributions")
                    .value(false)
                ));
            }

            if (Objects.nonNull(allowedStatuses) && !allowedStatuses.isEmpty()) {
                b.filter(sb -> sb.terms(t -> t
                    .field("status")
                    .terms(tv -> tv.value(
                        allowedStatuses.stream()
                            .map(status -> FieldValue.of(status.name()))
                            .toList()
                    ))
                ));
            }

            return b;
        })))._toQuery();
    }
}
