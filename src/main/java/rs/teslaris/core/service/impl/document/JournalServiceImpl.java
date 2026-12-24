package rs.teslaris.core.service.impl.document;

import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import jakarta.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.text.StringEscapeUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.applicationevent.PersonContributionsChangeEvent;
import rs.teslaris.core.applicationevent.RevisionCreateEvent;
import rs.teslaris.core.applicationevent.RevisionType;
import rs.teslaris.core.converter.document.PublicationSeriesConverter;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.document.JournalBasicAdditionDTO;
import rs.teslaris.core.dto.document.JournalDTO;
import rs.teslaris.core.dto.document.JournalResponseDTO;
import rs.teslaris.core.dto.document.PersonContributionDTO;
import rs.teslaris.core.indexmodel.DocumentPublicationType;
import rs.teslaris.core.indexmodel.EntityType;
import rs.teslaris.core.indexmodel.JournalIndex;
import rs.teslaris.core.indexrepository.DocumentPublicationIndexRepository;
import rs.teslaris.core.indexrepository.JournalIndexRepository;
import rs.teslaris.core.model.commontypes.Language;
import rs.teslaris.core.model.document.ArticleCollectionSeriesType;
import rs.teslaris.core.model.document.Journal;
import rs.teslaris.core.model.document.PublicationSeries;
import rs.teslaris.core.repository.document.JournalRepository;
import rs.teslaris.core.repository.document.PublicationSeriesRepository;
import rs.teslaris.core.repository.institution.CommissionRepository;
import rs.teslaris.core.service.impl.document.cruddelegate.JournalJPAServiceImpl;
import rs.teslaris.core.service.interfaces.commontypes.IndexBulkUpdateService;
import rs.teslaris.core.service.interfaces.commontypes.LanguageService;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.commontypes.SearchService;
import rs.teslaris.core.service.interfaces.document.JournalService;
import rs.teslaris.core.service.interfaces.person.PersonContributionService;
import rs.teslaris.core.util.exceptionhandling.exception.JournalReferenceConstraintViolationException;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.core.util.functional.FunctionalUtil;
import rs.teslaris.core.util.migration.MigrationContext;
import rs.teslaris.core.util.reindex.ReindexResumeState;
import rs.teslaris.core.util.search.StringUtil;
import rs.teslaris.core.util.visibility.PublicVisibility;
import rs.teslaris.core.util.visibility.PublicVisibilityQueries;
import rs.teslaris.core.util.visibility.VisibilityFilter;

@Service
@Slf4j
@Traceable
public class JournalServiceImpl extends PublicationSeriesServiceImpl implements JournalService {

    private final JournalJPAServiceImpl journalJPAService;

    private final SearchService<JournalIndex> searchService;

    private final JournalIndexRepository journalIndexRepository;

    private final JournalRepository journalRepository;

    private final DocumentPublicationIndexRepository documentPublicationIndexRepository;

    private final CommissionRepository commissionRepository;


    @Autowired
    public JournalServiceImpl(PublicationSeriesRepository publicationSeriesRepository,
                              MultilingualContentService multilingualContentService,
                              LanguageService languageService,
                              PersonContributionService personContributionService,
                              IndexBulkUpdateService indexBulkUpdateService,
                              ApplicationEventPublisher applicationEventPublisher,
                              JournalJPAServiceImpl journalJPAService,
                              SearchService<JournalIndex> searchService,
                              JournalIndexRepository journalIndexRepository,
                              JournalRepository journalRepository,
                              DocumentPublicationIndexRepository documentPublicationIndexRepository,
                              CommissionRepository commissionRepository) {
        super(publicationSeriesRepository, multilingualContentService, languageService,
            personContributionService, indexBulkUpdateService, applicationEventPublisher);
        this.journalJPAService = journalJPAService;
        this.searchService = searchService;
        this.journalIndexRepository = journalIndexRepository;
        this.journalRepository = journalRepository;
        this.documentPublicationIndexRepository = documentPublicationIndexRepository;
        this.commissionRepository = commissionRepository;
    }


    @Override
    public boolean exists(Integer id) {
        return journalJPAService.exists(id);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<JournalResponseDTO> readAllJournals(Pageable pageable) {
        return journalJPAService.findAll(pageable).map(PublicationSeriesConverter::toDTO);
    }

    @Override
    public Page<JournalIndex> searchJournals(List<String> tokens, Pageable pageable,
                                             Integer institutionId, Integer commissionId,
                                             VisibilityFilter visibilityFilter) {
        return searchService.runQuery(PublicVisibilityQueries.restrictForCurrentUser(
                buildSimpleSearchQuery(tokens, institutionId, commissionId), visibilityFilter),
            pageable, JournalIndex.class, "journal");
    }

    @Override
    @Transactional(readOnly = true)
    public JournalResponseDTO readJournal(Integer journalId) {
        Journal journal;
        try {
            journal = journalJPAService.findOne(journalId);
        } catch (NotFoundException e) {
            journalIndexRepository.findJournalIndexByDatabaseId(journalId)
                .ifPresent(journalIndexRepository::delete);
            throw e;
        }

        if (PublicVisibility.isHiddenFromCurrentUser(journal.getPublicationCandidate())) {
            throw new NotFoundException("Journal with given ID does not exist.");
        }

        return PublicationSeriesConverter.toDTO(journal);
    }

    @Override
    @Nullable
    public JournalIndex readJournalByIssn(String eIssn, String printIssn) {
        boolean isEissnBlank = (Objects.isNull(eIssn) || eIssn.isBlank());
        boolean isPrintIssnBlank = (Objects.isNull(printIssn) || printIssn.isBlank());

        if (isEissnBlank && isPrintIssnBlank) {
            return null;
        }

        if (isEissnBlank) {
            eIssn = printIssn;
        } else if (isPrintIssnBlank) {
            printIssn = eIssn;
        }

        return journalIndexRepository.findJournalIndexByeISSNOrPrintISSN(eIssn, printIssn)
            .orElse(null);
    }

    @Override
    public JournalIndex readJournalByIdentifiers(String eIssn, String printIssn,
                                                 String openAlexId) {
        return journalIndexRepository.findByAnyIdentifiers(eIssn, printIssn, openAlexId)
            .orElse(null);
    }

    @Override
    @Transactional
    public Journal findJournalById(Integer journalId) {
        return journalJPAService.findOne(journalId);
    }

    @Override
    @Transactional
    public Journal findRaw(Integer journalId) {
        return journalRepository.findRaw(journalId)
            .orElseThrow(() -> new NotFoundException("Journal with given ID does not exist."));
    }

    @Override
    @Transactional
    public Optional<Journal> tryToFindById(Integer journalId) {
        return journalRepository.findById(journalId);
    }

    @Override
    @Transactional
    public Journal findJournalByOldId(Integer journalId) {
        return journalRepository.findByOldIdsContains(journalId).orElse(null);
    }

    @Override
    @Transactional
    public Journal createJournal(JournalDTO journalDTO, Boolean index) {
        var journal = new Journal();

        var oldContributorIds = clearPublicationSeriesCommonFields(journal);
        setPublicationSeriesCommonFields(journal, journalDTO);
        setJournalRelatedFields(journal, journalDTO, oldContributorIds);

        var savedJournal = journalJPAService.save(journal);

        if (!MigrationContext.isActive()) {
            applicationEventPublisher.publishEvent(
                new RevisionCreateEvent(
                    EntityType.JOURNAL.name(),
                    savedJournal.getId(),
                    null,
                    PublicationSeriesConverter.toDTO(savedJournal),
                    RevisionType.CREATE
                )
            );
        }

        if (index) {
            indexJournal(journal, new JournalIndex());
        }

        return savedJournal;
    }

    @Override
    @Transactional
    public Journal createJournal(JournalBasicAdditionDTO journalDTO) {
        var journal = new Journal();

        journal.setTitle(multilingualContentService.getMultilingualContent(journalDTO.getTitle()));
        journal.setEISSN(journalDTO.getEISSN());
        journal.setPrintISSN(journalDTO.getPrintISSN());

        var savedJournal = journalJPAService.save(journal);
        indexJournal(journal,
            journalIndexRepository.findJournalIndexByDatabaseId(journal.getId())
                .orElse(new JournalIndex()));

        return savedJournal;
    }

    @Override
    @Transactional
    public void updateJournal(Integer journalId, JournalDTO journalDTO) {
        var journalToUpdate = journalJPAService.findOne(journalId);

        if (!MigrationContext.isActive()) {
            applicationEventPublisher.publishEvent(
                new RevisionCreateEvent(
                    EntityType.JOURNAL.name(),
                    journalId,
                    PublicationSeriesConverter.toDTO(journalToUpdate),
                    journalDTO,
                    RevisionType.UPDATE
                )
            );
        }

        journalToUpdate.getLanguages().clear();

        var oldContributorIds = clearPublicationSeriesCommonFields(journalToUpdate);
        setPublicationSeriesCommonFields(journalToUpdate, journalDTO);
        setJournalRelatedFields(journalToUpdate, journalDTO, oldContributorIds);

        var indexToUpdate = journalIndexRepository.findJournalIndexByDatabaseId(journalId)
            .orElse(new JournalIndex());
        indexJournal(journalToUpdate, indexToUpdate);

        journalJPAService.save(journalToUpdate);
    }

    @Override
    @Transactional
    public void deleteJournal(Integer journalId) {
        if (journalRepository.hasPublication(journalId) ||
            publicationSeriesRepository.hasProceedings(journalId)) {
            throw new JournalReferenceConstraintViolationException(
                "PublicationSeries with given ID is already in use.");
        }

        var journal = journalJPAService.findOne(journalId);
        publicationSeriesRepository.deletePublicationSeriesContributions(journalId);
        updateIndexedPersonContributions(journal);

        journalJPAService.delete(journalId);
        var index = journalIndexRepository.findJournalIndexByDatabaseId(journalId);
        index.ifPresent(journalIndexRepository::delete);
    }

    @Override
    @Transactional
    public void forceDeleteJournal(Integer journalId) {
        journalRepository.deleteAllPublicationsInJournal(journalId);
        publicationSeriesRepository.unbindProceedings(journalId);

        journalJPAService.delete(journalId);

        var index = journalIndexRepository.findJournalIndexByDatabaseId(journalId);
        index.ifPresent(journalIndexRepository::delete);

        documentPublicationIndexRepository.deleteByJournalIdAndType(journalId,
            DocumentPublicationType.JOURNAL_PUBLICATION.name());

        indexBulkUpdateService.removeIdFromRecord("document_publication", "publication_series_id",
            journalId);
    }

    @Override
    @Async("reindexExecutor")
    @Transactional(readOnly = true)
    public CompletableFuture<Void> reindexJournals(ReindexResumeState resumeState) {
        if (!resumeState.resume()) {
            journalIndexRepository.deleteAll();
        }

        FunctionalUtil.performBulkOperation(
            journalJPAService::findAll,
            Sort.by(Sort.Direction.ASC, "id"),
            (journal) -> {
                if (resumeState.isIndexed(journal.getId())) {
                    return;
                }

                indexJournal(journal, new JournalIndex());
            }
        );

        return null;
    }

    private void setJournalRelatedFields(Journal journal, JournalDTO journalDTO,
                                         HashSet<Integer> oldContributorIds) {
        if (Objects.isNull(journalDTO.getType())) {
            throw new IllegalArgumentException("Journal type cannot be null");
        }

        journal.setType(journalDTO.getType());

        if (Objects.nonNull(journalDTO.getContributions())) {
            personContributionService.setPersonPublicationSeriesContributionsForJournal(journal,
                journalDTO);

            oldContributorIds.addAll(journalDTO.getContributions().stream()
                .map(PersonContributionDTO::getPersonId)
                .filter(Objects::nonNull).toList());

            applicationEventPublisher.publishEvent(
                new PersonContributionsChangeEvent(oldContributorIds));
        }
    }

    @Override
    @Transactional
    public void indexJournal(Journal journal) {
        journalIndexRepository.findJournalIndexByDatabaseId(journal.getId()).ifPresent(index -> {
            indexJournal(journal, index);
        });
    }

    @Override
    @Transactional
    public void indexJournal(Journal journal, JournalIndex index) {
        index.setActivitiesCount(0);

        index.setDatabaseId(journal.getId());
        index.setIsPubliclyVisible(
            PublicVisibility.isPubliclyVisible(journal.getPublicationCandidate()));
        indexCommonFields(journal, index);
        reindexJournalVolatileInformation(journal.getId());

        journalIndexRepository.save(index);
    }

    @Override
    @Transactional
    public void reindexJournalVolatileInformation(Integer journalId) {
        journalIndexRepository.findJournalIndexByDatabaseId(journalId).ifPresent(journalIndex -> {
            journalIndex.setRelatedInstitutionIds(
                journalRepository.findInstitutionIdsByJournalIdAndAuthorContribution(journalId)
                    .stream().toList());
            journalIndex.setClassifiedBy(
                commissionRepository.findCommissionsThatClassifiedJournal(journalId));

            journalIndex.setHasPublications(Objects.nonNull(journalId) &&
                (documentPublicationIndexRepository.countByJournalId(journalId) > 0));

            journalIndexRepository.save(journalIndex);
        });
    }

    @Override
    @Transactional
    public void addOldId(Integer id, Integer oldId) {
        var journal = findOne(id);
        journal.getOldIds().add(oldId);
        save(journal);
    }

    @Override
    @Transactional
    public void save(Journal journal) {
        journalRepository.save(journal);
    }

    @Override
    @Transactional
    public PublicationSeries findOrCreatePublicationSeries(String[] line,
                                                           String defaultLanguageTag,
                                                           String journalName,
                                                           String eIssn, String printIssn,
                                                           boolean issnSpecified) {
        var publicationSeries =
            issnSpecified ? findPublicationSeriesByIssn(eIssn, printIssn) : null;

        if (Objects.isNull(publicationSeries)) {
            var defaultLanguage =
                languageService.findLanguageByCode(defaultLanguageTag);
            publicationSeries =
                findJournalByJournalName(journalName, defaultLanguage, eIssn, printIssn);
        }

        if (issnSpecified &&
            publicationSeries.getPrintISSN().equals(publicationSeries.getEISSN()) &&
            !eIssn.equals(printIssn)) {
            publicationSeries.setEISSN(eIssn);
            publicationSeries.setPrintISSN(printIssn);
            save(publicationSeries);
        }

        return publicationSeries;
    }

    @Override
    @Transactional
    public Journal findJournalByJournalName(String journalName,
                                            Language defaultLanguage,
                                            String eIssn, String printIssn) {
        var potentialHits = searchJournals(
            Arrays.stream(journalName.split(" ")).toList(), PageRequest.of(0, 20),
            null, null).getContent();

        for (var potentialHit : potentialHits) {
            for (var title : potentialHit.getTitleOther().split("\\|")) {
                if (title.equalsIgnoreCase(journalName)) { // is equalsIgnoreCase ok here?
                    var publicationSeries = findJournalById(potentialHit.getDatabaseId());

                    // TODO: is this ok?
                    if (Objects.isNull(publicationSeries.getEISSN()) ||
                        publicationSeries.getEISSN().isEmpty() ||
                        publicationSeries.getEISSN().equals(publicationSeries.getPrintISSN())) {
                        publicationSeries.setEISSN(eIssn);
                    }

                    if (Objects.isNull(publicationSeries.getPrintISSN()) ||
                        publicationSeries.getPrintISSN().isEmpty() ||
                        publicationSeries.getPrintISSN().equals(publicationSeries.getEISSN())) {
                        publicationSeries.setPrintISSN(printIssn);
                    }

                    indexJournal(publicationSeries, potentialHit);
                    return journalRepository.save(publicationSeries);
                }
            }
        }

        return createNewJournal(journalName, defaultLanguage, eIssn, printIssn);
    }

    private Journal createNewJournal(String journalName, Language defaultLanguage,
                                     String eIssn, String printIssn) {
        var newJournal = new JournalDTO();
        newJournal.setTitle(List.of(new MultilingualContentDTO(defaultLanguage.getId(),
            defaultLanguage.getLanguageCode(), StringEscapeUtils.unescapeHtml4(journalName), 1)));
        newJournal.setNameAbbreviation(new ArrayList<>());
        newJournal.setContributions(new ArrayList<>());
        newJournal.setEissn(eIssn);
        newJournal.setPrintISSN(printIssn);
        newJournal.setLanguageIds(Set.of(defaultLanguage.getId()));
        newJournal.setType(ArticleCollectionSeriesType.JOURNAL);

        return createJournal(newJournal, true);
    }

    private void indexCommonFields(Journal journal, JournalIndex index) {
        var srContent = new StringBuilder();
        var otherContent = new StringBuilder();

        multilingualContentService.buildLanguageStrings(srContent, otherContent,
            journal.getTitle(), true);
        multilingualContentService.buildLanguageStrings(srContent, otherContent,
            journal.getNameAbbreviation(), false);

        StringUtil.removeTrailingDelimiters(srContent, otherContent);
        index.setTitleSr(!srContent.isEmpty() ? srContent.toString() : otherContent.toString());
        index.setTitleSrSortable(index.getTitleSr());
        index.setTitleOther(
            !otherContent.isEmpty() ? otherContent.toString() : srContent.toString());
        index.setTitleOtherSortable(index.getTitleOther());
        index.setEISSN(journal.getEISSN());
        index.setPrintISSN(journal.getPrintISSN());
        index.setOpenAlexId(journal.getOpenAlexId());

        index.setRelatedInstitutionIds(
            journalRepository.findInstitutionIdsByJournalIdAndAuthorContribution(journal.getId())
                .stream().toList());
        index.setClassifiedBy(
            commissionRepository.findCommissionsThatClassifiedJournal(journal.getId()));

        journal.getContributions().forEach(contribution -> {
            if (Objects.nonNull(contribution.getDateFrom()) ||
                Objects.nonNull(contribution.getDateTo()) ||
                (Objects.nonNull(contribution.getResearchAreas()) &&
                    !contribution.getResearchAreas().isEmpty())) {
                index.setActivitiesCount(index.getActivitiesCount() + 1);
            }
        });
    }

    private Query buildSimpleSearchQuery(List<String> tokens,
                                         Integer institutionId,
                                         Integer commissionId) {

        var minShouldMatch = computeMinimumShouldMatch(tokens.size());

        return BoolQuery.of(q -> {
            var textValueTokens = new ArrayList<String>();

            tokens.forEach(token -> {
                if (token.contains("\\-") &&
                    issnPattern.matcher(token.replace("\\-", "-")).matches()) {

                    String normalizedToken = token.replace("\\-", "-");

                    q.should(s -> s.wildcard(w ->
                        w.field("e_issn").value(normalizedToken)
                    ));
                    q.should(s -> s.wildcard(w ->
                        w.field("print_issn").value(normalizedToken)
                    ));

                } else if (token.contains("\\-") &&
                    partialIssnPattern.matcher(token.replace("\\-", "-")).matches()) {

                    String normalizedToken = token.replace("\\-", "-");

                    q.should(s -> s.prefix(p ->
                        p.field("e_issn").value(normalizedToken)
                    ));
                    q.should(s -> s.prefix(p ->
                        p.field("print_issn").value(normalizedToken)
                    ));
                } else {
                    textValueTokens.add(token);
                }
            });

            if (!textValueTokens.isEmpty()) {
                q.must(mainBool -> mainBool.bool(main -> {
                    main.should(srBool -> srBool.bool(sr -> {
                        textValueTokens.forEach(token -> {
                            if (token.startsWith("\\\"") && token.endsWith("\\\"")) {
                                sr.must(m -> m.matchPhrase(mp ->
                                    mp.field("title_sr")
                                        .query(token.replace("\\\"", ""))
                                ));
                            } else if (token.endsWith("\\*") || token.endsWith(".")) {
                                var wildcard = token.replace("\\*", "").replace(".", "");
                                sr.should(s -> s.wildcard(w ->
                                    w.field("title_sr")
                                        .value(
                                            StringUtil.performSimpleLatinPreprocessing(wildcard) +
                                                "*")
                                        .caseInsensitive(true)
                                ));
                            } else {
                                var normalized = StringUtil.performSimpleLatinPreprocessing(token);
                                sr.should(s -> s.wildcard(w ->
                                    w.field("title_sr")
                                        .value(normalized + "*")
                                        .caseInsensitive(true)
                                ));
                                sr.should(s -> s.match(m ->
                                    m.field("title_sr")
                                        .query(token)
                                ));
                            }

                        });

                        return sr.minimumShouldMatch(minShouldMatch);
                    }));

                    main.should(otherBool -> otherBool.bool(other -> {
                        textValueTokens.forEach(token -> {
                            if (token.startsWith("\\\"") && token.endsWith("\\\"")) {
                                other.must(m -> m.matchPhrase(mp ->
                                    mp.field("title_other")
                                        .query(token.replace("\\\"", ""))
                                ));
                            } else if (token.endsWith("\\*") || token.endsWith(".")) {
                                var wildcard = token.replace("\\*", "").replace(".", "");
                                other.should(s -> s.wildcard(w ->
                                    w.field("title_other")
                                        .value(wildcard + "*")
                                        .caseInsensitive(true)
                                ));
                            } else {
                                other.should(s -> s.wildcard(w ->
                                    w.field("title_other")
                                        .value(token + "*")
                                        .caseInsensitive(true)
                                ));
                                other.should(s -> s.match(m ->
                                    m.field("title_other")
                                        .query(token)
                                ));
                            }

                        });

                        return other.minimumShouldMatch(minShouldMatch);
                    }));

                    return main.minimumShouldMatch("1");
                }));
            }

            if (Objects.nonNull(institutionId) && institutionId > 0) {
                q.filter(f -> f.term(t ->
                    t.field("related_institution_ids").value(institutionId)
                ));
            }

            if (Objects.nonNull(commissionId)) {
                q.mustNot(mn -> mn.term(t ->
                    t.field("classified_by").value(commissionId)
                ));
            }

            return q;
        })._toQuery();
    }

    private String computeMinimumShouldMatch(int tokensCount) {
        if (tokensCount <= 1) {
            return "1";
        }

        if (tokensCount <= 6) {
            return String.valueOf(tokensCount);
        }

        return String.valueOf((int) Math.floor(tokensCount * 0.75));
    }
}
