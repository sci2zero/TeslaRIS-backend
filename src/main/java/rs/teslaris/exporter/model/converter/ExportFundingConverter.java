package rs.teslaris.exporter.model.converter;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import rs.teslaris.core.export.ProjectExportSource;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.funding.FundingType;
import rs.teslaris.core.model.oaipmh.common.Identifier;
import rs.teslaris.core.model.oaipmh.common.OAMandate;
import rs.teslaris.core.model.oaipmh.dspaceinternal.Dim;
import rs.teslaris.core.model.oaipmh.dspaceinternal.DimField;
import rs.teslaris.core.model.oaipmh.dublincore.DC;
import rs.teslaris.core.model.oaipmh.dublincore.DCMultilingualContent;
import rs.teslaris.core.model.oaipmh.dublincore.DCType;
import rs.teslaris.core.model.oaipmh.funding.Amount;
import rs.teslaris.core.model.oaipmh.funding.Duration;
import rs.teslaris.core.model.oaipmh.funding.Funding;
import rs.teslaris.core.util.search.CollectionOperations;
import rs.teslaris.core.util.search.StringUtil;
import rs.teslaris.exporter.model.common.ExportFunding;
import rs.teslaris.exporter.model.common.ExportMonetaryAmount;
import rs.teslaris.exporter.model.common.ExportMultilingualContent;

public class ExportFundingConverter extends ExportConverterBase {

    private static final String FUNDING_TYPE_BASE =
        "https://www.openaire.eu/cerif-profile/vocab/OpenAIRE_Funding_Types#";

    private static final Map<FundingType, String> FUNDING_TYPE_TERMS = Map.ofEntries(
        Map.entry(FundingType.GRANT, "Grant"),
        Map.entry(FundingType.AWARD, "Award"),
        Map.entry(FundingType.CONTRACT, "Contract"),
        Map.entry(FundingType.TENDER, "Tender"),
        Map.entry(FundingType.GIFT, "Gift"),
        Map.entry(FundingType.INTERNAL_FUNDING, "InternalFunding"),
        Map.entry(FundingType.CALL, "Call"),
        Map.entry(FundingType.FUNDING_PROGRAM, "FundingProgramme"),
        Map.entry(FundingType.PROJECT, "Grant"),
        Map.entry(FundingType.EMPLOYMENT, "Contract"),
        Map.entry(FundingType.INSTITUTIONAL_FUNDING, "InternalFunding"),
        Map.entry(FundingType.RESOURCE_ALLOCATION, "InternalFunding"),
        Map.entry(FundingType.OTHER, "Grant")
    );

    private static final List<String> FUNDING_TERM_PRIORITY = List.of(
        "Grant", "Award", "Contract", "Tender", "Gift", "InternalFunding", "Call",
        "FundingProgramme"
    );

    public static ExportFunding toCommonExportModel(ProjectExportSource.FundingRecord funding,
                                                    boolean computeRelations) {
        var commonExportFunding = new ExportFunding();

        commonExportFunding.setDatabaseId(funding.id());
        commonExportFunding.setLastUpdated(funding.lastModification());
        commonExportFunding.setDeleted(funding.deleted());
        if (commonExportFunding.getDeleted()) {
            return commonExportFunding;
        }

        commonExportFunding.getOldIds().addAll(
            ExportProjectConverter.numericOldIds(funding.oldIds()));
        commonExportFunding.setName(
            ExportMultilingualContentConverter.toCommonExportModel(funding.name()));
        commonExportFunding.setNameAbbreviation(
            ExportMultilingualContentConverter.toCommonExportModel(funding.nameAbbreviation()));
        commonExportFunding.setDescription(
            ExportMultilingualContentConverter.toCommonExportModel(funding.description()));
        commonExportFunding.setKeywords(
            ExportMultilingualContentConverter.toCommonExportModel(funding.keywords()));
        commonExportFunding.setDoi(funding.doi());
        commonExportFunding.setGrantAgreementId(funding.grantAgreementId());
        commonExportFunding.setIdentifiers(
            ExportProjectConverter.toIdentifiers(funding.identifiers()));
        commonExportFunding.setUris(ExportProjectConverter.toList(funding.uris()));

        if (Objects.nonNull(funding.project())) {
            commonExportFunding.setProject(
                ExportProjectConverter.toCommonExportModel(funding.project(), false));
        }

        if (Objects.nonNull(funding.funder())) {
            commonExportFunding.setFunder(
                ExportOrganisationUnitConverter.toCommonExportModel(funding.funder(), false));
        }

        commonExportFunding.setDisplayFunder(
            ExportMultilingualContentConverter.toCommonExportModel(funding.displayFunder()));
        commonExportFunding.setDisplayCall(
            ExportMultilingualContentConverter.toCommonExportModel(funding.displayCall()));
        commonExportFunding.setDisplayProgram(
            ExportMultilingualContentConverter.toCommonExportModel(funding.displayProgram()));
        commonExportFunding.setFundingCallName(toContent(funding.fundingCallName()));
        commonExportFunding.setFundingProgramName(toContent(funding.fundingProgramName()));

        if (Objects.nonNull(funding.fundingTypes())) {
            commonExportFunding.setFundingTypes(new HashSet<>(funding.fundingTypes()));
        }

        commonExportFunding.setAmount(ExportProjectConverter.toMonetaryAmount(funding.amount()));
        commonExportFunding.setCompetitive(funding.competitive());
        commonExportFunding.setRenewable(funding.renewable());
        commonExportFunding.setDateSubmitted(FlexibleDate.validCopyOf(funding.dateSubmitted()));
        commonExportFunding.setDateAwarded(FlexibleDate.validCopyOf(funding.dateAwarded()));
        commonExportFunding.setDateFrom(FlexibleDate.validCopyOf(funding.dateFrom()));
        commonExportFunding.setDateTo(FlexibleDate.validCopyOf(funding.dateTo()));
        commonExportFunding.setOaMandated(funding.oaMandated());
        commonExportFunding.setOaMandateUrl(funding.oaMandateUrl());
        commonExportFunding.setInternalInvestment(funding.internalInvestment());
        if (Objects.nonNull(funding.researchAreaIds())) {
            commonExportFunding.setResearchAreaIds(new ArrayList<>(funding.researchAreaIds()));
        }

        if (computeRelations) {
            commonExportFunding.getRelatedInstitutionIds().addAll(funding.institutionIds());
            commonExportFunding.getActivelyRelatedInstitutionIds()
                .addAll(funding.institutionIds());
        }

        return commonExportFunding;
    }

    private static List<ExportMultilingualContent> toContent(Set<MultiLingualContent> content) {
        return ExportMultilingualContentConverter.toCommonExportModel(
            Objects.nonNull(content) ? content : Set.of());
    }

    public static Funding toOpenaireModel(ExportFunding exportFunding,
                                          boolean supportLegacyIdentifiers,
                                          List<String> supportedLanguages) {
        var funding = new Funding();

        funding.setOldId(ExportProjectConverter.oaiReference("Fundings",
            exportFunding.getOldIds(), exportFunding.getDatabaseId(), supportLegacyIdentifiers));
        funding.setType(FUNDING_TYPE_BASE +
            FUNDING_TYPE_TERMS.get(dominantType(exportFunding.getFundingTypes())));

        ExportMultilingualContentConverter.setFieldFromPriorityContent(
            exportFunding.getNameAbbreviation().stream(),
            Function.identity(),
            funding::setAcronym
        );

        funding.setName(
            ExportMultilingualContentConverter.toOpenaireModel(exportFunding.getName()));
        funding.setAmount(toAmount(exportFunding.getAmount()));

        var identifiers = new ArrayList<Identifier>();
        ExportProjectConverter.addIdentifier(identifiers, exportFunding.getGrantAgreementId(),
            ExportProjectConverter.GRANT_AGREEMENT_TYPE);
        ExportProjectConverter.addIdentifier(identifiers, exportFunding.getDoi(),
            ExportProjectConverter.DOI_TYPE);
        funding.setIdentifiers(ExportProjectConverter.nullIfEmpty(identifiers));

        funding.setDescription(
            ExportMultilingualContentConverter.toOpenaireModel(exportFunding.getDescription()));
        funding.setKeywords(ExportProjectConverter.toKeywords(exportFunding.getKeywords()));

        var funder = ExportProjectConverter.organisationParticipant(exportFunding.getFunder(),
            null, supportLegacyIdentifiers);

        if (Objects.nonNull(funder)) {
            funding.setFunders(List.of(funder));
        }

        funding.setDuration(toDuration(exportFunding));
        funding.setOaMandates(toOaMandates(exportFunding));

        return funding;
    }

    public static DC toDCModel(ExportFunding exportFunding, boolean supportLegacyIdentifiers,
                               List<String> supportedLanguages) {
        var dcFunding = new DC();
        dcFunding.getSource().add(repositoryName);
        dcFunding.getType().add(
            new DCType("FUNDING", null, dominantType(exportFunding.getFundingTypes()).name()));

        if (supportLegacyIdentifiers && Objects.nonNull(exportFunding.getOldIds()) &&
            !exportFunding.getOldIds().isEmpty()) {
            dcFunding.getIdentifier().add(
                legacyIdentifierPrefix + exportFunding.getOldIds().stream().findFirst().get());
        }

        dcFunding.getIdentifier().add(identifierPrefix + exportFunding.getDatabaseId());

        if (StringUtil.valueExists(exportFunding.getGrantAgreementId())) {
            dcFunding.getIdentifier().add(exportFunding.getGrantAgreementId());
        }

        if (StringUtil.valueExists(exportFunding.getDoi())) {
            dcFunding.getIdentifier().add("https://doi.org/" + exportFunding.getDoi());
        }

        CollectionOperations.getIntersection(clientLanguages, supportedLanguages).forEach(lang -> {
            dcFunding.getIdentifier()
                .add(baseFrontendUrl + lang + "/funding/" + exportFunding.getDatabaseId());
        });

        addContentToList(
            exportFunding.getName(),
            ExportMultilingualContent::getContent,
            ExportMultilingualContent::getLanguageTag,
            (content, languageTag) -> dcFunding.getTitle()
                .add(new DCMultilingualContent(content, languageTag))
        );

        addContentToList(
            exportFunding.getNameAbbreviation(),
            ExportMultilingualContent::getContent,
            ExportMultilingualContent::getLanguageTag,
            (content, languageTag) -> dcFunding.getTitle()
                .add(new DCMultilingualContent(content, languageTag))
        );

        addContentToList(
            exportFunding.getDescription(),
            ExportMultilingualContent::getContent,
            ExportMultilingualContent::getLanguageTag,
            (content, languageTag) -> dcFunding.getDescription()
                .add(new DCMultilingualContent(content, languageTag))
        );

        addContentToList(
            exportFunding.getKeywords(),
            keywordSet -> keywordSet.getContent().replace("\n", "; "),
            ExportMultilingualContent::getLanguageTag,
            (content, languageTag) -> dcFunding.getSubject()
                .add(new DCMultilingualContent(content, languageTag))
        );

        addContentToList(
            funderNames(exportFunding),
            ExportMultilingualContent::getContent,
            ExportMultilingualContent::getLanguageTag,
            (content, languageTag) -> dcFunding.getPublisher()
                .add(new DCMultilingualContent(content, languageTag))
        );

        ExportProjectConverter.addDate(dcFunding.getDate(), exportFunding.getDateFrom());
        ExportProjectConverter.addDate(dcFunding.getDate(), exportFunding.getDateTo());

        if (Objects.nonNull(exportFunding.getAmount()) &&
            StringUtil.valueExists(exportFunding.getAmount().getCurrencyCode())) {
            dcFunding.getFormat().add(exportFunding.getAmount().getAmount() + " " +
                exportFunding.getAmount().getCurrencyCode());
        }

        if (Boolean.TRUE.equals(exportFunding.getOaMandated()) &&
            StringUtil.valueExists(exportFunding.getOaMandateUrl())) {
            dcFunding.getRights().add(exportFunding.getOaMandateUrl());
        }

        return dcFunding;
    }

    public static Dim toDIMModel(ExportFunding exportFunding, boolean supportLegacyIdentifiers,
                                 List<String> supportedLanguages) {
        var dimFunding = new Dim();

        if (supportLegacyIdentifiers && Objects.nonNull(exportFunding.getOldIds()) &&
            !exportFunding.getOldIds().isEmpty()) {
            dimFunding.getFields().add(
                new DimField("dc", "identifier", "internal", null, null, null,
                    legacyIdentifierPrefix +
                        exportFunding.getOldIds().stream().findFirst().get()));
        } else {
            dimFunding.getFields().add(
                new DimField("dc", "identifier", "internal", null, null, null,
                    identifierPrefix + exportFunding.getDatabaseId()));
        }

        dimFunding.getFields().add(new DimField("dc", "type",
            dominantType(exportFunding.getFundingTypes()).name(), null, null, null, "FUNDING"));

        if (StringUtil.valueExists(exportFunding.getGrantAgreementId())) {
            dimFunding.getFields().add(new DimField("dc", "identifier", "other", null, null, null,
                exportFunding.getGrantAgreementId()));
        }

        if (StringUtil.valueExists(exportFunding.getDoi())) {
            dimFunding.getFields().add(new DimField("dc", "identifier", "doi", null, null, null,
                exportFunding.getDoi()));
        }

        ExportProjectConverter.addDimContent(dimFunding, "title", null, exportFunding.getName());
        ExportProjectConverter.addDimContent(dimFunding, "title", "alternative",
            exportFunding.getNameAbbreviation());
        ExportProjectConverter.addDimContent(dimFunding, "description", "abstract",
            exportFunding.getDescription());
        ExportProjectConverter.addDimContent(dimFunding, "subject", null,
            exportFunding.getKeywords());
        ExportProjectConverter.addDimContent(dimFunding, "publisher", null,
            funderNames(exportFunding));

        ExportProjectConverter.addDimDate(dimFunding, exportFunding.getDateFrom());
        ExportProjectConverter.addDimDate(dimFunding, exportFunding.getDateTo());

        return dimFunding;
    }

    static FundingType dominantType(Set<FundingType> fundingTypes) {
        if (Objects.isNull(fundingTypes) || fundingTypes.isEmpty()) {
            return FundingType.GRANT;
        }

        return fundingTypes.stream()
            .filter(FUNDING_TYPE_TERMS::containsKey)
            .min(Comparator.comparingInt(
                type -> FUNDING_TERM_PRIORITY.indexOf(FUNDING_TYPE_TERMS.get(type))))
            .orElse(FundingType.GRANT);
    }

    private static Amount toAmount(ExportMonetaryAmount monetaryAmount) {
        if (Objects.isNull(monetaryAmount) ||
            !StringUtil.valueExists(monetaryAmount.getCurrencyCode())) {
            return null;
        }

        return new Amount(monetaryAmount.getAmount(), monetaryAmount.getCurrencyCode());
    }

    private static Duration toDuration(ExportFunding exportFunding) {
        var startDate = ExportProjectConverter.isoDate(exportFunding.getDateFrom());
        var endDate = ExportProjectConverter.isoDate(exportFunding.getDateTo());

        if (Objects.isNull(startDate) && Objects.isNull(endDate)) {
            return null;
        }

        return new Duration(startDate, endDate);
    }

    private static List<OAMandate> toOaMandates(ExportFunding exportFunding) {
        if (Objects.isNull(exportFunding.getOaMandated())) {
            return null;
        }

        return List.of(new OAMandate(exportFunding.getOaMandated(),
            StringUtil.valueExists(exportFunding.getOaMandateUrl()) ?
                exportFunding.getOaMandateUrl() : null));
    }

    private static List<ExportMultilingualContent> funderNames(ExportFunding exportFunding) {
        if (Objects.nonNull(exportFunding.getFunder()) &&
            Objects.nonNull(exportFunding.getFunder().getName()) &&
            !exportFunding.getFunder().getName().isEmpty()) {
            return exportFunding.getFunder().getName();
        }

        return exportFunding.getDisplayFunder();
    }
}
