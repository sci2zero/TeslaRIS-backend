package rs.teslaris.core.service.impl.institution;

import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.MatchPhraseQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.MatchQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch._types.query_dsl.TermQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.WildcardQuery;
import jakarta.annotation.Nullable;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.applicationevent.ClientInstitutionScopeChangedEvent;
import rs.teslaris.core.applicationevent.OrganisationUnitDeletedEvent;
import rs.teslaris.core.applicationevent.OrganisationUnitForceDeletionEvent;
import rs.teslaris.core.applicationevent.OrganisationUnitSignificantChangeEvent;
import rs.teslaris.core.applicationevent.PublicVisibilityChangedEvent;
import rs.teslaris.core.applicationevent.RevisionCreateEvent;
import rs.teslaris.core.applicationevent.RevisionType;
import rs.teslaris.core.configuration.CachingConfiguration;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.commontypes.GeoLocationConverter;
import rs.teslaris.core.converter.institution.OrganisationUnitConverter;
import rs.teslaris.core.converter.institution.RelationConverter;
import rs.teslaris.core.converter.person.ContactConverter;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.commontypes.ProfilePhotoOrLogoDTO;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.institution.OrganisationUnitDTO;
import rs.teslaris.core.dto.institution.OrganisationUnitGraphRelationDTO;
import rs.teslaris.core.dto.institution.OrganisationUnitRequestDTO;
import rs.teslaris.core.dto.institution.OrganisationUnitsRelationDTO;
import rs.teslaris.core.dto.institution.OrganisationUnitsRelationResponseDTO;
import rs.teslaris.core.dto.institution.RelationGraphDataDTO;
import rs.teslaris.core.dto.person.InternalIdentifierMigrationDTO;
import rs.teslaris.core.indexmodel.EntityType;
import rs.teslaris.core.indexmodel.OrganisationUnitIndex;
import rs.teslaris.core.indexrepository.OrganisationUnitIndexRepository;
import rs.teslaris.core.indexrepository.UserAccountIndexRepository;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.commontypes.ProfilePhotoOrLogo;
import rs.teslaris.core.model.commontypes.ResearchArea;
import rs.teslaris.core.model.document.Thesis;
import rs.teslaris.core.model.document.ThesisType;
import rs.teslaris.core.model.institution.EmailConfiguration;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.institution.OrganisationUnitRelationType;
import rs.teslaris.core.model.institution.OrganisationUnitsRelation;
import rs.teslaris.core.model.person.PostalAddress;
import rs.teslaris.core.model.user.UserRole;
import rs.teslaris.core.repository.institution.OrganisationUnitRepository;
import rs.teslaris.core.repository.institution.OrganisationUnitsRelationRepository;
import rs.teslaris.core.repository.person.InvolvementRepository;
import rs.teslaris.core.service.impl.JPAServiceImpl;
import rs.teslaris.core.service.impl.person.cruddelegate.OrganisationUnitsRelationJPAServiceImpl;
import rs.teslaris.core.service.interfaces.commontypes.CountryService;
import rs.teslaris.core.service.interfaces.commontypes.CrisContextInformationService;
import rs.teslaris.core.service.interfaces.commontypes.IndexBulkUpdateService;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.commontypes.ResearchAreaService;
import rs.teslaris.core.service.interfaces.commontypes.SearchService;
import rs.teslaris.core.service.interfaces.document.DocumentFileService;
import rs.teslaris.core.service.interfaces.document.FileService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.core.util.exceptionhandling.exception.OrganisationUnitReferenceConstraintViolationException;
import rs.teslaris.core.util.exceptionhandling.exception.SelfRelationException;
import rs.teslaris.core.util.files.ImageUtil;
import rs.teslaris.core.util.functional.FunctionalUtil;
import rs.teslaris.core.util.functional.Pair;
import rs.teslaris.core.util.functional.Triple;
import rs.teslaris.core.util.language.LanguageAbbreviations;
import rs.teslaris.core.util.migration.MigrationContext;
import rs.teslaris.core.util.persistence.IdentifierUtil;
import rs.teslaris.core.util.reindex.ReindexResumeState;
import rs.teslaris.core.util.restoration.RestorationSupport;
import rs.teslaris.core.util.search.ExpressionTransformer;
import rs.teslaris.core.util.search.SearchFieldsLoader;
import rs.teslaris.core.util.search.SearchRequestType;
import rs.teslaris.core.util.search.StringUtil;
import rs.teslaris.core.util.session.SessionUtil;
import rs.teslaris.core.util.visibility.PublicVisibility;
import rs.teslaris.core.util.visibility.PublicVisibilityQueries;
import rs.teslaris.core.util.visibility.VisibilityFilter;

@Service
@RequiredArgsConstructor
@Traceable
@Slf4j
public class OrganisationUnitServiceImpl extends JPAServiceImpl<OrganisationUnit>
    implements OrganisationUnitService {

    // Sub and super hierarchies share one cache, so each key space carries its own prefix.
    private static final String SUB_HIERARCHY_KEY_PREFIX = "subOUs-";

    private static final String LIBRARY_ONLY_KEY_PREFIX = "libraryOnly-";

    private static final String SUPER_HIERARCHY_KEY_PREFIX = "superOUs-";

    private static final String CLIENT_KEY_PREFIX = "clientOUs-";

    private final OrganisationUnitsRelationJPAServiceImpl organisationUnitsRelationJPAService;

    private final CrisContextInformationService crisContextInformationService;

    private final OrganisationUnitRepository organisationUnitRepository;

    private final OrganisationUnitIndexRepository organisationUnitIndexRepository;

    private final MultilingualContentService multilingualContentService;

    private final OrganisationUnitsRelationRepository organisationUnitsRelationRepository;

    private final ResearchAreaService researchAreaService;

    private final DocumentFileService documentFileService;

    private final SearchService<OrganisationUnitIndex> searchService;

    private final ExpressionTransformer expressionTransformer;

    private final IndexBulkUpdateService indexBulkUpdateService;

    private final UserAccountIndexRepository userAccountIndexRepository;

    private final InvolvementRepository involvementRepository;

    private final SearchFieldsLoader searchFieldsLoader;

    private final FileService fileService;

    private final ApplicationEventPublisher applicationEventPublisher;

    private final CountryService countryService;

    @Value("${relation.approved_by_default}")
    private Boolean relationApprovedByDefault;

    @Value("${organisation_unit.approved_by_default}")
    private Boolean organisationUnitApprovedByDefault;


    @Override
    protected JpaRepository<OrganisationUnit, Integer> getEntityRepository() {
        return organisationUnitRepository;
    }

    @Override
    @Transactional
    public OrganisationUnit findOrganisationUnitById(Integer id) {
        return findOne(id);
    }

    @Override
    @Transactional(readOnly = true)
    public OrganisationUnitDTO readOrganisationUnitById(Integer id) {
        OrganisationUnit ou;
        try {
            ou = findOne(id);
        } catch (NotFoundException e) {
            organisationUnitIndexRepository.findOrganisationUnitIndexByDatabaseId(id)
                .ifPresent(organisationUnitIndexRepository::delete);
            throw e;
        }

        if (!ou.getApproveStatus().equals(ApproveStatus.APPROVED) ||
            PublicVisibility.isHiddenFromCurrentUser(ou.getPublicationCandidate())) {
            throw new NotFoundException("OrganisationUnit with given ID does not exist.");
        }

        var superOrgUnitOptional = organisationUnitsRelationRepository.getSuperOU(id);
        return superOrgUnitOptional
            .map(organisationUnitsRelation ->
                OrganisationUnitConverter.toDTO(
                    ou, organisationUnitsRelation.getTargetOrganisationUnit())
            ).orElseGet(() -> OrganisationUnitConverter.toDTO(ou));

    }

    @Override
    @Transactional
    @Nullable
    public OrganisationUnitIndex findOrganisationUnitByImportId(String importId) {
        if (Objects.isNull(importId) || importId.isBlank()) {
            return null;
        }

        return organisationUnitIndexRepository.findByImportIdentifier(importId)
            .orElse(null);
    }

    @Override
    @Transactional
    @Nullable
    public OrganisationUnit findOrganisationUnitByOldId(Integer oldId) {
        return organisationUnitRepository.findOrganisationUnitByOldIdsContains(oldId).orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public OrganisationUnitDTO readOrganisationUnitForOldId(Integer oldId) {
        var ouToReturn = findOrganisationUnitByOldId(oldId);

        if (Objects.isNull(ouToReturn)) {
            throw new NotFoundException("Organisation unit with given 'OLD ID' does not exist.");
        }

        return OrganisationUnitConverter.toDTO(ouToReturn);
    }

    @Override
    @Transactional
    public OrganisationUnit findOne(Integer id) {
        return organisationUnitRepository.findByIdWithLangDataAndResearchArea(id)
            .orElseThrow(
                () -> new NotFoundException("Organisation unit with given ID does not exist."));
    }

    @Override
    @Transactional
    public Page<OrganisationUnitDTO> findOrganisationUnits(Pageable pageable) {
        return organisationUnitRepository.findAllWithLangData(pageable)
            .map(OrganisationUnitConverter::toDTO);
    }

    @Override
    @Transactional
    public Page<OrganisationUnitIndex> searchOrganisationUnits(List<String> tokens,
                                                               Pageable pageable,
                                                               SearchRequestType type,
                                                               Integer personId,
                                                               Integer topLevelInstitutionId,
                                                               Boolean onlyReturnOnesWhichCanHarvest,
                                                               Boolean onlyIndependent,
                                                               ThesisType allowedThesisType,
                                                               Boolean onlyClientInstitutionsCris,
                                                               Boolean onlyClientInstitutionsDl,
                                                               Boolean registryBookRelevant) {
        return searchOrganisationUnits(tokens, pageable, type, personId, topLevelInstitutionId,
            onlyReturnOnesWhichCanHarvest, onlyIndependent, allowedThesisType,
            onlyClientInstitutionsCris, onlyClientInstitutionsDl, registryBookRelevant,
            VisibilityFilter.ALL);
    }

    @Override
    @Transactional
    public Page<OrganisationUnitIndex> searchOrganisationUnits(List<String> tokens,
                                                               Pageable pageable,
                                                               SearchRequestType type,
                                                               Integer personId,
                                                               Integer topLevelInstitutionId,
                                                               Boolean onlyReturnOnesWhichCanHarvest,
                                                               Boolean onlyIndependent,
                                                               ThesisType allowedThesisType,
                                                               Boolean onlyClientInstitutionsCris,
                                                               Boolean onlyClientInstitutionsDl,
                                                               Boolean registryBookRelevant,
                                                               VisibilityFilter visibilityFilter) {
        if (type.equals(SearchRequestType.SIMPLE)) {
            return searchService.runQuery(
                PublicVisibilityQueries.restrictForCurrentUser(
                    buildSimpleSearchQuery(tokens, personId, topLevelInstitutionId,
                        onlyReturnOnesWhichCanHarvest, onlyIndependent, allowedThesisType,
                        onlyClientInstitutionsCris, onlyClientInstitutionsDl,
                        registryBookRelevant), visibilityFilter),
                pageable,
                OrganisationUnitIndex.class, "organisation_unit");
        }

        return searchService.runQuery(
            PublicVisibilityQueries.restrictForCurrentUser(
                expressionTransformer.parseAdvancedQuery(tokens), visibilityFilter), pageable,
            OrganisationUnitIndex.class, "organisation_unit");
    }

    private Query buildSimpleSearchQuery(List<String> tokens, Integer personId,
                                         Integer topLevelInstitutionId,
                                         Boolean onlyReturnOnesWhichCanHarvest,
                                         Boolean onlyIndependent, ThesisType allowedThesisType,
                                         Boolean onlyClientInstitutionsCris,
                                         Boolean onlyClientInstitutionsDl,
                                         Boolean registryBookRelevant) {
        StringUtil.removeNotableStopwords(tokens);

        return BoolQuery.of(q -> q.must(mb -> mb.bool(b -> {

            addInstitutionFilter(b, personId, topLevelInstitutionId);

            if (Objects.nonNull(onlyReturnOnesWhichCanHarvest) && onlyReturnOnesWhichCanHarvest) {
                b.must(mbb -> mbb.bool(bq -> bq
                    .should(sh -> sh.exists(e -> e.field("scopus_afid")))
                    .should(sh -> sh.exists(e -> e.field("open_alex_id")))
                ));
            }

            if (Objects.nonNull(allowedThesisType)) {
                b.must(sb -> sb.term(
                    m -> m.field("allowed_thesis_types").value(allowedThesisType.name())));
            }

            if (Objects.nonNull(registryBookRelevant) && registryBookRelevant) {
                b.must(sb -> sb.bool(bb -> {
                    List<Query> shouldQueries = Arrays.stream(ThesisType.values())
                        .map(type -> Query.of(sq -> sq.term(t -> t
                            .field("allowed_thesis_types")
                            .value(type.name()))))
                        .toList();

                    bb.should(shouldQueries);
                    bb.minimumShouldMatch("1");
                    return bb;
                }));
            }

            if (Objects.nonNull(onlyClientInstitutionsCris) && onlyClientInstitutionsCris) {
                b.must(sb -> sb.term(
                    m -> m.field("is_client_institution_cris").value(true)));
            }

            if (Objects.nonNull(onlyClientInstitutionsDl) && onlyClientInstitutionsDl) {
                b.must(sb -> sb.term(
                    m -> m.field("is_client_institution_dl").value(true)));
            }

            tokens.forEach(token -> {
                if (StringUtil.isInteger(token, 10)) {
                    b.should(sb -> sb.match(
                        m -> m.field("scopus_afid").query(token)));
                    return;
                }

                var perTokenShould = new ArrayList<Query>();
                var cleanedToken = token.replace("\\\"", "");

                if (token.startsWith("\\\"") && token.endsWith("\\\"")) {
                    perTokenShould.add(MatchPhraseQuery.of(
                        mq -> mq.field("name_sr").query(cleanedToken))._toQuery());
                    perTokenShould.add(MatchPhraseQuery.of(
                        mq -> mq.field("name_other").query(cleanedToken))._toQuery());
                } else if (token.endsWith("\\*") || token.endsWith(".")) {
                    var wildcard = token.replace("\\*", "").replace(".", "");
                    perTokenShould.add(WildcardQuery.of(
                            m -> m.field("name_sr")
                                .value(StringUtil.performSimpleLatinPreprocessing(wildcard) + "*")
                                .caseInsensitive(true))
                        ._toQuery());
                    perTokenShould.add(WildcardQuery.of(
                            m -> m.field("name_other").value(wildcard + "*").caseInsensitive(true))
                        ._toQuery());
                } else {
                    perTokenShould.add(WildcardQuery.of(
                            m -> m.field("name_sr")
                                .value(StringUtil.performSimpleLatinPreprocessing(token) + "*")
                                .caseInsensitive(true))
                        ._toQuery());
                    perTokenShould.add(WildcardQuery.of(
                            m -> m.field("name_other").value(token + "*").caseInsensitive(true))
                        ._toQuery());
                    perTokenShould.add(MatchQuery.of(
                        m -> m.field("name_sr").query(token))._toQuery());
                    perTokenShould.add(MatchQuery.of(
                        m -> m.field("name_other").query(token))._toQuery());
                    perTokenShould.add(TermQuery.of(
                        m -> m.field("keywords_sr").value(token).boost(0.7f))._toQuery());
                    perTokenShould.add(TermQuery.of(
                        m -> m.field("keywords_other").value(token).boost(0.7f))._toQuery());
                    perTokenShould.add(MatchQuery.of(
                        m -> m.field("research_areas_sr").query(token).boost(0.5f))._toQuery());
                    perTokenShould.add(MatchQuery.of(
                            m -> m.field("research_areas_other").query(token).boost(0.5f))
                        ._toQuery());
                }

                b.must(m -> m.bool(bb -> bb.should(perTokenShould)));

                b.should(sb -> sb.match(
                    m -> m.field("super_ou_name_sr").query(token).boost(0.3f)));
                b.should(sb -> sb.match(
                    m -> m.field("super_ou_name_other").query(token).boost(0.3f)));
            });

            if (Objects.nonNull(onlyIndependent) && onlyIndependent) {
                b.mustNot(mn -> mn.exists(e -> e.field("super_ou_id")));
            }

            return b;
        })))._toQuery();
    }

    private void addInstitutionFilter(BoolQuery.Builder b, Integer personId,
                                      Integer topLevelInstitutionId) {
        if (Objects.nonNull(personId)) {
            var allowedInstitutions =
                involvementRepository.findActiveEmploymentInstitutionIds(personId);
            b.must(createTermsQuery("databaseId", allowedInstitutions));
        }
        if (Objects.nonNull(topLevelInstitutionId) && topLevelInstitutionId > 0) {
            var allowedInstitutions =
                organisationUnitsRelationRepository.getSubOUsRecursive(topLevelInstitutionId);
            allowedInstitutions.add(topLevelInstitutionId);
            b.must(createTermsQuery("databaseId", allowedInstitutions));
        }
    }

    private Query createTermsQuery(String field, List<Integer> values) {
        return BoolQuery.of(b -> b
            .should(values.stream()
                .map(value -> TermQuery.of(tq -> tq
                    .field(field)
                    .value(String.valueOf(value))
                )._toQuery())
                .toList()
            )
            .minimumShouldMatch("1")
        )._toQuery();
    }

    @Override
    @Transactional
    public OrganisationUnitsRelation findOrganisationUnitsRelationById(Integer id) {
        return organisationUnitsRelationJPAService.findOne(id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrganisationUnitsRelationResponseDTO> getOrganisationUnitsRelations(
        Integer sourceId) {
        return organisationUnitsRelationRepository.getRelationsForOrganisationUnits(sourceId)
            .stream()
            .map(RelationConverter::toResponseDTO).collect(Collectors.toList());
    }

    @Override
    @Transactional
    @Nullable
    public OrganisationUnitsRelation getSuperOrganisationUnitRelation(Integer organisationUnitId) {
        return organisationUnitsRelationRepository.getSuperOU(organisationUnitId).orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public RelationGraphDataDTO getOrganisationUnitsRelationsChain(
        Integer leafId) {
        var nodes = new ArrayList<OrganisationUnitDTO>();
        var links = new ArrayList<OrganisationUnitGraphRelationDTO>();
        nodes.add(OrganisationUnitConverter.toDTO(findOne(leafId)));

        var currentBelongsToRelation = organisationUnitsRelationRepository.getSuperOU(leafId);

        if (currentBelongsToRelation.isEmpty()) {
            addMembershipOrganisations(nodes, links, leafId);
            return new RelationGraphDataDTO(nodes, links);
        }

        while (currentBelongsToRelation.isPresent()) {
            links.add(new OrganisationUnitGraphRelationDTO(
                currentBelongsToRelation.get().getSourceOrganisationUnit().getId(),
                currentBelongsToRelation.get().getTargetOrganisationUnit().getId(),
                OrganisationUnitRelationType.BELONGS_TO));

            addMembershipOrganisations(nodes, links,
                currentBelongsToRelation.get().getSourceOrganisationUnit().getId());

            nodes.add(OrganisationUnitConverter.toDTO(
                currentBelongsToRelation.get().getTargetOrganisationUnit()));
            currentBelongsToRelation = organisationUnitsRelationRepository.getSuperOU(
                currentBelongsToRelation.get().getTargetOrganisationUnit().getId());
        }

        return new RelationGraphDataDTO(nodes, links);
    }

    private void addMembershipOrganisations(ArrayList<OrganisationUnitDTO> nodes,
                                            ArrayList<OrganisationUnitGraphRelationDTO> links,
                                            Integer currentNodeId) {
        organisationUnitsRelationRepository.getSuperOUsMemberOf(currentNodeId)
            .forEach((relation -> {
                links.add(new OrganisationUnitGraphRelationDTO(
                    relation.getSourceOrganisationUnit().getId(),
                    relation.getTargetOrganisationUnit().getId(),
                    OrganisationUnitRelationType.MEMBER_OF));
                nodes.add(
                    OrganisationUnitConverter.toDTO(relation.getTargetOrganisationUnit()));
            }));
    }

    @Override
    @Transactional
    @Cacheable(cacheNames = CachingConfiguration.OU_HIERARCHY_CACHE,
        key = "'" + SUB_HIERARCHY_KEY_PREFIX + "' + #currentOUNodeId",
        condition = "#currentOUNodeId != null")
    public List<Integer> getOrganisationUnitIdsFromSubHierarchy(Integer currentOUNodeId) {
        if (Objects.isNull(currentOUNodeId)) {
            return Collections.emptyList();
        }

        var ouSubUnits =
            organisationUnitsRelationRepository.getSubOUsRecursive(currentOUNodeId);
        ouSubUnits.add(currentOUNodeId);

        return List.copyOf(ouSubUnits);
    }

    /**
     * Shares the cache entry of the single argument method when nothing is filtered out, as both
     * then answer with the same hierarchy.
     */
    @Override
    @Transactional
    @Cacheable(cacheNames = CachingConfiguration.OU_HIERARCHY_CACHE,
        key = "'" + SUB_HIERARCHY_KEY_PREFIX + "' + (#libraryOnly == true ? '" +
            LIBRARY_ONLY_KEY_PREFIX + "' : '') + #currentOUNodeId",
        condition = "#currentOUNodeId != null")
    public List<Integer> getOrganisationUnitIdsFromSubHierarchy(Integer currentOUNodeId,
                                                                Boolean libraryOnly) {
        if (Objects.isNull(currentOUNodeId)) {
            return Collections.emptyList();
        }

        if (!Boolean.TRUE.equals(libraryOnly)) {
            return getOrganisationUnitIdsFromSubHierarchy(currentOUNodeId);
        }

        var ouSubUnits = organisationUnitsRelationRepository.getDigitalLibraryClientSubOUsRecursive(
            currentOUNodeId);

        if (Boolean.TRUE.equals(findOne(currentOUNodeId).getIsClientInstitutionDl())) {
            ouSubUnits.add(currentOUNodeId);
        }

        return List.copyOf(ouSubUnits);
    }

    @Override
    @Transactional
    @Cacheable(cacheNames = CachingConfiguration.OU_HIERARCHY_CACHE,
        key = "'" + SUPER_HIERARCHY_KEY_PREFIX + "' + #sourceOUId",
        condition = "#sourceOUId != null")
    public List<Integer> getSuperOUsHierarchyRecursive(Integer sourceOUId) {
        return List.copyOf(organisationUnitsRelationRepository.getSuperOUsRecursive(sourceOUId));
    }

    @Override
    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CachingConfiguration.OU_HIERARCHY_CACHE,
        key = "'" + CLIENT_KEY_PREFIX + "' + #digitalLibrary")
    public Set<Integer> getClientOrganisationUnitIds(boolean digitalLibrary) {
        return Set.copyOf(digitalLibrary ?
            organisationUnitsRelationRepository.getDigitalLibraryClientsWithSubOUs() :
            organisationUnitsRelationRepository.getCrisClientsWithSubOUs());
    }

    @Override
    @Transactional
    public Page<OrganisationUnitIndex> getOUSubUnits(Integer organisationUnitId,
                                                     Pageable pageable) {
        return organisationUnitIndexRepository.findOrganisationUnitIndexesBySuperOUId(
            organisationUnitId, pageable);
    }

    @Override
    @Transactional
    public OrganisationUnit getReferenceToOrganisationUnitById(Integer id) {
        return id == null ? null : organisationUnitRepository.getReferenceById(id);
    }

    @Override
    @Transactional
    public Long getOrganisationUnitsCount() {
        if (PublicVisibility.isAnonymousRequest()) {
            return organisationUnitIndexRepository.countByIsPubliclyVisibleTrue();
        }

        return organisationUnitIndexRepository.count();
    }

    @Override
    @Transactional
    public OrganisationUnitDTO createOrganisationUnit(
        OrganisationUnitRequestDTO organisationUnitRequestDTO, Boolean index) {

        OrganisationUnit organisationUnit = new OrganisationUnit();

        setCommonOUFields(organisationUnit, organisationUnitRequestDTO);

        if (organisationUnitApprovedByDefault) {
            organisationUnit.setApproveStatus(ApproveStatus.APPROVED);
        } else {
            organisationUnit.setApproveStatus(ApproveStatus.REQUESTED);
        }

        var savedOU = this.save(organisationUnit);

        if (organisationUnit.getApproveStatus().equals(ApproveStatus.APPROVED) && index) {
            indexOrganisationUnit(organisationUnit, new OrganisationUnitIndex());
        }

        return OrganisationUnitConverter.toDTO(savedOU);
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = CachingConfiguration.OU_HIERARCHY_CACHE, allEntries = true)
    public OrganisationUnit editOrganisationUnit(Integer organisationUnitId,
                                                 OrganisationUnitRequestDTO organisationUnitDTORequest) {
        var organisationUnitToUpdate = getReferenceToOrganisationUnitById(organisationUnitId);

        if (!MigrationContext.isActive()) {
            applicationEventPublisher.publishEvent(
                new RevisionCreateEvent(
                    EntityType.ORGANISATION_UNIT.name(),
                    organisationUnitId,
                    OrganisationUnitConverter.toDTO(organisationUnitToUpdate),
                    organisationUnitDTORequest,
                    RevisionType.UPDATE
                )
            );
        }

        var oldNames = organisationUnitToUpdate.getName().stream()
            .map(MultiLingualContent::getContent)
            .collect(Collectors.toSet());

        var newNames = organisationUnitDTORequest.getName().stream()
            .map(MultilingualContentDTO::getContent)
            .collect(Collectors.toSet());

        boolean isNameChanged = !oldNames.equals(newNames);

        organisationUnitToUpdate.getName().clear();
        organisationUnitToUpdate.getKeyword().clear();
        organisationUnitToUpdate.getResearchAreas().clear();
        organisationUnitToUpdate.getUris().clear();

        setCommonOUFields(organisationUnitToUpdate, organisationUnitDTORequest);

        organisationUnitToUpdate = save(organisationUnitToUpdate);

        if (organisationUnitToUpdate.getApproveStatus().equals(ApproveStatus.APPROVED)) {
            var index = organisationUnitIndexRepository.findOrganisationUnitIndexByDatabaseId(
                organisationUnitId).orElse(new OrganisationUnitIndex());
            indexOrganisationUnit(organisationUnitToUpdate, index);

            if (isNameChanged) {
                FunctionalUtil.performBulkOperation(
                    (pageRequest ->
                        organisationUnitIndexRepository.findOrganisationUnitIndexesBySuperOUId(
                            organisationUnitId, pageRequest)),
                    Sort.by(Sort.Direction.ASC, "databaseId"),
                    (subOrganisationUnitIndex) -> {
                        subOrganisationUnitIndex.setSuperOUNameSr(index.getNameSr());
                        subOrganisationUnitIndex.setSuperOUNameOther(index.getNameOther());

                        subOrganisationUnitIndex.setSuperOUNameSrSortable(
                            index.getNameSrSortable());
                        subOrganisationUnitIndex.setSuperOUNameOtherSortable(
                            index.getNameOtherSortable());

                        organisationUnitIndexRepository.save(subOrganisationUnitIndex);
                    });
            }
        }

        if (isNameChanged) {
            applicationEventPublisher.publishEvent(
                new OrganisationUnitSignificantChangeEvent(organisationUnitId));
        }

        return organisationUnitToUpdate;
    }

    private void setCommonOUFields(OrganisationUnit organisationUnit,
                                   OrganisationUnitRequestDTO organisationUnitDTO) {
        organisationUnit.setName(
            multilingualContentService.getMultilingualContent(organisationUnitDTO.getName())
        );
        organisationUnit.setNameAbbreviation(
            multilingualContentService.getMultilingualContent(
                organisationUnitDTO.getNameAbbreviation())
        );
        organisationUnit.setDescription(
            multilingualContentService.getMultilingualContent(organisationUnitDTO.getDescription())
        );
        organisationUnit.setKeyword(
            multilingualContentService.getMultilingualContent(
                organisationUnitDTO.getKeyword())
        );

        IdentifierUtil.validateAndSetIdentifier(
            organisationUnitDTO.getScopusAfid(),
            organisationUnit.getId(),
            "^\\d+$",
            organisationUnitRepository::existsByScopusAfid,
            organisationUnit::setScopusAfid,
            "scopusAfidFormatError",
            "scopusAfidExistsError"
        );

        IdentifierUtil.validateAndSetIdentifier(
            organisationUnitDTO.getOpenAlexId(),
            organisationUnit.getId(),
            "^I\\d{4,10}$",
            organisationUnitRepository::existsByOpenAlexId,
            organisationUnit::setOpenAlexId,
            "openAlexIdFormatError",
            "openAlexIdExistsError"
        );

        IdentifierUtil.validateAndSetIdentifier(
            organisationUnitDTO.getRor(),
            organisationUnit.getId(),
            "^0[0-9a-hj-km-np-z]{8}$",
            organisationUnitRepository::existsByROR,
            organisationUnit::setRor,
            "rorFormatError",
            "rorExistsError"
        );

        IdentifierUtil.validateAndSetIdentifier(
            organisationUnitDTO.getRinggold(),
            organisationUnit.getId(),
            "^[0-9]+$",
            organisationUnitRepository::existsByRinggold,
            organisationUnit::setRinggold,
            "ringgoldFormatError",
            "ringgoldExistsError"
        );

        IdentifierUtil.validateAndSetIdentifier(
            organisationUnitDTO.getFundref(),
            organisationUnit.getId(),
            "^[0-9]+$",
            organisationUnitRepository::existsByFundref,
            organisationUnit::setFundref,
            "fundrefFormatError",
            "fundrefExistsError"
        );

        IdentifierUtil.validateAndSetIdentifier(
            organisationUnitDTO.getIsni(),
            organisationUnit.getId(),
            "^[0-9X]{16}$",
            organisationUnitRepository::existsByIsni,
            organisationUnit::setIsni,
            "isniFormatError",
            "isniExistsError"
        );

        IdentifierUtil.validateAndSetIdentifier(
            organisationUnitDTO.getFctId(),
            organisationUnit.getId(),
            "^[0-9A-Za-z\\-]+$",
            organisationUnitRepository::existsByFctId,
            organisationUnit::setFctId,
            "fctIdFormatError",
            "fctIdExistsError"
        );

        IdentifierUtil.validateAndSetIdentifier(
            organisationUnitDTO.getTaxNumber(),
            organisationUnit.getId(),
            "^[A-Z]{0,2}[0-9]+$",
            organisationUnitRepository::existsByTaxNumber,
            organisationUnit::setTaxNumber,
            "taxNumberFormatError",
            "taxNumberExistsError"
        );

        IdentifierUtil.validateAndSetIdentifier(
            organisationUnitDTO.getGrid(),
            organisationUnit.getId(),
            "^grid\\.\\d{4,6}\\.[0-9a-f]{1,2}$",
            organisationUnitRepository::existsByGrid,
            organisationUnit::setGrid,
            "gridFormatError",
            "gridExistsError"
        );

        IdentifierUtil.validateAndSetIdentifier(
            organisationUnitDTO.getWikidata(),
            organisationUnit.getId(),
            "^Q[1-9]\\d*$",
            organisationUnitRepository::existsByWikidata,
            organisationUnit::setWikidata,
            "wikidataFormatError",
            "wikidataExistsError"
        );

        IdentifierUtil.validateAndSetIdentifier(
            organisationUnitDTO.getNationalId(),
            organisationUnit.getId(),
            crisContextInformationService.readConfigurationForSystem()
                .organisationUnitNationalIdRegularExpression(),
            organisationUnitRepository::existsByNationalId,
            organisationUnit::setNationalId,
            "nationalIdFormatError",
            "nationalIdExistsError"
        );

        if (Objects.nonNull(organisationUnitDTO.getOldId())) {
            organisationUnit.getOldIds().add(organisationUnitDTO.getOldId());
        }

        setPostalAddressInfo(organisationUnit, organisationUnitDTO);

        var researchAreas = researchAreaService.getResearchAreasByIds(
            organisationUnitDTO.getResearchAreasId());

        RestorationSupport.reportMissingFromBulkLookup(organisationUnitDTO.getResearchAreasId(),
            researchAreas.stream().map(ResearchArea::getId).toList(), "researchAreasId",
            "restoreResearchAreaMissingMessage");

        organisationUnit.setResearchAreas(new HashSet<>(researchAreas));

        organisationUnit.setLocation(
            GeoLocationConverter.fromDTO(organisationUnitDTO.getLocation()));

        if (!StringUtil.valueExists(organisationUnit.getLocation().getAddress())) {
            var street = StringUtil.getStringContent(
                organisationUnit.getPostalAddress().getStreetAndNumber(),
                LanguageAbbreviations.SERBIAN);
            var city = StringUtil.getStringContent(organisationUnit.getPostalAddress().getCity(),
                LanguageAbbreviations.SERBIAN);
            var state = StringUtil.getStringContent(organisationUnit.getPostalAddress().getState(),
                LanguageAbbreviations.SERBIAN);

            var parts = new ArrayList<String>();
            if (StringUtil.valueExists(street)) {
                parts.add(street);
            }
            if (StringUtil.valueExists(city)) {
                parts.add(city);
            }
            if (StringUtil.valueExists(state)) {
                parts.add(state);
            }

            String address = String.join(", ", parts);

            organisationUnit.getLocation().setAddress(address);
        }

        organisationUnit.setContact(
            ContactConverter.fromDTO(organisationUnitDTO.getContact()));

        organisationUnit.setSector(organisationUnitDTO.getSector());
        organisationUnit.setStartup(
            Objects.requireNonNullElse(organisationUnitDTO.getStartup(), false));
        organisationUnit.setNumberOfEmployees(organisationUnitDTO.getNumberOfEmployees());
        organisationUnit.setDateEstablished(
            FlexibleDateConverter.fromDTONullable(organisationUnitDTO.getDateEstablished()));
        organisationUnit.setDateDissolved(
            FlexibleDateConverter.fromDTONullable(organisationUnitDTO.getDateDissolved()));

        if (Objects.nonNull(organisationUnit.getDateDissolved()) &&
            !FlexibleDate.isActiveOn(null, organisationUnit.getDateDissolved(), LocalDate.now())) {
            organisationUnit.setActive(false);
        } else {
            organisationUnit.setActive(
                Objects.requireNonNullElse(organisationUnitDTO.getActive(), false));
        }

        if (Objects.nonNull(organisationUnitDTO.getUris())) {
            IdentifierUtil.setUris(organisationUnit.getUris(), organisationUnitDTO.getUris());
        }

        if (Objects.nonNull(organisationUnitDTO.getAllowedThesisTypes())) {
            if (Objects.isNull(organisationUnit.getAllowedThesisTypes()) ||
                organisationUnit.getAllowedThesisTypes().isEmpty()) {
                for (var superInstitutionId : getSuperOUsHierarchyRecursive(
                    organisationUnit.getId())) {
                    var superOU = findOne(superInstitutionId);

                    if (superOU.getIsClientInstitutionDl()) {
                        organisationUnit.setIsClientInstitutionDl(true);
                        break;
                    }
                }
            }

            organisationUnit.setAllowedThesisTypes(
                organisationUnitDTO.getAllowedThesisTypes().stream().map(Enum::name)
                    .collect(Collectors.toSet()));
        }

        if (SessionUtil.isUserLoggedIn() && isAdminUser()) {
            organisationUnit.setLegalEntity(organisationUnitDTO.isLegalEntity());

            updateCrisConfiguration(organisationUnit, organisationUnitDTO);
            updateDlConfiguration(organisationUnit, organisationUnitDTO);
        }

        if (Objects.isNull(organisationUnit.getEmailConfigurations())) {
            organisationUnit.setEmailConfigurations(new HashMap<>());
        }

        var emailCrisConfig = new EmailConfiguration();
        var emailDlConfig = new EmailConfiguration();
        emailCrisConfig
            .setValidateEmailDomain(organisationUnitDTO.isValidatingEmailDomainCris());
        emailCrisConfig
            .setAllowSubdomains(organisationUnitDTO.isAllowingSubdomainsCris());

        emailDlConfig
            .setValidateEmailDomain(organisationUnitDTO.isValidatingEmailDomainDl());
        emailDlConfig
            .setAllowSubdomains(organisationUnitDTO.isAllowingSubdomainsDl());

        if ((emailCrisConfig.getValidateEmailDomain() &&
            !StringUtil.valueExists(organisationUnitDTO.getInstitutionEmailDomainCris()) ||
            emailDlConfig.getValidateEmailDomain() &&
                !StringUtil.valueExists(organisationUnitDTO.getInstitutionEmailDomainDl()))) {
            throw new IllegalArgumentException(
                "You have to specify the domain when domain validation is specified.");
        }

        emailCrisConfig
            .setInstitutionEmailDomain(organisationUnitDTO.getInstitutionEmailDomainCris());
        emailDlConfig
            .setInstitutionEmailDomain(organisationUnitDTO.getInstitutionEmailDomainDl());
        organisationUnit.setCrisConfig(emailCrisConfig);
        organisationUnit.setDlConfig(emailDlConfig);
    }

    /**
     * The postal address is an embeddable holding orphanRemoval collections, so it is never
     * replaced or set to null: Hibernate fails the flush once a managed collection is no longer
     * reachable from the owning entity. Everything is cleared and refilled in place instead.
     */
    private void setPostalAddressInfo(OrganisationUnit organisationUnit,
                                      OrganisationUnitRequestDTO organisationUnitDTO) {
        if (Objects.isNull(organisationUnit.getPostalAddress())) {
            organisationUnit.setPostalAddress(new PostalAddress());
        }

        var postalAddress = organisationUnit.getPostalAddress();
        var postalAddressDTO = organisationUnitDTO.getPostalAddress();

        postalAddress.getStreetAndNumber().clear();
        postalAddress.getCity().clear();
        postalAddress.getState().clear();

        if (Objects.isNull(postalAddressDTO)) {
            postalAddress.setPostalNumber(null);
            postalAddress.setCountry(null);
            return;
        }

        postalAddress.getStreetAndNumber().addAll(
            multilingualContentService.getMultilingualContent(
                postalAddressDTO.getStreetAndNumber())
        );

        postalAddress.getCity().addAll(
            multilingualContentService.getMultilingualContent(postalAddressDTO.getCity())
        );

        postalAddress.getState().addAll(
            multilingualContentService.getMultilingualContent(postalAddressDTO.getState())
        );

        postalAddress.setPostalNumber(postalAddressDTO.getPostalNumber());

        if (Objects.nonNull(postalAddressDTO.getCountryId()) &&
            postalAddressDTO.getCountryId() > 0) {
            postalAddress.setCountry(
                RestorationSupport.resolveOptional(
                    postalAddressDTO.getCountryId(), countryService,
                    countryService::findOne, "postalAddress.countryId",
                    "restoreCountryMissingMessage"));
        } else {
            postalAddress.setCountry(null);
        }
    }

    @Override
    @Transactional
    public boolean isIdentifierInUse(String identifier, Integer organisationUnitId) {
        return organisationUnitRepository.existsByScopusAfid(identifier, organisationUnitId) ||
            organisationUnitRepository.existsByOpenAlexId(identifier, organisationUnitId);
    }

    @Override
    @Transactional
    public List<Triple<String, List<MultilingualContentDTO>, String>> getSearchFields(
        Boolean onlyExportFields) {
        return searchFieldsLoader.getSearchFields("organisationUnitSearchFieldConfiguration.json",
            onlyExportFields);
    }

    @Override
    @Transactional
    public OrganisationUnit findOrganisationUnitByAccountingId(String accountingId) {
        return organisationUnitRepository.findApprovedOrganisationUnitByAccountingId(accountingId)
            .orElseThrow(
                () -> new NotFoundException(
                    "Organisation unit with accounting ID " + accountingId + " does not exist"));
    }

    @Override
    @Transactional
    @Nullable
    public OrganisationUnitIndex findOrganisationUnitByTaxNumber(String taxNumber) {
        if (Objects.isNull(taxNumber) || taxNumber.isBlank()) {
            return null;
        }

        var normalized = taxNumber.replaceAll("[^A-Za-z0-9]", "").toUpperCase();
        var nationalPart = (normalized.length() > 2 && Character.isLetter(normalized.charAt(0)) &&
            Character.isLetter(normalized.charAt(1))) ? normalized.substring(2) : normalized;

        return organisationUnitIndexRepository.findOrganisationUnitIndexByTaxNumberIn(
            List.of(normalized, nationalPart)).orElse(null);
    }

    @Override
    @Transactional
    public String setOrganisationUnitLogo(Integer organisationUnitId, ProfilePhotoOrLogoDTO logoDTO)
        throws IOException {
        if (ImageUtil.isMIMETypeInvalid(logoDTO.getFile(), true)) {
            throw new IllegalArgumentException("mimeTypeValidationFailed");
        }

        var organisationUnit = findOne(organisationUnitId);

        if (Objects.nonNull(organisationUnit.getLogo()) &&
            Objects.nonNull(organisationUnit.getLogo().getImageServerName()) &&
            !logoDTO.getFile().isEmpty()) {
            fileService.delete(organisationUnit.getLogo().getImageServerName());
        } else if (Objects.isNull(organisationUnit.getLogo())) {
            organisationUnit.setLogo(new ProfilePhotoOrLogo());
        }

        organisationUnit.getLogo().setTopOffset(logoDTO.getTop());
        organisationUnit.getLogo().setLeftOffset(logoDTO.getLeft());
        organisationUnit.getLogo().setHeight(logoDTO.getHeight());
        organisationUnit.getLogo().setWidth(logoDTO.getWidth());
        organisationUnit.getLogo().setBackgroundHex(logoDTO.getBackgroundHex().trim());

        var serverFilename = organisationUnit.getLogo().getImageServerName();
        if (!logoDTO.getFile().isEmpty()) {
            serverFilename =
                fileService.store(logoDTO.getFile(), UUID.randomUUID().toString());
            organisationUnit.getLogo().setImageServerName(serverFilename);
        }

        save(organisationUnit);
        return serverFilename;
    }

    @Override
    @Transactional
    public void removeOrganisationUnitLogo(Integer organisationUnitId) {
        var organisationUnit = findOne(organisationUnitId);

        if (Objects.nonNull(organisationUnit.getLogo()) &&
            Objects.nonNull(organisationUnit.getLogo().getImageServerName())) {
            fileService.delete(organisationUnit.getLogo().getImageServerName());
            organisationUnit.getLogo().setImageServerName(null);
            organisationUnit.getLogo().setTopOffset(null);
            organisationUnit.getLogo().setLeftOffset(null);
            organisationUnit.getLogo().setHeight(null);
            organisationUnit.getLogo().setWidth(null);
            organisationUnit.getLogo().setBackgroundHex(null);
        }

        save(organisationUnit);
    }

    @Override
    @Transactional
    public void indexOrganisationUnit(OrganisationUnit organisationUnit,
                                      Integer organisationUnitId) {
        organisationUnitIndexRepository.findOrganisationUnitIndexByDatabaseId(organisationUnitId)
            .ifPresent(index -> {
                indexOrganisationUnit(organisationUnit, index);
            });
    }

    @Override
    @Transactional
    public void indexOrganisationUnit(OrganisationUnit organisationUnit) {
        indexOrganisationUnit(organisationUnit,
            organisationUnitIndexRepository.findOrganisationUnitIndexByDatabaseId(
                organisationUnit.getId()).orElse(new OrganisationUnitIndex()));
    }

    @Override
    @Transactional
    public OrganisationUnit findRaw(Integer organisationUnitId) {
        return organisationUnitRepository.findRaw(organisationUnitId).orElseThrow(
            () -> new NotFoundException("Organisation Unit with given ID does not exist."));
    }

    private void indexOrganisationUnit(OrganisationUnit organisationUnit,
                                       OrganisationUnitIndex index) {
        index.setDatabaseId(organisationUnit.getId());
        index.setIsPubliclyVisible(
            PublicVisibility.isPubliclyVisible(organisationUnit.getApproveStatus(),
                organisationUnit.getPublicationCandidate()));

        indexCommonFields(organisationUnit, index);
        organisationUnitIndexRepository.save(index);
    }

    private void indexCommonFields(OrganisationUnit organisationUnit, OrganisationUnitIndex index) {
        indexMultilingualContent(index, organisationUnit, OrganisationUnit::getName,
            OrganisationUnitIndex::setNameSr,
            OrganisationUnitIndex::setNameOther);

        var srNameAbbreviation = new StringBuilder();
        var otherNameAbbreviation = new StringBuilder();
        multilingualContentService.buildLanguageStrings(srNameAbbreviation, otherNameAbbreviation,
            organisationUnit.getNameAbbreviation(), true);
        StringUtil.removeTrailingDelimiters(srNameAbbreviation, otherNameAbbreviation);

        index.setNameSr(index.getNameSr() + " " + srNameAbbreviation);
        index.setNameOther(index.getNameOther() + " " + otherNameAbbreviation);

        index.setNameSrSortable(index.getNameSr());
        index.setNameOtherSortable(index.getNameOther());

        index.setScopusAfid(
            (Objects.nonNull(organisationUnit.getScopusAfid()) &&
                !organisationUnit.getScopusAfid().isBlank()) ? organisationUnit.getScopusAfid() :
                null);
        index.setOpenAlexId(
            (Objects.nonNull(organisationUnit.getOpenAlexId()) &&
                !organisationUnit.getOpenAlexId().isBlank()) ? organisationUnit.getOpenAlexId() :
                null);
        index.setRor(organisationUnit.getRor());
        index.setRinggold(organisationUnit.getRinggold());

        indexMultilingualContent(index, organisationUnit, OrganisationUnit::getKeyword,
            OrganisationUnitIndex::setKeywordsSr,
            OrganisationUnitIndex::setKeywordsOther);

        var researchAreaSrContent = new StringBuilder();
        var researchAreaOtherContent = new StringBuilder();

        organisationUnit.getResearchAreas().forEach(
            researchArea -> multilingualContentService.buildLanguageStrings(researchAreaSrContent,
                researchAreaOtherContent,
                researchArea.getName(), true));

        StringUtil.removeTrailingDelimiters(researchAreaSrContent, researchAreaOtherContent);
        index.setResearchAreasSr(
            !researchAreaSrContent.isEmpty() ? researchAreaSrContent.toString() :
                researchAreaOtherContent.toString());
        index.setResearchAreasOther(
            !researchAreaOtherContent.isEmpty() ? researchAreaOtherContent.toString() :
                researchAreaSrContent.toString());

        indexBelongsToSuperOURelation(organisationUnit, index);

        index.getAllowedThesisTypes().clear();
        index.getAllowedThesisTypes().addAll(organisationUnit.getAllowedThesisTypes());

        index.setIsLegalEntity(organisationUnit.getLegalEntity());
        index.setIsClientInstitutionCris(organisationUnit.getIsClientInstitutionCris());
        index.setIsClientInstitutionDl(organisationUnit.getIsClientInstitutionDl());

        index.setEmployeeCount(involvementRepository.countActiveEmploymentsForInstitutions(
            getOrganisationUnitIdsFromSubHierarchy(organisationUnit.getId())));

        index.setTaxNumber(organisationUnit.getTaxNumber());
    }

    private void indexBelongsToSuperOURelation(OrganisationUnit organisationUnit,
                                               OrganisationUnitIndex index) {
        var belongsToRelation =
            organisationUnitsRelationRepository.getSuperOU(organisationUnit.getId());
        belongsToRelation.ifPresent(organisationUnitsRelation -> {
            indexMultilingualContent(index,
                organisationUnitsRelation.getTargetOrganisationUnit(),
                OrganisationUnit::getName,
                OrganisationUnitIndex::setSuperOUNameSr,
                OrganisationUnitIndex::setSuperOUNameOther);

            indexMultilingualContent(index,
                organisationUnitsRelation.getTargetOrganisationUnit(),
                OrganisationUnit::getName,
                OrganisationUnitIndex::setSuperOUNameSrSortable,
                OrganisationUnitIndex::setSuperOUNameOtherSortable);

            index.setSuperOUId(belongsToRelation.get().getTargetOrganisationUnit().getId());
        });
    }

    private void indexMultilingualContent(OrganisationUnitIndex index,
                                          OrganisationUnit organisationUnit,
                                          Function<OrganisationUnit, Set<MultiLingualContent>> contentExtractor,
                                          BiConsumer<OrganisationUnitIndex, String> srSetter,
                                          BiConsumer<OrganisationUnitIndex, String> otherSetter) {
        Set<MultiLingualContent> contentList = contentExtractor.apply(organisationUnit);

        var srContent = new StringBuilder();
        var otherContent = new StringBuilder();

        multilingualContentService.buildLanguageStrings(srContent, otherContent, contentList, true);

        StringUtil.removeTrailingDelimiters(srContent, otherContent);
        srSetter.accept(index,
            !srContent.isEmpty() ? srContent.toString() : otherContent.toString());
        otherSetter.accept(index,
            !otherContent.isEmpty() ? otherContent.toString() : srContent.toString());
    }

    @Override
    @Transactional
    public OrganisationUnitDTO editOrganisationalUnitApproveStatus(ApproveStatus approveStatus,
                                                                   Integer organisationUnitId) {
        OrganisationUnit organisationUnit =
            organisationUnitRepository.findByIdWithLangDataAndResearchArea(
                    organisationUnitId)
                .orElseThrow(
                    () -> new NotFoundException(
                        "Organisation units relation with given ID does not exist."));

        if (!organisationUnit.getApproveStatus().equals(ApproveStatus.REQUESTED)) {
            this.save(organisationUnit);
            return OrganisationUnitConverter.toDTO(organisationUnit);
        }

        organisationUnit.setApproveStatus(approveStatus);
        this.save(organisationUnit);

        if (ApproveStatus.APPROVED.equals(approveStatus)) {
            indexOrganisationUnit(organisationUnit);
        }

        applicationEventPublisher.publishEvent(new PublicVisibilityChangedEvent(
            EntityType.ORGANISATION_UNIT.name(), organisationUnitId,
            PublicVisibility.isPubliclyVisible(organisationUnit.getApproveStatus(),
                organisationUnit.getPublicationCandidate())));
        return OrganisationUnitConverter.toDTO(organisationUnit);
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = CachingConfiguration.OU_HIERARCHY_CACHE, allEntries = true)
    public void deleteOrganisationUnit(Integer organisationUnitId) {
        if (organisationUnitRepository.hasEmployees(organisationUnitId) ||
            organisationUnitRepository.hasThesis(organisationUnitId) ||
            organisationUnitRepository.hasRelation(organisationUnitId) ||
            organisationUnitRepository.hasInvolvement(organisationUnitId)) {
            throw new OrganisationUnitReferenceConstraintViolationException(
                "Organisation unit is already in use.");
        }

        delete(organisationUnitId);
        var index = organisationUnitIndexRepository.findOrganisationUnitIndexByDatabaseId(
            organisationUnitId);
        index.ifPresent(organisationUnitIndexRepository::delete);

        // TODO: Add listeners wherever this could raise a side effect (index-wise)
        applicationEventPublisher.publishEvent(
            new OrganisationUnitDeletedEvent(organisationUnitId));
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = CachingConfiguration.OU_HIERARCHY_CACHE, allEntries = true)
    public void forceDeleteOrganisationUnit(Integer organisationUnitId) {
        publishClientScopeChange(getOrganisationUnitIdsFromSubHierarchy(organisationUnitId));

        organisationUnitRepository.markPersonsOfOrganisationUnitChanged(organisationUnitId);
        organisationUnitRepository.markSubUnitsOfOrganisationUnitChanged(organisationUnitId);

        organisationUnitRepository.deleteInvolvementsForOrganisationUnit(organisationUnitId);
        organisationUnitRepository.deleteRelationsForOrganisationUnit(organisationUnitId);

        // Migrate to non-managed OU for theses
        migrateThesesToUnmanagedOU(organisationUnitId);

        applicationEventPublisher.publishEvent(
            new OrganisationUnitForceDeletionEvent(organisationUnitId));

        // Delete all institutional editors and their user account index
        organisationUnitRepository.fetchInstitutionalEditorsForOrganisationUnit(organisationUnitId)
            .forEach(user -> {
                user.setDeleted(true);
                userAccountIndexRepository.findByDatabaseId(user.getId())
                    .ifPresent(userAccountIndexRepository::delete);
            });

        delete(organisationUnitId);
        var index = organisationUnitIndexRepository.findOrganisationUnitIndexByDatabaseId(
            organisationUnitId);
        index.ifPresent(organisationUnitIndexRepository::delete);

        indexBulkUpdateService.removeIdFromListField("document_publication",
            "organisation_unit_ids",
            organisationUnitId);
    }

    public void migrateThesesToUnmanagedOU(Integer organisationUnitId) {
        var firstPage = fetchTheses(organisationUnitId, 0);

        for (int pageNumber = firstPage.getTotalPages() - 1; pageNumber >= 0; pageNumber--) {
            var chunk = pageNumber == 0 ? firstPage : fetchTheses(organisationUnitId, pageNumber);

            chunk.forEach((thesis) -> {
                thesis.getOrganisationUnit().getName().forEach(mc -> {
                    thesis.getExternalOrganisationUnitName().add(
                        new MultiLingualContent(mc.getLanguage(), mc.getContent(),
                            mc.getPriority()));
                });

                thesis.setOrganisationUnit(null);
            });
        }
    }

    private Page<Thesis> fetchTheses(Integer organisationUnitId, int pageNumber) {
        return organisationUnitRepository.fetchAllThesesForOU(organisationUnitId,
            PageRequest.of(pageNumber, 100, Sort.by(Sort.Direction.ASC, "id")));
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = CachingConfiguration.OU_HIERARCHY_CACHE, allEntries = true)
    public OrganisationUnitsRelation createOrganisationUnitsRelation(
        OrganisationUnitsRelationDTO relationDTO) {
        if (Objects.equals(relationDTO.getSourceOrganisationUnitId(),
            relationDTO.getTargetOrganisationUnitId())) {
            throw new SelfRelationException("Organisation unit cannot relate to itself.");
        }

        if (relationDTO.getRelationType().equals(OrganisationUnitRelationType.BELONGS_TO) &&
            organisationUnitsRelationRepository.getSuperOU(
                relationDTO.getSourceOrganisationUnitId()).isPresent()) {
            return new OrganisationUnitsRelation();
        }

        var newRelation = new OrganisationUnitsRelation();
        setCommonOURelationFields(newRelation, relationDTO);

        if (relationApprovedByDefault) {
            newRelation.setApproveStatus(ApproveStatus.APPROVED);
        } else {
            newRelation.setApproveStatus(ApproveStatus.REQUESTED);
        }

        var savedRelation = organisationUnitsRelationJPAService.save(newRelation);
        updateIndex(savedRelation);

        applicationEventPublisher.publishEvent(
            new OrganisationUnitSignificantChangeEvent(
                savedRelation.getSourceOrganisationUnit().getId()));
        publishClientScopeChange(savedRelation.getSourceOrganisationUnit());

        return savedRelation;
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = CachingConfiguration.OU_HIERARCHY_CACHE, allEntries = true)
    public OrganisationUnitsRelationDTO addSubOrganisationUnit(Integer sourceId, Integer targetId) {
        if (organisationUnitsRelationRepository.getSuperOU(targetId).isPresent()) {
            throw new OrganisationUnitReferenceConstraintViolationException(
                "Organisation unit already has a super relation.");
        } else if (sourceId.equals(targetId)) {
            throw new OrganisationUnitReferenceConstraintViolationException(
                "cyclicOrgUnitRelationLabel");
        }

        var newRelation = new OrganisationUnitsRelation();
        var creationDTO = new OrganisationUnitsRelationDTO() {{
            setSourceOrganisationUnitId(targetId);
            setTargetOrganisationUnitId(sourceId);
            setRelationType(OrganisationUnitRelationType.BELONGS_TO);
            setSourceAffiliationStatement(Collections.emptyList());
            setTargetAffiliationStatement(Collections.emptyList());
        }};
        setCommonOURelationFields(newRelation, creationDTO);
        newRelation.setApproveStatus(ApproveStatus.APPROVED);

        var savedRelation = organisationUnitsRelationRepository.save(newRelation);
        creationDTO.setId(savedRelation.getId());

        updateIndex(savedRelation);

        applicationEventPublisher.publishEvent(
            new OrganisationUnitSignificantChangeEvent(
                savedRelation.getSourceOrganisationUnit().getId()));
        publishClientScopeChange(savedRelation.getSourceOrganisationUnit());

        return creationDTO;
    }

    private void updateIndex(OrganisationUnitsRelation savedRelation) {
        var subOU = savedRelation.getSourceOrganisationUnit();
        var index =
            organisationUnitIndexRepository.findOrganisationUnitIndexByDatabaseId(subOU.getId());

        index.ifPresent(organisationUnitIndex -> {
            indexBelongsToSuperOURelation(savedRelation.getSourceOrganisationUnit(),
                organisationUnitIndex);
            organisationUnitIndex.setIsClientInstitutionCris(
                savedRelation.getTargetOrganisationUnit().getIsClientInstitutionCris());

            if (Objects.nonNull(subOU.getAllowedThesisTypes()) &&
                !subOU.getAllowedThesisTypes().isEmpty()) {
                organisationUnitIndex.setIsClientInstitutionDl(
                    savedRelation.getTargetOrganisationUnit().getIsClientInstitutionDl());
            }

            organisationUnitIndexRepository.save(organisationUnitIndex);
        });
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = CachingConfiguration.OU_HIERARCHY_CACHE, allEntries = true)
    public void editOrganisationUnitsRelation(OrganisationUnitsRelationDTO relationDTO,
                                              Integer id) {
        var relationToUpdate = findOrganisationUnitsRelationById(id);

        relationToUpdate.getSourceAffiliationStatement().clear();
        relationToUpdate.getTargetAffiliationStatement().clear();

        setCommonOURelationFields(relationToUpdate, relationDTO);

        organisationUnitsRelationJPAService.save(relationToUpdate);

        applicationEventPublisher.publishEvent(
            new OrganisationUnitSignificantChangeEvent(
                relationToUpdate.getSourceOrganisationUnit().getId()));
        publishClientScopeChange(relationToUpdate.getSourceOrganisationUnit());
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = CachingConfiguration.OU_HIERARCHY_CACHE, allEntries = true)
    public void deleteOrganisationUnitsRelation(Integer id) {
        var relationToDelete = findOrganisationUnitsRelationById(id);
        organisationUnitsRelationJPAService.delete(id);

        reindexSubUnitRelationsAndTerminateClientStatus(
            relationToDelete.getSourceOrganisationUnit());

        applicationEventPublisher.publishEvent(
            new OrganisationUnitSignificantChangeEvent(
                relationToDelete.getSourceOrganisationUnit().getId()));
        publishClientScopeChange(relationToDelete.getSourceOrganisationUnit());
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = CachingConfiguration.OU_HIERARCHY_CACHE, allEntries = true)
    public void deleteOrganisationUnitsRelation(Integer sourceOrganisationUnitId,
                                                Integer targetOrganisationUnitId) {
        var relations =
            organisationUnitsRelationRepository.findBySourceOrganisationUnitIdAndTargetOrganisationUnitIdAndRelationType(
                sourceOrganisationUnitId, targetOrganisationUnitId,
                OrganisationUnitRelationType.BELONGS_TO);
        if (relations.isEmpty()) {
            return;
        }

        var subOu = relations.getFirst().getSourceOrganisationUnit();
        reindexSubUnitRelationsAndTerminateClientStatus(subOu);

        organisationUnitsRelationRepository.delete(relations.getFirst());

        applicationEventPublisher.publishEvent(
            new OrganisationUnitSignificantChangeEvent(subOu.getId()));
        publishClientScopeChange(subOu);
    }

    private void reindexSubUnitRelationsAndTerminateClientStatus(
        OrganisationUnit organisationUnit) {
        var index = organisationUnitIndexRepository.findOrganisationUnitIndexByDatabaseId(
            organisationUnit.getId());
        index.ifPresent(organisationUnitIndex -> {
            organisationUnitIndex.setSuperOUId(null);
            organisationUnitIndex.setSuperOUNameSr(null);
            organisationUnitIndex.setSuperOUNameSrSortable(null);
            organisationUnitIndex.setSuperOUNameOther(null);
            organisationUnitIndex.setSuperOUNameOtherSortable(null);
            organisationUnitIndexRepository.save(organisationUnitIndex);
        });

        getOrganisationUnitIdsFromSubHierarchy(organisationUnit.getId()).forEach(
            organisationUnitId -> {
                var subOU = findOne(organisationUnitId);
                subOU.setIsClientInstitutionCris(false);

                if (Objects.isNull(subOU.getEmailConfigurations())) {
                    subOU.setEmailConfigurations(new HashMap<>());
                }

                subOU.getCrisConfig().setValidateEmailDomain(false);
                subOU.getCrisConfig().setAllowSubdomains(false);
                save(subOU);
            });
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = CachingConfiguration.OU_HIERARCHY_CACHE, allEntries = true)
    public void approveRelation(Integer relationId, Boolean approve) {
        var relationToApprove = findOrganisationUnitsRelationById(relationId);
        if (relationToApprove.getApproveStatus().equals(ApproveStatus.REQUESTED)) {
            relationToApprove.setApproveStatus(
                approve ? ApproveStatus.APPROVED : ApproveStatus.DECLINED);
        }
        organisationUnitsRelationJPAService.save(relationToApprove);
        publishClientScopeChange(relationToApprove.getSourceOrganisationUnit());
    }

    private void publishClientScopeChange(List<Integer> organisationUnitIds) {
        applicationEventPublisher.publishEvent(
            new ClientInstitutionScopeChangedEvent(organisationUnitIds));
    }

    private void publishClientScopeChange(OrganisationUnit organisationUnit) {
        if (Objects.nonNull(organisationUnit) && Objects.nonNull(organisationUnit.getId())) {
            publishClientScopeChange(List.of(organisationUnit.getId()));
        }
    }

    private void setCommonOURelationFields(OrganisationUnitsRelation relation,
                                           OrganisationUnitsRelationDTO relationDTO) {
        relation.setSourceAffiliationStatement(multilingualContentService.getMultilingualContent(
            relationDTO.getSourceAffiliationStatement()));
        relation.setTargetAffiliationStatement(multilingualContentService.getMultilingualContent(
            relationDTO.getTargetAffiliationStatement()));

        relation.setRelationType(relationDTO.getRelationType());
        relation.setDateFrom(FlexibleDateConverter.fromDTONullable(relationDTO.getDateFrom()));
        relation.setDateTo(FlexibleDateConverter.fromDTONullable(relationDTO.getDateTo()));

        relation.setSourceOrganisationUnit(
            findOrganisationUnitById(relationDTO.getSourceOrganisationUnitId()));
        relation.setTargetOrganisationUnit(
            findOrganisationUnitById(relationDTO.getTargetOrganisationUnitId()));

        if (relation.getTargetOrganisationUnit().getIsClientInstitutionCris() &&
            !relation.getSourceOrganisationUnit().getIsClientInstitutionCris()) {
            getOrganisationUnitIdsFromSubHierarchy(
                relation.getTargetOrganisationUnit().getId()).forEach(
                organisationUnitId -> {
                    var subOU = findOne(organisationUnitId);
                    subOU.setIsClientInstitutionCris(
                        relation.getTargetOrganisationUnit().getIsClientInstitutionCris());

                    if (Objects.isNull(subOU.getEmailConfigurations())) {
                        subOU.setEmailConfigurations(new HashMap<>());
                    }

                    subOU.getCrisConfig().setValidateEmailDomain(
                        relation.getTargetOrganisationUnit().getCrisConfig()
                            .getValidateEmailDomain());
                    subOU.getCrisConfig().setAllowSubdomains(
                        relation.getTargetOrganisationUnit().getCrisConfig().getAllowSubdomains());
                    save(subOU);
                });
        }
    }

    @Override
    @Transactional
    public void addRelationProofs(List<DocumentFileDTO> proofs, Integer relationId) {
        var relation = findOrganisationUnitsRelationById(relationId);
        proofs.forEach(proof -> {
            var documentFile = documentFileService.saveNewDocument(proof, false);
            relation.getProofs().add(documentFile);
            organisationUnitsRelationJPAService.save(relation);
        });
    }

    @Override
    @Transactional
    public void deleteRelationProof(Integer relationId, Integer proofId) {
        var documentFile = documentFileService.findDocumentFileById(proofId);
        documentFileService.delete(proofId);
        documentFileService.deleteDocumentFile(documentFile.getServerFilename());
    }

    @Override
    @Transactional
    public boolean recursiveCheckIfOrganisationUnitBelongsTo(Integer sourceOrganisationUnitId,
                                                             Integer targetOrganisationUnit) {
        List<OrganisationUnitsRelation> relationsToCheck =
            organisationUnitsRelationRepository.findBySourceOrganisationUnitIdAndRelationType(
                sourceOrganisationUnitId, OrganisationUnitRelationType.BELONGS_TO);

        while (!relationsToCheck.isEmpty()) {
            OrganisationUnitsRelation newTargetOrganisationUnit = relationsToCheck.remove(0);

            if (newTargetOrganisationUnit.getId().equals(targetOrganisationUnit)) {
                return true;
            }

            List<OrganisationUnitsRelation> newRelationToCheck =
                organisationUnitsRelationRepository.findBySourceOrganisationUnitIdAndRelationType(
                    newTargetOrganisationUnit.getId(), OrganisationUnitRelationType.BELONGS_TO);
            relationsToCheck.addAll(newRelationToCheck);

        }
        return false;
    }

    @Override
    @Transactional
    public boolean checkIfInstitutionalAdminsExist(Integer organisationUnitId) {
        return organisationUnitRepository.checkIfInstitutionalAdminsExist(organisationUnitId);
    }

    @Override
    @Async("reindexExecutor")
    @Transactional(readOnly = true)
    public CompletableFuture<Void> reindexOrganisationUnits(ReindexResumeState resumeState) {
        if (!resumeState.resume()) {
            organisationUnitIndexRepository.deleteAll();
        }

        FunctionalUtil.performBulkOperation(
            this::findAll,
            Sort.by(Sort.Direction.ASC, "id"),
            (organisationUnit) -> {
                if (resumeState.isIndexed(organisationUnit.getId())) {
                    return;
                }

                indexOrganisationUnit(organisationUnit,
                    new OrganisationUnitIndex());
            }
        );

        return null;
    }

    private boolean isAdminUser() {
        return Objects.requireNonNull(SessionUtil.getLoggedInUser())
            .getAuthority().getName().equals(UserRole.ADMIN.name());
    }

    private void updateCrisConfiguration(OrganisationUnit organisationUnit,
                                         OrganisationUnitRequestDTO dto) {
        if (!organisationUnit.getIsClientInstitutionCris().equals(dto.isClientInstitutionCris())) {
            organisationUnit.setIsClientInstitutionCris(dto.isClientInstitutionCris());
            publishClientScopeChange(organisationUnit);
            collectUpdatableSubOrganisationUnits(organisationUnit.getId(), false)
                .forEach(ouAndIndex ->
                    updateCrisConfigForSubUnit(ouAndIndex.b, ouAndIndex.a, dto));
        }
    }

    private void updateDlConfiguration(OrganisationUnit organisationUnit,
                                       OrganisationUnitRequestDTO dto) {
        if (!organisationUnit.getIsClientInstitutionDl().equals(dto.isClientInstitutionDl())) {
            organisationUnit.setIsClientInstitutionDl(dto.isClientInstitutionDl());
            publishClientScopeChange(organisationUnit);
            collectUpdatableSubOrganisationUnits(organisationUnit.getId(), true)
                .forEach(ouAndIndex ->
                    updateDlConfigForSubUnit(ouAndIndex.b, ouAndIndex.a, dto));
        }
    }

    @Override
    public List<Pair<OrganisationUnitIndex, OrganisationUnit>> collectUpdatableSubOrganisationUnits(
        Integer rootOuId,
        boolean onlyOnesThatHaveLibrary
    ) {
        Set<Integer> visited = new HashSet<>();
        List<OrganisationUnitIndex> collectedIndexes = new ArrayList<>();

        collectIndexesRecursive(rootOuId, onlyOnesThatHaveLibrary, visited, collectedIndexes);

        List<Integer> dbIds = collectedIndexes.stream()
            .map(OrganisationUnitIndex::getDatabaseId)
            .toList();

        var ouById = organisationUnitRepository.findAllById(dbIds)
            .stream()
            .collect(Collectors.toMap(OrganisationUnit::getId, ou -> ou));

        return collectedIndexes.stream()
            .map(idx -> new Pair<>(idx, ouById.get(idx.getDatabaseId())))
            .toList();
    }

    @Override
    public void migrateInstitutionInternalIdentifiers(InternalIdentifierMigrationDTO dto) {
        var institutionsToSave = new ArrayList<OrganisationUnit>();
        dto.oldToInternalIdMapping().forEach((key, value) ->
            organisationUnitRepository.findOrganisationUnitByOldIdsContains(key)
                .ifPresent(institution -> {
                    institution.getAccountingIds().add(String.valueOf(value));
                    institutionsToSave.add(institution);
                }));

        saveAll(institutionsToSave);
    }

    @Override
    public List<OrganisationUnit> getOrganisationUnitsByIds(List<Integer> institutionIds) {
        return organisationUnitRepository.findAllById(institutionIds);
    }

    private void collectIndexesRecursive(
        Integer organisationUnitId,
        boolean onlyOnesThatHaveLibrary,
        Set<Integer> visited,
        List<OrganisationUnitIndex> result
    ) {
        if (!visited.add(organisationUnitId)) {
            return;
        }

        var subIndexes =
            organisationUnitIndexRepository.findOrganisationUnitIndexesBySuperOUId(
                organisationUnitId,
                Pageable.unpaged()
            ).getContent();

        for (OrganisationUnitIndex subIndex : subIndexes) {

            if (onlyOnesThatHaveLibrary &&
                (Objects.isNull(subIndex.getAllowedThesisTypes()) ||
                    subIndex.getAllowedThesisTypes().isEmpty())) {
                continue;
            }

            result.add(subIndex);

            collectIndexesRecursive(subIndex.getDatabaseId(), onlyOnesThatHaveLibrary, visited,
                result);
        }
    }

    private void updateCrisConfigForSubUnit(OrganisationUnit subOU,
                                            OrganisationUnitIndex subOUIndex,
                                            OrganisationUnitRequestDTO dto) {
        subOU.setIsClientInstitutionCris(dto.isClientInstitutionCris());

        if (Objects.isNull(subOU.getEmailConfigurations())) {
            subOU.setEmailConfigurations(new HashMap<>());
        }

        subOU.getCrisConfig().setValidateEmailDomain(dto.isValidatingEmailDomainCris());
        subOU.getCrisConfig().setAllowSubdomains(dto.isAllowingSubdomainsCris());
        subOU.getCrisConfig().setInstitutionEmailDomain(dto.getInstitutionEmailDomainCris());
        save(subOU);

        if (Objects.nonNull(subOUIndex)) {
            subOUIndex.setIsClientInstitutionCris(subOU.getIsClientInstitutionCris());
            organisationUnitIndexRepository.save(subOUIndex);
        }
    }

    private void updateDlConfigForSubUnit(OrganisationUnit subOU,
                                          OrganisationUnitIndex subOUIndex,
                                          OrganisationUnitRequestDTO dto) {
        if (Objects.isNull(subOU.getAllowedThesisTypes()) ||
            subOU.getAllowedThesisTypes().isEmpty()) {
            return;
        }

        subOU.setIsClientInstitutionDl(dto.isClientInstitutionDl());

        if (Objects.isNull(subOU.getEmailConfigurations())) {
            subOU.setEmailConfigurations(new HashMap<>());
        }

        subOU.getDlConfig().setValidateEmailDomain(dto.isValidatingEmailDomainDl());
        subOU.getDlConfig().setAllowSubdomains(dto.isAllowingSubdomainsDl());
        subOU.getDlConfig().setInstitutionEmailDomain(dto.getInstitutionEmailDomainDl());
        save(subOU);

        if (Objects.nonNull(subOUIndex)) {
            subOUIndex.setIsClientInstitutionDl(subOU.getIsClientInstitutionDl());
            organisationUnitIndexRepository.save(subOUIndex);
        }
    }
}
