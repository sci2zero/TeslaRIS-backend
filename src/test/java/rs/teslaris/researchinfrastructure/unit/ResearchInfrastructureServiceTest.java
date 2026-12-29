package rs.teslaris.researchinfrastructure.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import jakarta.validation.ValidationException;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import rs.teslaris.core.applicationevent.ResearchInfrastructureDeletedEvent;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.commontypes.GeoLocationDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.dto.institution.OrganisationUnitAssociationConfigurationDTO;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.document.AffiliationStatement;
import rs.teslaris.core.model.document.DocumentFile;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.model.person.PersonName;
import rs.teslaris.core.model.person.PersonNameType;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.commontypes.ResearchAreaService;
import rs.teslaris.core.service.interfaces.commontypes.SearchService;
import rs.teslaris.core.service.interfaces.document.DocumentFileService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitAssociationConfigurationService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.util.exceptionhandling.exception.DateRangeException;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.util.institution.OrganisationUnitAssociationCalculator.Contribution;
import rs.teslaris.core.util.institution.OrganisationUnitAssociationCalculator.OrganisationUnitAssociation;
import rs.teslaris.core.util.institution.OrganisationUnitAssociationCalculator;
import rs.teslaris.researchinfrastructure.dto.OrganisationUnitResearchInfrastructureContributionDTO;
import rs.teslaris.researchinfrastructure.dto.OrganisationUnitResearchInfrastructureDTO;
import rs.teslaris.researchinfrastructure.dto.PersonResearchInfrastructureContributionDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureDTO;
import rs.teslaris.researchinfrastructure.indexmodel.ResearchInfrastructureIndex;
import rs.teslaris.researchinfrastructure.indexrepository.ResearchInfrastructureIndexRepository;
import rs.teslaris.researchinfrastructure.model.OrganisationUnitResearchInfrastructureContribution;
import rs.teslaris.researchinfrastructure.model.OrganisationUnitResearchInfrastructureContributionType;
import rs.teslaris.researchinfrastructure.model.PersonResearchInfrastructureContribution;
import rs.teslaris.researchinfrastructure.model.PersonResearchInfrastructureContributionType;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructure;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureAssociationPath;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureOperationalPeriod;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureOperationalStatus;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureRelation;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureRelationType;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureType;
import rs.teslaris.researchinfrastructure.repository.OrganisationUnitResearchInfrastructureContributionRepository;
import rs.teslaris.researchinfrastructure.repository.PersonResearchInfrastructureContributionRepository;
import rs.teslaris.researchinfrastructure.repository.ResearchInfrastructureRelationRepository;
import rs.teslaris.researchinfrastructure.repository.ResearchInfrastructureRepository;
import rs.teslaris.researchinfrastructure.repository.ResearchInfrastructureTypeRepository;
import rs.teslaris.researchinfrastructure.service.impl.ResearchInfrastructureServiceImpl;

@ExtendWith(MockitoExtension.class)
public class ResearchInfrastructureServiceTest {

    @Mock
    private ResearchInfrastructureRepository researchInfrastructureRepository;

    @Mock
    private ResearchInfrastructureTypeRepository researchInfrastructureTypeRepository;

    @Mock
    private ResearchInfrastructureRelationRepository researchInfrastructureRelationRepository;

    @Mock
    private ResearchInfrastructureIndexRepository researchInfrastructureIndexRepository;

    @Mock
    private MultilingualContentService multilingualContentService;

    @Mock
    private ResearchAreaService researchAreaService;

    @Mock
    private DocumentFileService documentFileService;

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    @Mock
    private SearchService<ResearchInfrastructureIndex> searchService;

    @Mock
    private OrganisationUnitAssociationCalculator organisationUnitAssociationCalculator;

    @Mock
    private OrganisationUnitAssociationConfigurationService associationConfigurationService;

    @Mock
    private OrganisationUnitService organisationUnitService;

    @Mock
    private OrganisationUnitResearchInfrastructureContributionRepository
        organisationUnitContributionRepository;

    @Mock
    private PersonResearchInfrastructureContributionRepository personContributionRepository;

    @InjectMocks
    private ResearchInfrastructureServiceImpl researchInfrastructureService;


    @BeforeEach
    void setUp() {
        lenient().when(organisationUnitAssociationCalculator.calculate(any(), any(), any(), any()))
            .thenReturn(new OrganisationUnitAssociation(Set.of(), Set.of(), Set.of(), Set.of()));
    }

    private static ResearchInfrastructureDTO dto(Set<Integer> typeIds) {
        var dto = new ResearchInfrastructureDTO();
        dto.setName(List.of(new MultilingualContentDTO(1, "EN", "Test microscope", 1)));
        dto.setKind(ResearchInfrastructureKind.EQUIPMENT);
        dto.setTypeIds(typeIds);
        return dto;
    }

    private static ResearchInfrastructure withFile(Integer fileId) {
        var file = new DocumentFile();
        file.setId(fileId);
        file.setServerFilename("file-" + fileId);
        var researchInfrastructure = new ResearchInfrastructure();
        researchInfrastructure.getFiles().add(file);
        return researchInfrastructure;
    }

    private static ResearchInfrastructureType type(Integer id, ResearchInfrastructureKind kind) {
        var type = new ResearchInfrastructureType();
        type.setId(id);
        type.setKind(kind);
        return type;
    }

    private static ResearchInfrastructure withKind(Integer id, ResearchInfrastructureKind kind) {
        var researchInfrastructure = new ResearchInfrastructure();
        researchInfrastructure.setId(id);
        researchInfrastructure.setKind(kind);
        return researchInfrastructure;
    }

    // Research infrastructure 1 (EQUIPMENT) is used to provide research infrastructure 2 (SERVICE).
    private void mockUsedToProvideRelation(Integer updatedId) {
        var relation = new ResearchInfrastructureRelation();
        relation.setRelationType(ResearchInfrastructureRelationType.USED_TO_PROVIDE);
        relation.setSourceResearchInfrastructure(
            withKind(1, ResearchInfrastructureKind.EQUIPMENT));
        relation.setTargetResearchInfrastructure(withKind(2, ResearchInfrastructureKind.SERVICE));

        when(researchInfrastructureRelationRepository.findAllByResearchInfrastructureId(updatedId))
            .thenReturn(List.of(relation));
        when(researchInfrastructureRepository.findById(updatedId))
            .thenReturn(Optional.of(updatedId == 1 ? relation.getSourceResearchInfrastructure() :
                relation.getTargetResearchInfrastructure()));
    }

    @Test
    void shouldCreateApprovedAndIndexedResearchInfrastructure() {
        var researchInfrastructureDTO = dto(Set.of(7));
        researchInfrastructureDTO.setUris(
            Set.of("https://example.org/microscope", "ftp://example.org/microscope"));
        when(researchInfrastructureTypeRepository.findAllById(Set.of(7)))
            .thenReturn(List.of(type(7, ResearchInfrastructureKind.EQUIPMENT)));
        when(researchAreaService.getResearchAreasByIds(anyList())).thenReturn(List.of());
        when(researchInfrastructureRepository.save(any()))
            .thenAnswer(invocation -> invocation.getArgument(0));

        var created =
            researchInfrastructureService.createResearchInfrastructure(researchInfrastructureDTO);

        assertEquals(ApproveStatus.APPROVED, created.getApproveStatus());
        assertEquals(Set.of("https://example.org/microscope"), created.getUris());
        assertEquals(1, created.getTypes().size());
        verify(researchInfrastructureIndexRepository).save(any(ResearchInfrastructureIndex.class));
    }

    @Test
    void shouldIndexLocationAddresses() {
        var researchInfrastructureDTO = dto(Set.of());
        researchInfrastructureDTO.setLocations(List.of(
            new GeoLocationDTO(19.85, 45.25, "Test Street 1, Test City"),
            new GeoLocationDTO(19.84, 45.24, null)));
        when(researchAreaService.getResearchAreasByIds(anyList())).thenReturn(List.of());
        when(researchInfrastructureRepository.save(any()))
            .thenAnswer(invocation -> invocation.getArgument(0));

        researchInfrastructureService.createResearchInfrastructure(researchInfrastructureDTO);

        var index = ArgumentCaptor.forClass(ResearchInfrastructureIndex.class);
        verify(researchInfrastructureIndexRepository).save(index.capture());
        assertEquals("Test Street 1, Test City", index.getValue().getLocation());
    }

    @Test
    void shouldIndexAssociationsFromContributionPeriodsOnly() {
        var person = new Person();
        person.setId(11);
        var institution = new OrganisationUnit();
        institution.setId(33);
        var personContribution = new PersonResearchInfrastructureContribution();
        personContribution.setPerson(person);
        personContribution.getInstitutions().add(institution);
        personContribution.setDateFrom(new FlexibleDate(2021, 1, 1));

        var owner = new OrganisationUnit();
        owner.setId(22);
        var organisationContribution = new OrganisationUnitResearchInfrastructureContribution();
        organisationContribution.setOrganisationUnit(owner);

        var researchInfrastructure = new ResearchInfrastructure();
        researchInfrastructure.getPersons().add(personContribution);
        researchInfrastructure.getOrganisations().add(organisationContribution);

        when(researchInfrastructureRepository.findAll(any(Pageable.class))).thenReturn(
            new PageImpl<>(List.of(researchInfrastructure)));
        when(organisationUnitAssociationCalculator.calculate(any(), any(), any(), any()))
            .thenReturn(new OrganisationUnitAssociation(Set.of(22, 1), Set.of(33), Set.of(44),
                Set.of(55)));

        researchInfrastructureService.reindexResearchInfrastructures();

        var contributions = ArgumentCaptor.forClass(Collection.class);
        verify(organisationUnitAssociationCalculator).calculate(eq(List.of(22)),
            contributions.capture(), isNull(), isNull());
        assertEquals(List.of(new Contribution(11, Set.of(33), new FlexibleDate(2021, 1, 1), null)),
            List.copyOf(contributions.getValue()));

        var index = ArgumentCaptor.forClass(ResearchInfrastructureIndex.class);
        verify(researchInfrastructureIndexRepository).save(index.capture());
        assertEquals(Set.of(22, 1), Set.copyOf(index.getValue().getOrganisationUnitIdsDirect()));
        assertEquals(List.of(33), index.getValue().getOrganisationUnitIdsSpecified());
        assertEquals(List.of(44),
            index.getValue().getOrganisationUnitIdsEmploymentDuringContribution());
        assertEquals(List.of(55), index.getValue().getOrganisationUnitIdsActive());
    }

    @Test
    void shouldCalculateAssociationOfResearchInfrastructure() {
        var owner = new OrganisationUnit();
        owner.setId(22);
        var organisationContribution = new OrganisationUnitResearchInfrastructureContribution();
        organisationContribution.setOrganisationUnit(owner);
        var researchInfrastructure = new ResearchInfrastructure();
        researchInfrastructure.getOrganisations().add(organisationContribution);
        var association =
            new OrganisationUnitAssociation(Set.of(22), Set.of(), Set.of(), Set.of());

        when(researchInfrastructureRepository.findById(5))
            .thenReturn(Optional.of(researchInfrastructure));
        when(organisationUnitAssociationCalculator.calculate(eq(List.of(22)), any(), isNull(),
            isNull())).thenReturn(association);

        assertEquals(association, researchInfrastructureService.calculateAssociation(5));
    }

    @Test
    void shouldCalculateAssociationOfResearchInfrastructureBeingCreated() {
        var organisationContribution = new OrganisationUnitResearchInfrastructureContributionDTO();
        organisationContribution.setOrganisationUnitId(22);
        var externalOrganisationContribution =
            new OrganisationUnitResearchInfrastructureContributionDTO();
        var personContribution = new PersonResearchInfrastructureContributionDTO();
        personContribution.setPersonId(10);
        personContribution.setInstitutionIds(List.of(31));
        var externalPersonContribution = new PersonResearchInfrastructureContributionDTO();
        var researchInfrastructureDTO = new ResearchInfrastructureDTO();
        researchInfrastructureDTO.getOrganisations()
            .addAll(List.of(organisationContribution, externalOrganisationContribution));
        researchInfrastructureDTO.getPersons()
            .addAll(List.of(personContribution, externalPersonContribution));
        var association =
            new OrganisationUnitAssociation(Set.of(22), Set.of(31), Set.of(), Set.of());

        when(organisationUnitAssociationCalculator.calculate(eq(List.of(22)),
            eq(List.of(new Contribution(10, Set.of(31), null, null),
                new Contribution(null, Set.of(), null, null))), isNull(), isNull()))
            .thenReturn(association);

        assertEquals(association,
            researchInfrastructureService.calculateAssociation(researchInfrastructureDTO));
        verify(researchInfrastructureRepository, never()).findById(any());
    }

    @Test
    void shouldRefreshExistingIndexOfResearchInfrastructure() {
        var researchInfrastructure = new ResearchInfrastructure();
        researchInfrastructure.setId(5);
        var existingIndex = new ResearchInfrastructureIndex();
        when(researchInfrastructureRepository.findById(5))
            .thenReturn(Optional.of(researchInfrastructure));
        when(researchInfrastructureIndexRepository.findResearchInfrastructureIndexByDatabaseId(5))
            .thenReturn(Optional.of(existingIndex));

        researchInfrastructureService.refreshResearchInfrastructureIndex(5);

        verify(researchInfrastructureIndexRepository).save(existingIndex);
        assertEquals(5, existingIndex.getDatabaseId());
    }

    @Test
    void shouldIndexNamesOfContributingOrganisationUnits() {
        var ownerName = new MultiLingualContent(null, "Test Faculty", 1);
        var owner = new OrganisationUnit();
        owner.setName(Set.of(ownerName));
        var ownerContribution = new OrganisationUnitResearchInfrastructureContribution();
        ownerContribution.setOrganisationUnit(owner);
        var externalName = new MultiLingualContent(null, "External Institute", 1);
        var externalContribution = new OrganisationUnitResearchInfrastructureContribution();
        externalContribution.setDisplayOrganisationUnit(Set.of(externalName));
        var researchInfrastructure = new ResearchInfrastructure();
        researchInfrastructure.setId(5);
        researchInfrastructure.getOrganisations()
            .addAll(List.of(ownerContribution, externalContribution));
        when(researchInfrastructureRepository.findById(5))
            .thenReturn(Optional.of(researchInfrastructure));
        when(researchInfrastructureIndexRepository.findResearchInfrastructureIndexByDatabaseId(5))
            .thenReturn(Optional.of(new ResearchInfrastructureIndex()));

        researchInfrastructureService.refreshResearchInfrastructureIndex(5);

        verify(multilingualContentService).buildLanguageStrings(any(), any(),
            eq(Set.of(ownerName, externalName)), eq(true));
    }

    @Test
    void shouldReindexAllResearchInfrastructures() {
        when(researchInfrastructureRepository.findAll(any(Pageable.class))).thenReturn(
            new PageImpl<>(List.of(new ResearchInfrastructure(), new ResearchInfrastructure())));

        researchInfrastructureService.reindexResearchInfrastructures();

        verify(researchInfrastructureIndexRepository).deleteAll();
        verify(researchInfrastructureIndexRepository, times(2))
            .save(any(ResearchInfrastructureIndex.class));
    }

    @Test
    void shouldFindResearchInfrastructuresWhenSearchingWithSimpleQuery() {
        when(searchService.runQuery(any(), any(), any(), any())).thenReturn(
            new PageImpl<>(List.of(new ResearchInfrastructureIndex())));

        var result = researchInfrastructureService.searchResearchInfrastructures(
            List.of("microscope"), List.of(ResearchInfrastructureKind.EQUIPMENT), List.of(7),
            PageRequest.of(0, 10));

        assertEquals(1L, result.getTotalElements());
    }

    private String findForOrganisationUnit(
        OrganisationUnitAssociationConfigurationDTO configuration, boolean includeIndirect) {
        var pageable = PageRequest.of(0, 10);
        when(associationConfigurationService.readConfigurationForOrganisationUnit(3))
            .thenReturn(configuration);
        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(3))
            .thenReturn(List.of(3, 4));
        when(searchService.runQuery(any(), eq(pageable), eq(ResearchInfrastructureIndex.class),
            eq("research_infrastructure"))).thenReturn(Page.empty());

        researchInfrastructureService.findResearchInfrastructuresForOrganisationUnit(3,
            includeIndirect, pageable);

        var query = ArgumentCaptor.forClass(Query.class);
        verify(searchService).runQuery(query.capture(), eq(pageable),
            eq(ResearchInfrastructureIndex.class), eq("research_infrastructure"));
        return query.getValue().toString();
    }

    @Test
    void shouldReturnNoResearchInfrastructuresForOrganisationUnitWhenTheyAreHidden() {
        when(associationConfigurationService.readConfigurationForOrganisationUnit(3))
            .thenReturn(new OrganisationUnitAssociationConfigurationDTO(true, true, false, true,
                true, true));

        var result = researchInfrastructureService.findResearchInfrastructuresForOrganisationUnit(
            3, true, PageRequest.of(0, 10));

        assertTrue(result.isEmpty());
        verify(searchService, never()).runQuery(any(), any(), any(), any());
    }

    @Test
    void shouldSearchOnlyDirectAssociationsWithoutIndirectOption() {
        var query = findForOrganisationUnit(
            new OrganisationUnitAssociationConfigurationDTO(true, true, true, true, true, true),
            false);

        assertTrue(query.contains("organisation_unit_ids_direct"));
        assertFalse(query.contains("organisation_unit_ids_specified"));
        assertFalse(query.contains("organisation_unit_ids_employment_during_contribution"));
        assertFalse(query.contains("organisation_unit_ids_active"));
    }

    @Test
    void shouldAddEnabledCriteriaWithIndirectOption() {
        var query = findForOrganisationUnit(
            new OrganisationUnitAssociationConfigurationDTO(true, true, true, true, false, true),
            true);

        assertTrue(query.contains("organisation_unit_ids_direct"));
        assertTrue(query.contains("organisation_unit_ids_specified"));
        assertFalse(query.contains("organisation_unit_ids_employment_during_contribution"));
        assertTrue(query.contains("organisation_unit_ids_active"));
    }

    private ResearchInfrastructureIndex associatedIndex(List<Integer> direct,
                                                       List<Integer> specified,
                                                       List<Integer> active) {
        var index = new ResearchInfrastructureIndex();
        index.setOrganisationUnitIdsDirect(direct);
        index.setOrganisationUnitIdsSpecified(specified);
        index.setOrganisationUnitIdsActive(active);
        return index;
    }

    private OrganisationUnitResearchInfrastructureDTO findSingleForOrganisationUnit(
        ResearchInfrastructureIndex index,
        OrganisationUnitAssociationConfigurationDTO configuration, boolean includeIndirect) {
        when(associationConfigurationService.readConfigurationForOrganisationUnit(3))
            .thenReturn(configuration);
        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(3))
            .thenReturn(List.of(3, 4));
        when(searchService.runQuery(any(), any(), eq(ResearchInfrastructureIndex.class),
            eq("research_infrastructure"))).thenReturn(new PageImpl<>(List.of(index)));

        return researchInfrastructureService.findResearchInfrastructuresForOrganisationUnit(3,
            includeIndirect, PageRequest.of(0, 10)).getContent().getFirst();
    }

    private ResearchInfrastructureAssociationPath findAssociationPath(
        ResearchInfrastructureIndex index,
        OrganisationUnitAssociationConfigurationDTO configuration, boolean includeIndirect) {
        return findSingleForOrganisationUnit(index, configuration, includeIndirect)
            .getAssociationPath();
    }

    private static PersonResearchInfrastructureContribution personContribution(
        Integer researchInfrastructureId, Integer personId) {
        var person = new Person();
        person.setId(personId);

        var affiliation = new AffiliationStatement();
        affiliation.setDisplayPersonName(
            new PersonName("Ivan", "", "Mrsulja", null, null, PersonNameType.CITATION_NAME));

        var researchInfrastructure = new ResearchInfrastructure();
        researchInfrastructure.setId(researchInfrastructureId);

        var contribution = new PersonResearchInfrastructureContribution();
        contribution.setPerson(person);
        contribution.setAffiliationStatement(affiliation);
        contribution.setContributionType(PersonResearchInfrastructureContributionType.OPERATOR);
        contribution.setResearchInfrastructure(researchInfrastructure);
        return contribution;
    }

    private void mockPersonAssociation(Integer personId,
                                       OrganisationUnitAssociation association) {
        when(organisationUnitAssociationCalculator.calculate(eq(List.of()),
            eq(List.of(new Contribution(personId, Set.of(), null, null))), isNull(), isNull()))
            .thenReturn(association);
    }

    @Test
    void shouldReturnDirectContributionsOfOrganisationUnitAndSubunits() {
        // given
        var index = associatedIndex(List.of(4), List.of(), List.of());
        index.setDatabaseId(10);

        var researchInfrastructure = new ResearchInfrastructure();
        researchInfrastructure.setId(10);
        var organisationUnit = new OrganisationUnit();
        organisationUnit.setId(4);
        var contribution = new OrganisationUnitResearchInfrastructureContribution();
        contribution.setOrganisationUnit(organisationUnit);
        contribution.setContributionType(
            OrganisationUnitResearchInfrastructureContributionType.OWNER);
        contribution.setResearchInfrastructure(researchInfrastructure);

        when(organisationUnitContributionRepository
            .findAllByResearchInfrastructureIdInAndOrganisationUnitIdInOrderByOrderNumberAsc(
                List.of(10), Set.of(3, 4)))
            .thenReturn(List.of(contribution));

        // when
        var result = findSingleForOrganisationUnit(index,
            new OrganisationUnitAssociationConfigurationDTO(true, true, true, true, true, true),
            false);

        // then
        assertEquals(1, result.getDirectContributions().size());
        assertEquals(4, result.getDirectContributions().getFirst().getOrganisationUnitId());
        assertEquals(OrganisationUnitResearchInfrastructureContributionType.OWNER,
            result.getDirectContributions().getFirst().getContributionType());
    }

    @Test
    void shouldReturnOnlyPersonContributionsAssociatingResearchInfrastructure() {
        // given
        var index = associatedIndex(List.of(), List.of(), List.of(3));
        index.setDatabaseId(10);

        when(personContributionRepository
            .findAllByResearchInfrastructureIdInOrderByOrderNumberAsc(List.of(10)))
            .thenReturn(List.of(personContribution(10, 5), personContribution(10, 6)));
        mockPersonAssociation(5,
            new OrganisationUnitAssociation(Set.of(), Set.of(), Set.of(), Set.of(3)));
        mockPersonAssociation(6,
            new OrganisationUnitAssociation(Set.of(), Set.of(), Set.of(), Set.of(9)));

        // when
        var result = findSingleForOrganisationUnit(index,
            new OrganisationUnitAssociationConfigurationDTO(true, true, true, true, true, true),
            true);

        // then
        assertEquals(1, result.getPersonContributions().size());
        assertEquals(5, result.getPersonContributions().getFirst().getPersonId());
        assertEquals(PersonResearchInfrastructureContributionType.OPERATOR,
            result.getPersonContributions().getFirst().getContributionType());
    }

    @Test
    void shouldIgnorePersonContributionMatchingOnlyDisabledCriterion() {
        // given
        var index = associatedIndex(List.of(3), List.of(), List.of(3));
        index.setDatabaseId(10);

        when(personContributionRepository
            .findAllByResearchInfrastructureIdInOrderByOrderNumberAsc(List.of(10)))
            .thenReturn(List.of(personContribution(10, 5)));
        mockPersonAssociation(5,
            new OrganisationUnitAssociation(Set.of(), Set.of(), Set.of(), Set.of(3)));

        // when
        var result = findSingleForOrganisationUnit(index,
            new OrganisationUnitAssociationConfigurationDTO(true, true, true, true, true, false),
            true);

        // then
        assertTrue(result.getPersonContributions().isEmpty());
    }

    @Test
    void shouldNotReturnPersonContributionsWithoutIndirectOption() {
        // given
        var index = associatedIndex(List.of(3), List.of(3), List.of(3));
        index.setDatabaseId(10);

        // when
        var result = findSingleForOrganisationUnit(index,
            new OrganisationUnitAssociationConfigurationDTO(true, true, true, true, true, true),
            false);

        // then
        assertTrue(result.getPersonContributions().isEmpty());
        verify(personContributionRepository, never())
            .findAllByResearchInfrastructureIdInOrderByOrderNumberAsc(any());
    }

    @Test
    void shouldMarkResearchInfrastructureAsDirectWhenOnlyDirectlyLinked() {
        // given
        var index = associatedIndex(List.of(4), List.of(), List.of(9));

        // when
        var path = findAssociationPath(index,
            new OrganisationUnitAssociationConfigurationDTO(true, true, true, true, true, true),
            true);

        // then
        assertEquals(ResearchInfrastructureAssociationPath.DIRECT, path);
    }

    @Test
    void shouldMarkResearchInfrastructureAsViaPersonsWhenOnlyLinkedThroughPersons() {
        // given
        var index = associatedIndex(List.of(9), List.of(), List.of(3));

        // when
        var path = findAssociationPath(index,
            new OrganisationUnitAssociationConfigurationDTO(true, true, true, true, true, true),
            true);

        // then
        assertEquals(ResearchInfrastructureAssociationPath.VIA_PERSONS, path);
    }

    @Test
    void shouldMarkResearchInfrastructureAsBothWhenLinkedDirectlyAndThroughPersons() {
        // given
        var index = associatedIndex(List.of(3), List.of(4), List.of());

        // when
        var path = findAssociationPath(index,
            new OrganisationUnitAssociationConfigurationDTO(true, true, true, true, true, true),
            true);

        // then
        assertEquals(ResearchInfrastructureAssociationPath.BOTH, path);
    }

    @Test
    void shouldIgnoreDisabledCriterionWhenMarkingAssociationPath() {
        // given
        var index = associatedIndex(List.of(3), List.of(), List.of(3));

        // when
        var path = findAssociationPath(index,
            new OrganisationUnitAssociationConfigurationDTO(true, true, true, true, true, false),
            true);

        // then
        assertEquals(ResearchInfrastructureAssociationPath.DIRECT, path);
    }

    @Test
    void shouldMarkResearchInfrastructureAsDirectWithoutIndirectOption() {
        // given
        var index = associatedIndex(List.of(3), List.of(3), List.of(3));

        // when
        var path = findAssociationPath(index,
            new OrganisationUnitAssociationConfigurationDTO(true, true, true, true, true, true),
            false);

        // then
        assertEquals(ResearchInfrastructureAssociationPath.DIRECT, path);
    }

    @Test
    void shouldRejectTypeOfAnotherKind() {
        when(researchInfrastructureTypeRepository.findAllById(Set.of(7)))
            .thenReturn(List.of(type(7, ResearchInfrastructureKind.FACILITY)));

        assertThrows(ValidationException.class,
            () -> researchInfrastructureService.createResearchInfrastructure(dto(Set.of(7))));
        verify(researchInfrastructureRepository, never()).save(any());
    }

    @Test
    void shouldRejectKindChangeIncompatibleWithOperationalPeriods() {
        var researchInfrastructure = new ResearchInfrastructure();
        researchInfrastructure.setKind(ResearchInfrastructureKind.EQUIPMENT);
        var period = new ResearchInfrastructureOperationalPeriod();
        period.setStatus(ResearchInfrastructureOperationalStatus.UNDER_MAINTENANCE);
        researchInfrastructure.getOperationalPeriods().add(period);
        var serviceDTO = dto(Set.of());
        serviceDTO.setKind(ResearchInfrastructureKind.SERVICE);
        when(researchInfrastructureRepository.findById(1))
            .thenReturn(Optional.of(researchInfrastructure));

        assertThrows(ValidationException.class,
            () -> researchInfrastructureService.updateResearchInfrastructure(1, serviceDTO));
    }

    @Test
    void shouldRejectKindChangeIncompatibleWithOutgoingRelation() {
        mockUsedToProvideRelation(1);
        var serviceDTO = dto(Set.of());
        serviceDTO.setKind(ResearchInfrastructureKind.SERVICE);

        var exception = assertThrows(ValidationException.class,
            () -> researchInfrastructureService.updateResearchInfrastructure(1, serviceDTO));

        assertEquals("researchInfrastructureKindIncompatibleWithRelationsMessage",
            exception.getMessage());
        verify(researchInfrastructureRepository, never()).save(any());
    }

    @Test
    void shouldRejectKindChangeIncompatibleWithIncomingRelation() {
        mockUsedToProvideRelation(2);

        var exception = assertThrows(ValidationException.class,
            () -> researchInfrastructureService.updateResearchInfrastructure(2, dto(Set.of())));

        assertEquals("researchInfrastructureKindIncompatibleWithRelationsMessage",
            exception.getMessage());
        verify(researchInfrastructureRepository, never()).save(any());
    }

    @Test
    void shouldAllowKindChangeCompatibleWithRelations() {
        mockUsedToProvideRelation(1);
        when(researchInfrastructureRepository.save(any()))
            .thenAnswer(invocation -> invocation.getArgument(0));
        var facilityDTO = dto(Set.of());
        facilityDTO.setKind(ResearchInfrastructureKind.FACILITY);

        researchInfrastructureService.updateResearchInfrastructure(1, facilityDTO);

        verify(researchInfrastructureRepository).save(any());
    }

    @Test
    void shouldRejectMissingType() {
        when(researchInfrastructureTypeRepository.findAllById(Set.of(7, 8)))
            .thenReturn(List.of(type(7, ResearchInfrastructureKind.EQUIPMENT)));

        assertThrows(NotFoundException.class,
            () -> researchInfrastructureService.createResearchInfrastructure(dto(Set.of(7, 8))));
    }

    @Test
    void shouldRejectDecommissioningBeforeCommissioning() {
        var researchInfrastructureDTO = dto(Set.of());
        researchInfrastructureDTO.setDateCommissioned(new FlexibleDateDTO(2020, 5, null, null));
        researchInfrastructureDTO.setDateDecommissioned(new FlexibleDateDTO(2020, 3, null, null));

        assertThrows(DateRangeException.class,
            () -> researchInfrastructureService.createResearchInfrastructure(
                researchInfrastructureDTO));
    }

    @Test
    void shouldAcceptDecommissioningKnownOnlyByYear() {
        var researchInfrastructureDTO = dto(Set.of());
        researchInfrastructureDTO.setDateCommissioned(new FlexibleDateDTO(2020, 5, 10, null));
        researchInfrastructureDTO.setDateDecommissioned(new FlexibleDateDTO(2020, null, null, null));
        when(researchInfrastructureTypeRepository.findAllById(Set.of())).thenReturn(List.of());
        when(researchAreaService.getResearchAreasByIds(anyList())).thenReturn(List.of());
        when(researchInfrastructureRepository.save(any()))
            .thenAnswer(invocation -> invocation.getArgument(0));

        var created =
            researchInfrastructureService.createResearchInfrastructure(researchInfrastructureDTO);

        assertEquals(2020, created.getDateDecommissioned().getYear());
    }

    @Test
    void shouldSoftDeleteResearchInfrastructureAndItsIndex() {
        var researchInfrastructure = new ResearchInfrastructure();
        var index = new ResearchInfrastructureIndex();
        when(researchInfrastructureRepository.findById(1))
            .thenReturn(Optional.of(researchInfrastructure));
        when(researchInfrastructureIndexRepository.findResearchInfrastructureIndexByDatabaseId(1))
            .thenReturn(Optional.of(index));

        researchInfrastructureService.deleteResearchInfrastructure(1);

        assertEquals(true, researchInfrastructure.getDeleted());
        verify(researchInfrastructureIndexRepository).delete(index);
        verify(applicationEventPublisher).publishEvent(new ResearchInfrastructureDeletedEvent(1));
    }

    @Test
    void shouldAddFile() {
        var file = new DocumentFileDTO();
        var documentFile = new DocumentFile();
        documentFile.setId(5);
        var researchInfrastructure = new ResearchInfrastructure();
        when(researchInfrastructureRepository.findById(1))
            .thenReturn(Optional.of(researchInfrastructure));
        when(documentFileService.saveNewDocument(file, false)).thenReturn(documentFile);

        var response = researchInfrastructureService.addFile(1, file);

        assertEquals(5, response.getId());
        assertEquals(Set.of(documentFile), researchInfrastructure.getFiles());
    }

    @Test
    void shouldUpdateOwnFile() {
        var file = new DocumentFileDTO();
        file.setId(5);
        var response = new DocumentFileResponseDTO();
        when(researchInfrastructureRepository.findById(1)).thenReturn(Optional.of(withFile(5)));
        when(documentFileService.editDocumentFile(file, false)).thenReturn(response);

        assertEquals(response, researchInfrastructureService.updateFile(1, file));
    }

    @Test
    void shouldRejectUpdatingFileOfAnotherResearchInfrastructure() {
        var file = new DocumentFileDTO();
        file.setId(6);
        when(researchInfrastructureRepository.findById(1)).thenReturn(Optional.of(withFile(5)));

        assertThrows(NotFoundException.class,
            () -> researchInfrastructureService.updateFile(1, file));
        verify(documentFileService, never()).editDocumentFile(any(), any());
    }

    @Test
    void shouldDeleteOwnFile() {
        var researchInfrastructure = withFile(5);
        when(researchInfrastructureRepository.findById(1))
            .thenReturn(Optional.of(researchInfrastructure));

        researchInfrastructureService.deleteFile(1, 5);

        assertEquals(Set.of(), researchInfrastructure.getFiles());
        verify(documentFileService).deleteDocumentFile("file-5");
    }

    @Test
    void shouldRejectDeletingFileOfAnotherResearchInfrastructure() {
        when(researchInfrastructureRepository.findById(1)).thenReturn(Optional.of(withFile(5)));

        assertThrows(NotFoundException.class,
            () -> researchInfrastructureService.deleteFile(1, 6));
        verify(documentFileService, never()).deleteDocumentFile(any());
    }
}
