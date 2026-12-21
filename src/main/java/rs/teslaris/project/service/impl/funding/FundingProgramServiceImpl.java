package rs.teslaris.project.service.impl.funding;

import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.json.JsonData;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.document.DocumentFileConverter;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.MonetaryAmount;
import rs.teslaris.core.model.document.AccessRights;
import rs.teslaris.core.service.impl.JPAServiceImpl;
import rs.teslaris.core.service.interfaces.commontypes.CurrencyService;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.commontypes.ResearchAreaService;
import rs.teslaris.core.service.interfaces.commontypes.SearchService;
import rs.teslaris.core.service.interfaces.document.DocumentFileService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.util.exceptionhandling.exception.DateRangeException;
import rs.teslaris.core.util.exceptionhandling.exception.ReferenceConstraintException;
import rs.teslaris.core.util.functional.FunctionalUtil;
import rs.teslaris.core.util.reindex.ReindexResumeState;
import rs.teslaris.core.util.search.StringUtil;
import rs.teslaris.project.converter.funding.FundingProgramConverter;
import rs.teslaris.project.dto.funding.FundingProgramDTO;
import rs.teslaris.project.indexmodel.funding.FundingProgramIndex;
import rs.teslaris.project.indexrepository.funding.FundingProgramIndexRepository;
import rs.teslaris.project.model.funding.FundingProgram;
import rs.teslaris.project.repository.funding.FundingProgramRepository;
import rs.teslaris.project.service.interfaces.funding.FundingProgramService;

@Service
@RequiredArgsConstructor
public class FundingProgramServiceImpl extends JPAServiceImpl<FundingProgram>
    implements FundingProgramService {

    private final FundingProgramRepository fundingProgramRepository;

    private final DocumentFileService documentFileService;

    private final SearchService<FundingProgramIndex> searchService;

    private final MultilingualContentService multilingualContentService;

    private final ResearchAreaService researchAreaService;

    private final OrganisationUnitService organisationUnitService;

    private final CurrencyService currencyService;

    private final FundingProgramIndexRepository fundingProgramIndexRepository;


    @Override
    protected JpaRepository<FundingProgram, Integer> getEntityRepository() {
        return fundingProgramRepository;
    }

    @Override
    public Page<FundingProgramIndex> searchFundingPrograms(List<String> tokens, LocalDate dateFrom,
                                                           LocalDate dateTo, boolean onlyActive,
                                                           Integer funderId,
                                                           Pageable pageable) {
        return searchService.runQuery(
            buildSimpleSearchQuery(tokens, dateFrom, dateTo, onlyActive, funderId),
            pageable, FundingProgramIndex.class, "funding_program");
    }

    @Override
    @Transactional(readOnly = true)
    public FundingProgramDTO readFundingProgram(Integer fundingProgramId) {
        return FundingProgramConverter.toDTO(findOne(fundingProgramId));
    }

    @Override
    @Transactional
    public FundingProgram createFundingProgram(FundingProgramDTO fundingProgramDTO) {
        var newFundingProgram = new FundingProgram();

        setCommonFields(newFundingProgram, fundingProgramDTO);

        var savedFundingProgram = save(newFundingProgram);

        fundingProgramIndexRepository.save(
            indexCommonFields(savedFundingProgram, new FundingProgramIndex()));

        return savedFundingProgram;
    }

    @Override
    @Transactional
    public void updateFundingProgram(Integer fundingProgramId,
                                     FundingProgramDTO fundingProgramDTO) {
        var fundingProgramToUpdate = findOne(fundingProgramId);

        clearCommonFields(fundingProgramToUpdate);
        setCommonFields(fundingProgramToUpdate, fundingProgramDTO);

        fundingProgramIndexRepository.findFundingProgramIndexByDatabaseId(fundingProgramId)
            .ifPresent(index -> {
                indexCommonFields(fundingProgramToUpdate, index);
                fundingProgramIndexRepository.save(index);
            });
    }

    @Override
    @Transactional
    public void deleteFundingProgram(Integer fundingProgramId) {
        if (fundingProgramRepository.hasFundingCalls(fundingProgramId)) {
            throw new ReferenceConstraintException("fundingProgramHasCallsMessage");
        }

        delete(fundingProgramId);

        var index =
            fundingProgramIndexRepository.findFundingProgramIndexByDatabaseId(fundingProgramId);
        index.ifPresent(fundingProgramIndexRepository::delete);
    }

    @Override
    @Transactional
    public DocumentFileResponseDTO addFundingProgramDocument(Integer fundingProgramId,
                                                             DocumentFileDTO program) {
        var fundingProgram = findOne(fundingProgramId);
        program.setAccessRights(AccessRights.ALL_RIGHTS_RESERVED); // TODO: should we keep this?
        var documentFile = documentFileService.saveNewDocument(program, false);
        fundingProgram.getProgramDocuments().add(documentFile);

        save(fundingProgram);

        return DocumentFileConverter.toDTO(documentFile);
    }

    @Override
    @Transactional
    public DocumentFileResponseDTO updateFundingProgramDocument(DocumentFileDTO updatedProgram) {
        updatedProgram.setAccessRights(
            AccessRights.ALL_RIGHTS_RESERVED); // TODO: should we keep this?
        return documentFileService.editDocumentFile(updatedProgram, false);
    }

    @Override
    @Transactional
    public void deleteFundingProgramDocument(Integer programFileId, Integer fundingProgramId) {
        var documentFile = documentFileService.findOne(programFileId);
        var fundingProgram = findOne(fundingProgramId);
        fundingProgram.getProgramDocuments().remove(documentFile);

        documentFileService.delete(programFileId);
        save(fundingProgram);
    }

    @Override
    @Transactional(readOnly = true)
    public CompletableFuture<Void> reindexFundingPrograms(ReindexResumeState resumeState) {
        if (!resumeState.resume()) {
            fundingProgramIndexRepository.deleteAll();
        }

        FunctionalUtil.processAllPages(
            100,
            Sort.by(Sort.Direction.ASC, "id"),
            this::findAll,
            fundingProgram -> {
                if (resumeState.isIndexed(fundingProgram.getId())) {
                    return;
                }

                indexFundingProgram(fundingProgram, new FundingProgramIndex());
            }
        );

        return CompletableFuture.completedFuture(null);
    }

    @Override
    @Transactional(readOnly = true)
    public void indexFundingProgram(FundingProgram fundingProgram, FundingProgramIndex index) {
        indexCommonFields(fundingProgram, index);
        fundingProgramIndexRepository.save(index);
    }

    private void setCommonFields(FundingProgram fundingProgram,
                                 FundingProgramDTO fundingProgramDTO) {
        if (!FlexibleDate.isRangeOrdered(
            FlexibleDateConverter.fromDTONullable(fundingProgramDTO.getDateFrom()),
            FlexibleDateConverter.fromDTONullable(fundingProgramDTO.getDateTo()))) {
            throw new DateRangeException(
                "Funding program must opened before closing.");
        }

        fundingProgram.setName(
            multilingualContentService.getMultilingualContent(fundingProgramDTO.getName()));
        fundingProgram.setDescription(
            multilingualContentService.getMultilingualContent(fundingProgramDTO.getDescription()));
        fundingProgram.setObjectives(
            multilingualContentService.getMultilingualContent(fundingProgramDTO.getObjectives()));
        fundingProgram.setNameAbbreviation(multilingualContentService.getMultilingualContent(
            fundingProgramDTO.getNameAbbreviation()));
        fundingProgram.setKeywords(
            multilingualContentService.getMultilingualContent(fundingProgramDTO.getKeywords()));

        var researchAreas = researchAreaService.getResearchAreasByIds(
            fundingProgramDTO.getResearchAreasId().stream().toList());
        fundingProgram.setResearchAreas(new HashSet<>(researchAreas));

        fundingProgram.setFunder(organisationUnitService.findOne(fundingProgramDTO.getFunderId()));

        fundingProgram.setTypes(fundingProgramDTO.getFundingTypes());

        if (Objects.nonNull(fundingProgramDTO.getTotalAmount())) {
            if (Objects.isNull(fundingProgram.getTotalAmount())) {
                fundingProgram.setTotalAmount(new MonetaryAmount());
            }

            fundingProgram.getTotalAmount().setCurrency(
                currencyService.findOne(fundingProgramDTO.getTotalAmount().getCurrencyId()));
            fundingProgram.getTotalAmount()
                .setAmount(fundingProgramDTO.getTotalAmount().getAmount());
        } else {
            fundingProgram.setTotalAmount(null);
        }

        fundingProgram.setDateFrom(
            FlexibleDateConverter.fromDTONullable(fundingProgramDTO.getDateFrom()));
        fundingProgram.setDateTo(
            FlexibleDateConverter.fromDTONullable(fundingProgramDTO.getDateTo()));
        fundingProgram.setUris(fundingProgramDTO.getUris());
        fundingProgram.setOaMandated(fundingProgramDTO.getOaMandated());
        fundingProgram.setOaMandateUrl(fundingProgramDTO.getOaMandateUrl());
    }

    private void clearCommonFields(FundingProgram fundingProgram) {
        fundingProgram.getName().clear();
        fundingProgram.getDescription().clear();
        fundingProgram.getObjectives().clear();
        fundingProgram.getNameAbbreviation().clear();
        fundingProgram.getKeywords().clear();
        fundingProgram.getResearchAreas().clear();
    }

    private FundingProgramIndex indexCommonFields(FundingProgram fundingProgram,
                                                  FundingProgramIndex index) {
        var srContent = new StringBuilder();
        var otherContent = new StringBuilder();

        multilingualContentService.buildLanguageStrings(srContent, otherContent,
            fundingProgram.getName(), true);

        if (srContent.isEmpty() && !otherContent.isEmpty()) {
            srContent.append(otherContent);
        } else if (!srContent.isEmpty() && otherContent.isEmpty()) {
            otherContent.append(srContent);
        }

        multilingualContentService.buildLanguageStrings(srContent, otherContent,
            fundingProgram.getNameAbbreviation(), false);

        StringUtil.removeTrailingDelimiters(srContent, otherContent);
        index.setNameSr(!srContent.isEmpty() ? srContent.toString() : otherContent.toString());
        index.setNameSrSortable(index.getNameSr());
        index.setNameOther(
            !otherContent.isEmpty() ? otherContent.toString() : srContent.toString());
        index.setNameOtherSortable(index.getNameOther());

        if (Objects.nonNull(fundingProgram.getFunder())) {
            indexFunderFields(fundingProgram, index);
        } else {
            index.setFunderId(null);
            index.setFunderNameSrSortable("");
            index.setFunderNameOtherSortable("");
        }

        index.setDatabaseId(fundingProgram.getId());
        index.setDateFrom(FlexibleDate.toLocalDate(fundingProgram.getDateFrom()));
        index.setDateFromDisplay(FlexibleDate.toISOString(fundingProgram.getDateFrom()));
        index.setDateTo(FlexibleDate.toLocalDateEnd(fundingProgram.getDateTo()));
        index.setDateToDisplay(FlexibleDate.toISOString(fundingProgram.getDateTo()));

        if (Objects.nonNull(fundingProgram.getTotalAmount())) {
            index.setTotalAmount(fundingProgram.getTotalAmount().getAmount());
            index.setCurrencySymbol(fundingProgram.getTotalAmount().getCurrency().getSymbol());
        }

        return index;
    }

    private void indexFunderFields(FundingProgram fundingProgram,
                                   FundingProgramIndex index) {
        var srContent = new StringBuilder();
        var otherContent = new StringBuilder();

        multilingualContentService.buildLanguageStrings(srContent, otherContent,
            fundingProgram.getFunder().getName(), true);

        if (srContent.isEmpty() && !otherContent.isEmpty()) {
            srContent.append(otherContent);
        } else if (!srContent.isEmpty() && otherContent.isEmpty()) {
            otherContent.append(srContent);
        }

        multilingualContentService.buildLanguageStrings(srContent, otherContent,
            fundingProgram.getFunder().getNameAbbreviation(), false);

        StringUtil.removeTrailingDelimiters(srContent, otherContent);
        index.setFunderNameSr(
            !srContent.isEmpty() ? srContent.toString() : otherContent.toString());
        index.setFunderNameSrSortable(index.getFunderNameSr());
        index.setFunderNameOther(
            !otherContent.isEmpty() ? otherContent.toString() : srContent.toString());
        index.setFunderNameOtherSortable(index.getFunderNameOther());

        index.setFunderId(fundingProgram.getFunder().getId());
    }

    private Query buildSimpleSearchQuery(List<String> tokens,
                                         LocalDate dateFrom,
                                         LocalDate dateTo,
                                         boolean onlyActive,
                                         Integer funderId) {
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
                                            mq -> mq.field("funder_name_sr")
                                                .query(token.replace("\"", ""))))
                                        .should(sb -> sb.matchPhrase(
                                            mq -> mq.field("funder_name_other")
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
                                        mq -> mq.field("funder_name_sr")
                                            .value(StringUtil.performSimpleLatinPreprocessing(
                                                wildcard) + "*")
                                            .caseInsensitive(true)))
                                    .should(sb -> sb.wildcard(
                                        mq -> mq.field("funder_name_other")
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
                                        mq -> mq.field("funder_name_sr")
                                            .value(
                                                StringUtil.performSimpleLatinPreprocessing(token) +
                                                    "*")
                                            .caseInsensitive(true)))
                                    .should(sb -> sb.wildcard(
                                        mq -> mq.field("funder_name_other")
                                            .value(wildcard)
                                            .caseInsensitive(true)))
                                    .should(sb -> sb.match(
                                        mq -> mq.field("funder_name_sr")
                                            .query(token)))
                                    .should(sb -> sb.match(
                                        mq -> mq.field("funder_name_other")
                                            .query(token)))
                                ));
                            }
                        });

                        return eq.minimumShouldMatch(
                            Integer.toString(minShouldMatch)
                        );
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

            if (Objects.nonNull(funderId)) {
                b.must(sb -> sb.term(
                    m -> m.field("funder_id").value(funderId)
                ));
            }

            return b;
        })))._toQuery();
    }
}
