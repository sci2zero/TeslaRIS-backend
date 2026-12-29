package rs.teslaris.researchinfrastructure.service.impl;

import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch._types.query_dsl.TermsQuery;
import jakarta.validation.ValidationException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.applicationevent.ResearchInfrastructureDeletedEvent;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.commontypes.GeoLocationConverter;
import rs.teslaris.core.converter.document.DocumentFileConverter;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.GeoLocation;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.document.DocumentFile;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.service.impl.JPAServiceImpl;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.commontypes.ResearchAreaService;
import rs.teslaris.core.service.interfaces.commontypes.SearchService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitAssociationConfigurationService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.document.DocumentFileService;
import rs.teslaris.core.util.exceptionhandling.exception.DateRangeException;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.core.util.functional.FunctionalUtil;
import rs.teslaris.core.util.institution.OrganisationUnitAssociationCalculator;
import rs.teslaris.core.util.institution.OrganisationUnitAssociationCalculator.Contribution;
import rs.teslaris.core.util.institution.OrganisationUnitAssociationCalculator.OrganisationUnitAssociation;
import rs.teslaris.core.util.persistence.IdentifierUtil;
import rs.teslaris.core.util.search.StringUtil;
import rs.teslaris.core.util.visibility.PublicVisibility;
import rs.teslaris.core.util.visibility.PublicVisibilityQueries;
import rs.teslaris.researchinfrastructure.converter.OrganisationUnitResearchInfrastructureContributionConverter;
import rs.teslaris.researchinfrastructure.converter.PersonResearchInfrastructureContributionConverter;
import rs.teslaris.researchinfrastructure.converter.ResearchInfrastructureConverter;
import rs.teslaris.researchinfrastructure.dto.OrganisationUnitResearchInfrastructureContributionDTO;
import rs.teslaris.researchinfrastructure.dto.OrganisationUnitResearchInfrastructureDTO;
import rs.teslaris.researchinfrastructure.dto.PersonResearchInfrastructureContributionDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureResponseDTO;
import rs.teslaris.researchinfrastructure.indexmodel.ResearchInfrastructureIndex;
import rs.teslaris.researchinfrastructure.indexrepository.ResearchInfrastructureIndexRepository;
import rs.teslaris.researchinfrastructure.model.PersonResearchInfrastructureContribution;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructure;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureAssociationPath;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureType;
import rs.teslaris.researchinfrastructure.repository.OrganisationUnitResearchInfrastructureContributionRepository;
import rs.teslaris.researchinfrastructure.repository.PersonResearchInfrastructureContributionRepository;
import rs.teslaris.researchinfrastructure.repository.ResearchInfrastructureRelationRepository;
import rs.teslaris.researchinfrastructure.repository.ResearchInfrastructureRepository;
import rs.teslaris.researchinfrastructure.repository.ResearchInfrastructureTypeRepository;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureService;

@Service
@RequiredArgsConstructor
@Transactional
@Traceable
public class ResearchInfrastructureServiceImpl extends JPAServiceImpl<ResearchInfrastructure>
    implements ResearchInfrastructureService {

    private final ResearchInfrastructureRepository researchInfrastructureRepository;

    private final ResearchInfrastructureTypeRepository researchInfrastructureTypeRepository;

    private final ResearchInfrastructureRelationRepository
        researchInfrastructureRelationRepository;

    private final ResearchInfrastructureIndexRepository researchInfrastructureIndexRepository;

    private final MultilingualContentService multilingualContentService;

    private final ResearchAreaService researchAreaService;

    private final DocumentFileService documentFileService;

    private final ApplicationEventPublisher applicationEventPublisher;

    private final SearchService<ResearchInfrastructureIndex> searchService;

    private final OrganisationUnitAssociationCalculator organisationUnitAssociationCalculator;

    private final OrganisationUnitAssociationConfigurationService associationConfigurationService;

    private final OrganisationUnitService organisationUnitService;

    private final OrganisationUnitResearchInfrastructureContributionRepository
        organisationUnitContributionRepository;

    private final PersonResearchInfrastructureContributionRepository personContributionRepository;


    @Override
    protected JpaRepository<ResearchInfrastructure, Integer> getEntityRepository() {
        return researchInfrastructureRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public ResearchInfrastructureResponseDTO readResearchInfrastructure(
        Integer researchInfrastructureId) {
        return ResearchInfrastructureConverter.toResponseDTO(findOne(researchInfrastructureId));
    }

    @Override
    public ResearchInfrastructure createResearchInfrastructure(
        ResearchInfrastructureDTO researchInfrastructureDTO) {
        var researchInfrastructure = new ResearchInfrastructure();
        setCommonFields(researchInfrastructure, researchInfrastructureDTO);
        researchInfrastructure.setApproveStatus(ApproveStatus.APPROVED);

        var saved = save(researchInfrastructure);
        indexResearchInfrastructure(saved, new ResearchInfrastructureIndex());

        return saved;
    }

    @Override
    public void updateResearchInfrastructure(Integer researchInfrastructureId,
                                             ResearchInfrastructureDTO researchInfrastructureDTO) {
        var researchInfrastructure = findOne(researchInfrastructureId);
        checkRelationsAllowKind(researchInfrastructureId, researchInfrastructureDTO.getKind());
        clearCommonFields(researchInfrastructure);
        setCommonFields(researchInfrastructure, researchInfrastructureDTO);

        var saved = save(researchInfrastructure);
        indexResearchInfrastructure(saved,
            researchInfrastructureIndexRepository
                .findResearchInfrastructureIndexByDatabaseId(researchInfrastructureId)
                .orElse(new ResearchInfrastructureIndex()));
    }

    @Override
    public Page<ResearchInfrastructureIndex> searchResearchInfrastructures(
        List<String> tokens, List<ResearchInfrastructureKind> kinds, List<Integer> typeIds,
        Pageable pageable) {
        return searchService.runQuery(
            PublicVisibilityQueries.restrictForAnonymous(
                buildSimpleSearchQuery(tokens, kinds, typeIds)),
            pageable, ResearchInfrastructureIndex.class, "research_infrastructure");
    }

    @Override
    public Page<OrganisationUnitResearchInfrastructureDTO>
    findResearchInfrastructuresForOrganisationUnit(
        Integer organisationUnitId, boolean includeIndirect, Pageable pageable) {
        var configuration =
            associationConfigurationService.readConfigurationForOrganisationUnit(
                organisationUnitId);

        if (!configuration.showResearchInfrastructure()) {
            return Page.empty(pageable);
        }

        var indirectFields =
            new LinkedHashMap<String, Function<ResearchInfrastructureIndex, List<Integer>>>();
        var personCriteria = new ArrayList<Function<OrganisationUnitAssociation, Set<Integer>>>();

        if (includeIndirect) {
            if (configuration.includeBySpecifiedAffiliation()) {
                indirectFields.put("organisation_unit_ids_specified",
                    ResearchInfrastructureIndex::getOrganisationUnitIdsSpecified);
                personCriteria.add(OrganisationUnitAssociation::specified);
            }

            if (configuration.includeByEmploymentDuringContribution()) {
                indirectFields.put("organisation_unit_ids_employment_during_contribution",
                    index -> index.getOrganisationUnitIdsEmploymentDuringContribution());
                personCriteria.add(OrganisationUnitAssociation::employmentDuringContribution);
            }

            if (configuration.includeByCurrentEmployment()) {
                indirectFields.put("organisation_unit_ids_active",
                    ResearchInfrastructureIndex::getOrganisationUnitIdsActive);
                personCriteria.add(OrganisationUnitAssociation::currentEmployment);
            }
        }

        var associationFields = new ArrayList<>(List.of("organisation_unit_ids_direct"));
        associationFields.addAll(indirectFields.keySet());

        var subHierarchyIds = new HashSet<>(
            organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(organisationUnitId));
        var organisationUnitIds = subHierarchyIds.stream()
            .map(String::valueOf)
            .map(FieldValue::of)
            .toList();

        var associationQuery = BoolQuery.of(bq -> {
            associationFields.forEach(field -> bq.should(TermsQuery.of(t -> t
                .field(field)
                .terms(v -> v.value(organisationUnitIds))
            )._toQuery()));
            return bq.minimumShouldMatch("1");
        })._toQuery();

        var page = searchService.runQuery(
            PublicVisibilityQueries.restrictForAnonymous(associationQuery),
            pageable, ResearchInfrastructureIndex.class, "research_infrastructure");
        var directContributions =
            findDirectContributions(page.getContent(), subHierarchyIds);
        var personContributions =
            findAssociatedPersonContributions(page.getContent(), personCriteria, subHierarchyIds);

        return page.map(index -> new OrganisationUnitResearchInfrastructureDTO(index,
            resolveAssociationPath(index, indirectFields.values(), subHierarchyIds),
            directContributions.getOrDefault(index.getDatabaseId(), List.of()),
            personContributions.getOrDefault(index.getDatabaseId(), List.of())));
    }

    private Map<Integer, List<PersonResearchInfrastructureContributionDTO>>
    findAssociatedPersonContributions(
        List<ResearchInfrastructureIndex> indexes,
        List<Function<OrganisationUnitAssociation, Set<Integer>>> personCriteria,
        Set<Integer> subHierarchyIds) {
        var researchInfrastructureIds = indexes.stream()
            .map(ResearchInfrastructureIndex::getDatabaseId)
            .filter(Objects::nonNull)
            .toList();

        if (personCriteria.isEmpty() || researchInfrastructureIds.isEmpty()) {
            return new HashMap<>();
        }

        return personContributionRepository
            .findAllByResearchInfrastructureIdInOrderByOrderNumberAsc(researchInfrastructureIds)
            .stream()
            .filter(contribution -> {
                var association = organisationUnitAssociationCalculator.calculate(List.of(),
                    List.of(toAssociationContribution(contribution)), null, null);
                return personCriteria.stream()
                    .flatMap(criterion -> criterion.apply(association).stream())
                    .anyMatch(subHierarchyIds::contains);
            })
            .collect(Collectors.groupingBy(
                contribution -> contribution.getResearchInfrastructure().getId(),
                Collectors.mapping(PersonResearchInfrastructureContributionConverter::toDTO,
                    Collectors.toList())));
    }

    private Map<Integer, List<OrganisationUnitResearchInfrastructureContributionDTO>>
    findDirectContributions(List<ResearchInfrastructureIndex> indexes,
                            Set<Integer> subHierarchyIds) {
        var researchInfrastructureIds = indexes.stream()
            .map(ResearchInfrastructureIndex::getDatabaseId)
            .filter(Objects::nonNull)
            .toList();

        if (researchInfrastructureIds.isEmpty()) {
            return new HashMap<>();
        }

        return organisationUnitContributionRepository
            .findAllByResearchInfrastructureIdInAndOrganisationUnitIdInOrderByOrderNumberAsc(
                researchInfrastructureIds, subHierarchyIds)
            .stream()
            .collect(Collectors.groupingBy(
                contribution -> contribution.getResearchInfrastructure().getId(),
                Collectors.mapping(
                    OrganisationUnitResearchInfrastructureContributionConverter::toDTO,
                    Collectors.toList())));
    }

    private ResearchInfrastructureAssociationPath resolveAssociationPath(
        ResearchInfrastructureIndex index,
        Collection<Function<ResearchInfrastructureIndex, List<Integer>>> indirectFields,
        Set<Integer> subHierarchyIds) {
        var direct = index.getOrganisationUnitIdsDirect().stream()
            .anyMatch(subHierarchyIds::contains);
        var viaPersons = indirectFields.stream()
            .flatMap(field -> field.apply(index).stream())
            .anyMatch(subHierarchyIds::contains);

        if (direct && viaPersons) {
            return ResearchInfrastructureAssociationPath.BOTH;
        }

        return viaPersons ? ResearchInfrastructureAssociationPath.VIA_PERSONS :
            ResearchInfrastructureAssociationPath.DIRECT;
    }

    @Override
    public void deleteResearchInfrastructure(Integer researchInfrastructureId) {
        delete(researchInfrastructureId);
        applicationEventPublisher.publishEvent(
            new ResearchInfrastructureDeletedEvent(researchInfrastructureId));

        researchInfrastructureIndexRepository
            .findResearchInfrastructureIndexByDatabaseId(researchInfrastructureId)
            .ifPresent(researchInfrastructureIndexRepository::delete);
    }

    @Override
    public DocumentFileResponseDTO addFile(Integer researchInfrastructureId,
                                           DocumentFileDTO file) {
        var researchInfrastructure = findOne(researchInfrastructureId);
        var documentFile = documentFileService.saveNewDocument(file, false);
        researchInfrastructure.getFiles().add(documentFile);
        save(researchInfrastructure);

        return DocumentFileConverter.toDTO(documentFile);
    }

    @Override
    public DocumentFileResponseDTO updateFile(Integer researchInfrastructureId,
                                              DocumentFileDTO file) {
        findFile(findOne(researchInfrastructureId), file.getId());
        return documentFileService.editDocumentFile(file, false);
    }

    @Override
    public void deleteFile(Integer researchInfrastructureId, Integer documentFileId) {
        var researchInfrastructure = findOne(researchInfrastructureId);
        var documentFile = findFile(researchInfrastructure, documentFileId);
        researchInfrastructure.getFiles().remove(documentFile);
        save(researchInfrastructure);

        documentFileService.deleteDocumentFile(documentFile.getServerFilename());
    }

    private DocumentFile findFile(ResearchInfrastructure researchInfrastructure,
                                  Integer documentFileId) {
        return researchInfrastructure.getFiles().stream()
            .filter(file -> file.getId().equals(documentFileId))
            .findFirst()
            .orElseThrow(() -> new NotFoundException(
                "Research infrastructure file does not exist."));
    }

    private void checkRelationsAllowKind(Integer researchInfrastructureId,
                                         ResearchInfrastructureKind kind) {
        var relations = researchInfrastructureRelationRepository
            .findAllByResearchInfrastructureId(researchInfrastructureId);
        for (var relation : relations) {
            var source = relation.getSourceResearchInfrastructure();
            var target = relation.getTargetResearchInfrastructure();
            var allowed = source.getId().equals(researchInfrastructureId) ?
                relation.getRelationType().allows(kind, target.getKind()) :
                relation.getRelationType().allows(source.getKind(), kind);

            if (!allowed) {
                throw new ValidationException(
                    "researchInfrastructureKindIncompatibleWithRelationsMessage");
            }
        }
    }

    private void clearCommonFields(ResearchInfrastructure researchInfrastructure) {
        researchInfrastructure.getName().clear();
        researchInfrastructure.getNameAbbreviation().clear();
        researchInfrastructure.getDescription().clear();
        researchInfrastructure.getKeywords().clear();
        researchInfrastructure.getResearchAreas().clear();
        researchInfrastructure.getUris().clear();
        researchInfrastructure.getTypes().clear();
        researchInfrastructure.getLocations().clear();
        researchInfrastructure.getAccessInformation().clear();
        researchInfrastructure.getModelDescription().clear();
        researchInfrastructure.getMeasuredVariables().clear();
    }

    private void setCommonFields(ResearchInfrastructure researchInfrastructure,
                                 ResearchInfrastructureDTO dto) {
        var dateCommissioned = FlexibleDateConverter.fromDTO(dto.getDateCommissioned());
        var dateDecommissioned = FlexibleDateConverter.fromDTO(dto.getDateDecommissioned());
        if (!FlexibleDate.isRangeOrdered(dateCommissioned, dateDecommissioned)) {
            throw new DateRangeException(
                "researchInfrastructureDecommissionedBeforeCommissionedMessage");
        }

        var types = new HashSet<>(
            researchInfrastructureTypeRepository.findAllById(dto.getTypeIds()));
        if (types.size() != dto.getTypeIds().size()) {
            throw new NotFoundException("Research infrastructure type does not exist.");
        }
        if (types.stream().map(ResearchInfrastructureType::getKind)
            .anyMatch(kind -> !kind.equals(dto.getKind()))) {
            throw new ValidationException("researchInfrastructureTypeKindMismatchMessage");
        }

        var allowedStatuses = dto.getKind().allowedOperationalStatuses();
        if (researchInfrastructure.getOperationalPeriods().stream()
            .anyMatch(period -> !allowedStatuses.contains(period.getStatus()))) {
            throw new ValidationException(
                "researchInfrastructureKindIncompatibleWithOperationalPeriodsMessage");
        }

        researchInfrastructure.setInternalIdentifiers(dto.getInternalIdentifiers());
        researchInfrastructure.setOldIds(dto.getOldIds());
        researchInfrastructure.setMergedIds(dto.getMergedIds());

        researchInfrastructure.setName(
            multilingualContentService.getMultilingualContent(dto.getName()));
        researchInfrastructure.setNameAbbreviation(
            multilingualContentService.getMultilingualContent(dto.getNameAbbreviation()));
        researchInfrastructure.setDescription(
            multilingualContentService.getMultilingualContent(dto.getDescription()));
        researchInfrastructure.setKeywords(
            multilingualContentService.getMultilingualContent(dto.getKeywords()));

        researchInfrastructure.setResearchAreas(new HashSet<>(
            researchAreaService.getResearchAreasByIds(dto.getResearchAreasId().stream().toList())));
        IdentifierUtil.setUris(researchInfrastructure.getUris(), dto.getUris());
        researchInfrastructure.setKind(dto.getKind());
        researchInfrastructure.setTypes(types);

        researchInfrastructure.setLocations(dto.getLocations().stream()
            .map(GeoLocationConverter::fromDTO)
            .collect(Collectors.toSet()));
        researchInfrastructure.setAccessInformation(
            multilingualContentService.getMultilingualContent(dto.getAccessInformation()));

        researchInfrastructure.setManufacturerNames(dto.getManufacturerNames());
        researchInfrastructure.setModelName(dto.getModelName());
        researchInfrastructure.setModelDescription(
            multilingualContentService.getMultilingualContent(dto.getModelDescription()));
        researchInfrastructure.setMeasuredVariables(
            multilingualContentService.getMultilingualContent(dto.getMeasuredVariables()));
        researchInfrastructure.setDateCommissioned(dateCommissioned);
        researchInfrastructure.setDateDecommissioned(dateDecommissioned);
    }

    @Override
    @Transactional(readOnly = true)
    public CompletableFuture<Void> reindexResearchInfrastructures() {
        researchInfrastructureIndexRepository.deleteAll();

        FunctionalUtil.processAllPages(
            100,
            Sort.by(Sort.Direction.ASC, "id"),
            this::findAll,
            researchInfrastructure -> indexResearchInfrastructure(researchInfrastructure,
                new ResearchInfrastructureIndex())
        );

        return CompletableFuture.completedFuture(null);
    }

    @Override
    public void refreshResearchInfrastructureIndex(Integer researchInfrastructureId) {
        indexResearchInfrastructure(findOne(researchInfrastructureId),
            researchInfrastructureIndexRepository
                .findResearchInfrastructureIndexByDatabaseId(researchInfrastructureId)
                .orElse(new ResearchInfrastructureIndex()));
    }

    private Query buildSimpleSearchQuery(List<String> tokens,
                                         List<ResearchInfrastructureKind> kinds,
                                         List<Integer> typeIds) {
        return BoolQuery.of(q -> q.must(mb -> mb.bool(b -> {
            tokens.forEach(token -> {
                if (token.startsWith("\\\"") && token.endsWith("\\\"")) {
                    b.must(mp -> mp.bool(m -> m
                        .should(sb -> sb.matchPhrase(
                            mq -> mq.field("name_sr").query(token.replace("\\\"", ""))))
                        .should(sb -> sb.matchPhrase(
                            mq -> mq.field("name_other").query(token.replace("\\\"", ""))))
                    ));
                } else if (token.endsWith("\\*") || token.endsWith(".")) {
                    var wildcard = token.replace("\\*", "").replace(".", "");
                    b.should(mp -> mp.bool(m -> m
                        .should(sb -> sb.wildcard(
                            mq -> mq.field("name_sr").value(
                                StringUtil.performSimpleLatinPreprocessing(wildcard) + "*")))
                        .should(sb -> sb.wildcard(
                            mq -> mq.field("name_other").value(wildcard + "*")))
                    ));
                } else {
                    var wildcard = token + "*";
                    b.should(mp -> mp.bool(m -> m
                        .should(sb -> sb.wildcard(
                            mq -> mq.field("name_sr")
                                .value(StringUtil.performSimpleLatinPreprocessing(token) + "*")))
                        .should(sb -> sb.wildcard(
                            mq -> mq.field("name_other").value(wildcard)))
                        .should(sb -> sb.match(
                            mq -> mq.field("name_sr").query(wildcard)))
                        .should(sb -> sb.match(
                            mq -> mq.field("name_other").query(wildcard)))
                    ));
                }

                b.should(sb -> sb.match(
                    m -> m.field("name_abbreviation_sr").query(token)));
                b.should(sb -> sb.match(
                    m -> m.field("name_abbreviation_other").query(token)));
                b.should(sb -> sb.match(
                    m -> m.field("type_names_sr").query(token).boost(0.7f)));
                b.should(sb -> sb.match(
                    m -> m.field("type_names_other").query(token).boost(0.7f)));
                b.should(sb -> sb.match(
                    m -> m.field("location").query(token).boost(0.5f)));
                b.should(sb -> sb.match(
                    m -> m.field("organisation_unit_names_sr").query(token).boost(0.5f)));
                b.should(sb -> sb.match(
                    m -> m.field("organisation_unit_names_other").query(token).boost(0.5f)));
            });

            if (Objects.nonNull(kinds) && !kinds.isEmpty()) {
                b.filter(f -> f.terms(t -> t.field("kind").terms(v -> v.value(
                    kinds.stream().map(kind -> FieldValue.of(kind.name())).toList()))));
            }

            if (Objects.nonNull(typeIds) && !typeIds.isEmpty()) {
                b.filter(f -> f.terms(t -> t.field("type_ids").terms(v -> v.value(
                    typeIds.stream().map(FieldValue::of).toList()))));
            }

            return b;
        })))._toQuery();
    }

    private void indexResearchInfrastructure(ResearchInfrastructure researchInfrastructure,
                                             ResearchInfrastructureIndex index) {
        var srName = new StringBuilder();
        var otherName = new StringBuilder();
        multilingualContentService.buildLanguageStrings(srName, otherName,
            researchInfrastructure.getName(), true);
        StringUtil.removeTrailingDelimiters(srName, otherName);
        fillMissingLanguage(srName, otherName);

        var srAbbreviation = new StringBuilder();
        var otherAbbreviation = new StringBuilder();
        multilingualContentService.buildLanguageStrings(srAbbreviation, otherAbbreviation,
            researchInfrastructure.getNameAbbreviation(), true);
        StringUtil.removeTrailingDelimiters(srAbbreviation, otherAbbreviation);

        index.setDatabaseId(researchInfrastructure.getId());
        index.setNameSr(srName.toString());
        index.setNameSrSortable(index.getNameSr());
        index.setNameOther(otherName.toString());
        index.setNameOtherSortable(index.getNameOther());
        index.setNameAbbreviationSr(srAbbreviation.toString());
        index.setNameAbbreviationOther(otherAbbreviation.toString());
        index.setKind(researchInfrastructure.getKind());

        var typeNames = new HashSet<MultiLingualContent>();
        researchInfrastructure.getTypes().forEach(type -> typeNames.addAll(type.getName()));
        var srTypes = new StringBuilder();
        var otherTypes = new StringBuilder();
        multilingualContentService.buildLanguageStrings(srTypes, otherTypes, typeNames, true);
        StringUtil.removeTrailingDelimiters(srTypes, otherTypes);

        index.setTypeIds(researchInfrastructure.getTypes().stream()
            .map(ResearchInfrastructureType::getId).toList());
        index.setTypeNamesSr(srTypes.toString());
        index.setTypeNamesOther(otherTypes.toString());

        var organisationUnitNames = new HashSet<MultiLingualContent>();
        researchInfrastructure.getOrganisations().forEach(contribution ->
            organisationUnitNames.addAll(Objects.nonNull(contribution.getOrganisationUnit()) ?
                contribution.getOrganisationUnit().getName() :
                contribution.getDisplayOrganisationUnit()));
        var srOrganisationUnits = new StringBuilder();
        var otherOrganisationUnits = new StringBuilder();
        multilingualContentService.buildLanguageStrings(srOrganisationUnits,
            otherOrganisationUnits, organisationUnitNames, true);
        StringUtil.removeTrailingDelimiters(srOrganisationUnits, otherOrganisationUnits);

        index.setOrganisationUnitNamesSr(srOrganisationUnits.toString());
        index.setOrganisationUnitNamesOther(otherOrganisationUnits.toString());

        index.setLocation(researchInfrastructure.getLocations().stream()
            .map(GeoLocation::getAddress)
            .filter(StringUtils::hasText)
            .collect(Collectors.joining("; ")));

        index.setPersonIds(researchInfrastructure.getPersons().stream()
            .filter(contribution -> Objects.nonNull(contribution.getPerson()))
            .map(contribution -> contribution.getPerson().getId())
            .distinct().toList());
        index.setOrganisationUnitIds(researchInfrastructure.getOrganisations().stream()
            .filter(contribution -> Objects.nonNull(contribution.getOrganisationUnit()))
            .map(contribution -> contribution.getOrganisationUnit().getId())
            .distinct().toList());

        setAssociationIndexInformation(researchInfrastructure, index);

        index.setIsPubliclyVisible(PublicVisibility.isPubliclyVisible(
            researchInfrastructure.getApproveStatus(),
            researchInfrastructure.getPublicationCandidate()));

        researchInfrastructureIndexRepository.save(index);
    }

    @Override
    public OrganisationUnitAssociation calculateAssociation(Integer researchInfrastructureId) {
        return calculateAssociation(findOne(researchInfrastructureId));
    }

    @Override
    public OrganisationUnitAssociation calculateAssociation(
        ResearchInfrastructureDTO researchInfrastructureDTO) {
        var directOrganisationUnitIds = researchInfrastructureDTO.getOrganisations().stream()
            .map(OrganisationUnitResearchInfrastructureContributionDTO::getOrganisationUnitId)
            .filter(Objects::nonNull)
            .distinct().toList();

        var contributions = researchInfrastructureDTO.getPersons().stream()
            .map(contribution -> new Contribution(
                contribution.getPersonId(),
                new HashSet<>(Objects.requireNonNullElse(contribution.getInstitutionIds(),
                    List.<Integer>of())),
                FlexibleDateConverter.fromDTONullable(contribution.getDateFrom()),
                FlexibleDateConverter.fromDTONullable(contribution.getDateTo())))
            .toList();

        return organisationUnitAssociationCalculator.calculate(directOrganisationUnitIds,
            contributions, null, null);
    }

    private OrganisationUnitAssociation calculateAssociation(
        ResearchInfrastructure researchInfrastructure) {
        var directOrganisationUnitIds = researchInfrastructure.getOrganisations().stream()
            .filter(contribution -> Objects.nonNull(contribution.getOrganisationUnit()))
            .map(contribution -> contribution.getOrganisationUnit().getId())
            .distinct().toList();

        var contributions = researchInfrastructure.getPersons().stream()
            .map(this::toAssociationContribution)
            .toList();

        return organisationUnitAssociationCalculator.calculate(directOrganisationUnitIds,
            contributions, null, null);
    }

    private Contribution toAssociationContribution(
        PersonResearchInfrastructureContribution contribution) {
        return new Contribution(
            Objects.nonNull(contribution.getPerson()) ? contribution.getPerson().getId() : null,
            contribution.getInstitutions().stream()
                .map(OrganisationUnit::getId)
                .collect(Collectors.toSet()),
            contribution.getDateFrom(),
            contribution.getDateTo());
    }

    private void setAssociationIndexInformation(ResearchInfrastructure researchInfrastructure,
                                                ResearchInfrastructureIndex index) {
        var association = calculateAssociation(researchInfrastructure);

        index.setOrganisationUnitIdsDirect(new ArrayList<>(association.direct()));
        index.setOrganisationUnitIdsSpecified(new ArrayList<>(association.specified()));
        index.setOrganisationUnitIdsEmploymentDuringContribution(
            new ArrayList<>(association.employmentDuringContribution()));
        index.setOrganisationUnitIdsActive(new ArrayList<>(association.currentEmployment()));
    }

    private void fillMissingLanguage(StringBuilder srContent, StringBuilder otherContent) {
        if (srContent.isEmpty() && !otherContent.isEmpty()) {
            srContent.append(otherContent);
        } else if (!srContent.isEmpty() && otherContent.isEmpty()) {
            otherContent.append(srContent);
        }
    }
}
