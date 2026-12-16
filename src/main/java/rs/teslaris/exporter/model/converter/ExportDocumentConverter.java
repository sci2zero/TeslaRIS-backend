package rs.teslaris.exporter.model.converter;

import com.google.common.base.Functions;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import rs.teslaris.core.export.ProjectExportSource;
import rs.teslaris.core.indexmodel.DocumentPublicationType;
import rs.teslaris.core.indexrepository.DocumentPublicationIndexRepository;
import rs.teslaris.core.model.commontypes.BaseEntity;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.document.AccessRights;
import rs.teslaris.core.model.document.Document;
import rs.teslaris.core.model.document.DocumentContributionType;
import rs.teslaris.core.model.document.DocumentFile;
import rs.teslaris.core.model.document.EventContributionType;
import rs.teslaris.core.model.document.GeneticMaterial;
import rs.teslaris.core.model.document.IntangibleProduct;
import rs.teslaris.core.model.document.IntellectualProperty;
import rs.teslaris.core.model.document.JournalPublication;
import rs.teslaris.core.model.document.License;
import rs.teslaris.core.model.document.MaterialProduct;
import rs.teslaris.core.model.document.Monograph;
import rs.teslaris.core.model.document.MonographPublication;
import rs.teslaris.core.model.document.PerformanceRelatedOutput;
import rs.teslaris.core.model.document.PerformanceRelatedOutputType;
import rs.teslaris.core.model.document.PersonContribution;
import rs.teslaris.core.model.document.PersonDocumentContribution;
import rs.teslaris.core.model.document.Proceedings;
import rs.teslaris.core.model.document.ProceedingsPublication;
import rs.teslaris.core.model.document.Publisher;
import rs.teslaris.core.model.document.ResourceType;
import rs.teslaris.core.model.document.Thesis;
import rs.teslaris.core.model.oaipmh.common.MultilingualContent;
import rs.teslaris.core.model.oaipmh.common.PersonAttributes;
import rs.teslaris.core.model.oaipmh.dspaceinternal.Dim;
import rs.teslaris.core.model.oaipmh.dspaceinternal.DimField;
import rs.teslaris.core.model.oaipmh.dublincore.Contributor;
import rs.teslaris.core.model.oaipmh.dublincore.DC;
import rs.teslaris.core.model.oaipmh.dublincore.DCMultilingualContent;
import rs.teslaris.core.model.oaipmh.dublincore.DCType;
import rs.teslaris.core.model.oaipmh.etdms.Degree;
import rs.teslaris.core.model.oaipmh.etdms.ETDMSThesis;
import rs.teslaris.core.model.oaipmh.etdms.LevelType;
import rs.teslaris.core.model.oaipmh.etdms.ThesisType;
import rs.teslaris.core.model.oaipmh.marc21.ControlField;
import rs.teslaris.core.model.oaipmh.marc21.DataField;
import rs.teslaris.core.model.oaipmh.marc21.Marc21;
import rs.teslaris.core.model.oaipmh.marc21.SubField;
import rs.teslaris.core.model.oaipmh.publication.Institution;
import rs.teslaris.core.model.oaipmh.publication.PartOf;
import rs.teslaris.core.model.oaipmh.publication.Publication;
import rs.teslaris.core.model.oaipmh.publication.PublishedIn;
import rs.teslaris.core.repository.document.DocumentRepository;
import rs.teslaris.core.repository.document.ThesisResearchOutputRepository;
import rs.teslaris.core.util.exceptionhandling.exception.LoadingException;
import rs.teslaris.core.util.functional.Triple;
import rs.teslaris.core.util.persistence.IdentifierUtil;
import rs.teslaris.core.util.search.CollectionOperations;
import rs.teslaris.core.util.search.StringUtil;
import rs.teslaris.exporter.model.common.ExportContribution;
import rs.teslaris.exporter.model.common.ExportDocument;
import rs.teslaris.exporter.model.common.ExportDocumentFile;
import rs.teslaris.exporter.model.common.ExportEvent;
import rs.teslaris.exporter.model.common.ExportMultilingualContent;
import rs.teslaris.exporter.model.common.ExportPerson;
import rs.teslaris.exporter.model.common.ExportPersonName;
import rs.teslaris.exporter.model.common.ExportPublicationType;
import rs.teslaris.exporter.model.common.ExportPublisher;

@Component
@Slf4j
public class ExportDocumentConverter extends ExportConverterBase {

    private static DocumentRepository documentRepository;

    private static DocumentPublicationIndexRepository documentPublicationIndexRepository;

    private static ThesisResearchOutputRepository thesisResearchOutputRepository;

    private static ProjectExportSource projectExportSource;


    @Autowired
    public ExportDocumentConverter(DocumentRepository documentRepository,
                                   DocumentPublicationIndexRepository documentPublicationIndexRepository,
                                   ThesisResearchOutputRepository thesisResearchOutputRepository,
                                   ProjectExportSource projectExportSource) {
        ExportDocumentConverter.documentRepository = documentRepository;
        ExportDocumentConverter.documentPublicationIndexRepository =
            documentPublicationIndexRepository;
        ExportDocumentConverter.thesisResearchOutputRepository = thesisResearchOutputRepository;
        ExportDocumentConverter.projectExportSource = projectExportSource;
    }

    public static ExportDocument toCommonExportModel(IntangibleProduct intangibleProduct,
                                                     boolean computeRelations) {
        var commonExportDocument = new ExportDocument();
        commonExportDocument.setType(ExportPublicationType.INTANGIBLE_PRODUCT);

        setBaseFields(commonExportDocument, intangibleProduct);
        if (commonExportDocument.getDeleted()) {
            return commonExportDocument;
        }

        setCommonFields(commonExportDocument, intangibleProduct, computeRelations);

        commonExportDocument.setIntangibleProductType(intangibleProduct.getIntangibleProductType());
        commonExportDocument.setNumber(intangibleProduct.getInternalNumber());
        addPublisherInfo(commonExportDocument, intangibleProduct.getPublisher());

        return commonExportDocument;
    }

    public static ExportDocument toCommonExportModel(MaterialProduct materialProduct,
                                                     boolean computeRelations) {
        var commonExportDocument = new ExportDocument();
        commonExportDocument.setType(ExportPublicationType.MATERIAL_PRODUCT);

        setBaseFields(commonExportDocument, materialProduct);
        if (commonExportDocument.getDeleted()) {
            return commonExportDocument;
        }

        setCommonFields(commonExportDocument, materialProduct, computeRelations);

        commonExportDocument.setNumber(materialProduct.getInternalNumber());
        commonExportDocument.setMaterialProductType(materialProduct.getMaterialProductType());

        addPublisherInfo(commonExportDocument, materialProduct.getPublisher());

        return commonExportDocument;
    }

    public static ExportDocument toCommonExportModel(GeneticMaterial geneticMaterial,
                                                     boolean computeRelations) {
        var commonExportDocument = new ExportDocument();
        commonExportDocument.setType(ExportPublicationType.GENETIC_MATERIAL);

        setBaseFields(commonExportDocument, geneticMaterial);
        if (commonExportDocument.getDeleted()) {
            return commonExportDocument;
        }

        setCommonFields(commonExportDocument, geneticMaterial, computeRelations);

        commonExportDocument.setNumber(geneticMaterial.getInternalNumber());
        commonExportDocument.setGeneticMaterialType(geneticMaterial.getGeneticMaterialType());

        addPublisherInfo(commonExportDocument, geneticMaterial.getPublisher());

        return commonExportDocument;
    }

    public static ExportDocument toCommonExportModel(
        PerformanceRelatedOutput performanceRelatedOutput,
        boolean computeRelations) {
        var commonExportDocument = new ExportDocument();
        commonExportDocument.setType(ExportPublicationType.PERFORMANCE_RELATED_OUTPUT);

        setBaseFields(commonExportDocument, performanceRelatedOutput);
        if (commonExportDocument.getDeleted()) {
            return commonExportDocument;
        }

        setCommonFields(commonExportDocument, performanceRelatedOutput, computeRelations);

        commonExportDocument.setPerformanceRelatedOutputType(performanceRelatedOutput.getType());
        if (performanceRelatedOutput.getType() ==
            PerformanceRelatedOutputType.NON_RESEARCH_PRESENTATION) {
            commonExportDocument.setInvitedTalk(isInvitedTalk(performanceRelatedOutput));
        }

        return commonExportDocument;
    }

    // True when one of the authors is an invited speaker of the output's event.
    private static boolean isInvitedTalk(PerformanceRelatedOutput performanceRelatedOutput) {
        var event = performanceRelatedOutput.getEvent();
        if (Objects.isNull(event) || Objects.isNull(event.getContributions())) {
            return false;
        }

        var invitedSpeakerIds = event.getContributions().stream()
            .filter(contribution ->
                contribution.getContributionType() == EventContributionType.INVITED_SPEAKER &&
                    Objects.nonNull(contribution.getPerson()))
            .map(contribution -> contribution.getPerson().getId())
            .collect(Collectors.toSet());
        if (invitedSpeakerIds.isEmpty()) {
            return false;
        }

        return performanceRelatedOutput.getContributors().stream()
            .anyMatch(contribution ->
                contribution.getContributionType() == DocumentContributionType.AUTHOR &&
                    Objects.nonNull(contribution.getPerson()) &&
                    invitedSpeakerIds.contains(contribution.getPerson().getId()));
    }

    public static ExportDocument toCommonExportModel(IntellectualProperty intellectualProperty,
                                                     boolean computeRelations) {
        var commonExportDocument = new ExportDocument();
        commonExportDocument.setType(ExportPublicationType.INTELLECTUAL_PROPERTY);

        setBaseFields(commonExportDocument, intellectualProperty);
        if (commonExportDocument.getDeleted()) {
            return commonExportDocument;
        }

        setCommonFields(commonExportDocument, intellectualProperty, computeRelations);

        commonExportDocument.setNumber(intellectualProperty.getNumber());
        addPublisherInfo(commonExportDocument, intellectualProperty.getPublisher());
        commonExportDocument.setIntellectualPropertyType(intellectualProperty.getType());

        return commonExportDocument;
    }

    public static ExportDocument toCommonExportModel(JournalPublication journalPublication,
                                                     boolean computeRelations) {
        var commonExportDocument = new ExportDocument();
        commonExportDocument.setType(ExportPublicationType.JOURNAL_PUBLICATION);

        setBaseFields(commonExportDocument, journalPublication);
        if (commonExportDocument.getDeleted()) {
            return commonExportDocument;
        }

        setCommonFields(commonExportDocument, journalPublication, computeRelations);

        commonExportDocument.setJournalPublicationType(
            journalPublication.getJournalPublicationType());
        commonExportDocument.setStartPage(journalPublication.getStartPage());
        commonExportDocument.setEndPage(journalPublication.getEndPage());
        commonExportDocument.setNumber(journalPublication.getArticleNumber());
        commonExportDocument.setVolume(journalPublication.getVolume());
        commonExportDocument.setIssue(journalPublication.getIssue());
        if (Objects.nonNull(journalPublication.getJournal())) {
            commonExportDocument.setJournal(ExportPublicationSeriesConverter.toCommonExportModel(
                journalPublication.getJournal(), false));
        }

        return commonExportDocument;
    }

    public static ExportDocument toCommonExportModel(Proceedings proceedings,
                                                     boolean computeRelations) {
        var commonExportDocument = new ExportDocument();
        commonExportDocument.setType(ExportPublicationType.PROCEEDINGS);

        setBaseFields(commonExportDocument, proceedings);
        if (commonExportDocument.getDeleted()) {
            return commonExportDocument;
        }

        setCommonFields(commonExportDocument, proceedings, computeRelations);

        commonExportDocument.setEIsbn(proceedings.getEISBN());
        commonExportDocument.setPrintIsbn(proceedings.getPrintISBN());
        commonExportDocument.setVolume(proceedings.getPublicationSeriesVolume());
        commonExportDocument.setIssue(proceedings.getPublicationSeriesIssue());
        proceedings.getLanguages().forEach(
            language -> commonExportDocument.getLanguageTags()
                .add(language.getLanguageCode().toLowerCase()));

        if (Objects.nonNull(proceedings.getPublicationSeries())) {
            commonExportDocument.setJournal(ExportPublicationSeriesConverter.toCommonExportModel(
                proceedings.getPublicationSeries(), false));
            commonExportDocument.setEdition(proceedings.getPublicationSeries().getTitle().stream()
                .max(Comparator.comparingInt(MultiLingualContent::getPriority)).get().getContent());
        }

        addPublisherInfo(commonExportDocument, proceedings.getPublisher());

        return commonExportDocument;
    }

    public static ExportDocument toCommonExportModel(
        ProceedingsPublication proceedingsPublication, boolean computeRelations) {
        var commonExportDocument = new ExportDocument();
        commonExportDocument.setType(ExportPublicationType.PROCEEDINGS_PUBLICATION);

        setBaseFields(commonExportDocument, proceedingsPublication);
        if (commonExportDocument.getDeleted()) {
            return commonExportDocument;
        }

        setCommonFields(commonExportDocument, proceedingsPublication, computeRelations);

        commonExportDocument.setProceedingsPublicationType(
            proceedingsPublication.getProceedingsPublicationType());
        commonExportDocument.setStartPage(proceedingsPublication.getStartPage());
        commonExportDocument.setEndPage(proceedingsPublication.getEndPage());
        commonExportDocument.setNumber(proceedingsPublication.getArticleNumber());

        if (Objects.nonNull(proceedingsPublication.getProceedings())) {
            commonExportDocument.setProceedings(ExportDocumentConverter.toCommonExportModel(
                proceedingsPublication.getProceedings(), false));
        }

        return commonExportDocument;
    }

    public static ExportDocument toCommonExportModel(Monograph monograph,
                                                     boolean computeRelations) {
        var commonExportDocument = new ExportDocument();
        commonExportDocument.setType(ExportPublicationType.MONOGRAPH);

        setBaseFields(commonExportDocument, monograph);
        if (commonExportDocument.getDeleted()) {
            return commonExportDocument;
        }

        setCommonFields(commonExportDocument, monograph, computeRelations);

        commonExportDocument.setMonographType(monograph.getMonographType());
        commonExportDocument.setEIsbn(monograph.getEISBN());
        commonExportDocument.setPrintIsbn(monograph.getPrintISBN());
        commonExportDocument.setVolume(monograph.getVolume());
        commonExportDocument.setNumber(monograph.getNumber());

        if (Objects.nonNull(monograph.getPublicationSeries())) {
            commonExportDocument.setJournal(ExportPublicationSeriesConverter.toCommonExportModel(
                monograph.getPublicationSeries(), false));
            commonExportDocument.setEdition(monograph.getPublicationSeries().getTitle().stream()
                .max(Comparator.comparingInt(MultiLingualContent::getPriority)).get().getContent());
        }

        monograph.getLanguages().forEach(languageTag -> commonExportDocument.getLanguageTags()
            .add(languageTag.getLanguageCode()));

        addPublisherInfo(commonExportDocument, monograph.getPublisher());

        return commonExportDocument;
    }

    public static ExportDocument toCommonExportModel(MonographPublication monographPublication,
                                                     boolean computeRelations) {
        var commonExportDocument = new ExportDocument();
        commonExportDocument.setType(ExportPublicationType.MONOGRAPH_PUBLICATION);

        setBaseFields(commonExportDocument, monographPublication);
        if (commonExportDocument.getDeleted()) {
            return commonExportDocument;
        }

        setCommonFields(commonExportDocument, monographPublication, computeRelations);

        commonExportDocument.setMonographPublicationType(
            monographPublication.getMonographPublicationType());
        commonExportDocument.setStartPage(monographPublication.getStartPage());
        commonExportDocument.setEndPage(monographPublication.getEndPage());
        commonExportDocument.setNumber(monographPublication.getArticleNumber());

        if (Objects.nonNull(monographPublication.getMonograph())) {
            commonExportDocument.setMonograph(
                ExportDocumentConverter.toCommonExportModel(monographPublication.getMonograph(),
                    false));
        }

        return commonExportDocument;
    }

    public static ExportDocument toCommonExportModel(Thesis thesis, boolean computeRelations) {
        var commonExportDocument = new ExportDocument();
        commonExportDocument.setType(ExportPublicationType.THESIS);

        setBaseFields(commonExportDocument, thesis);
        if (commonExportDocument.getDeleted()) {
            return commonExportDocument;
        }

        setCommonFields(commonExportDocument, thesis, computeRelations);

        commonExportDocument.setThesisType(thesis.getThesisType());

        if (Objects.nonNull(thesis.getThesisDefenceDate())) {
            commonExportDocument.setThesisDefenceDate(thesis.getThesisDefenceDate());
        } else if (Objects.nonNull(thesis.getPublicReviewStartDates()) &&
            !thesis.getPublicReviewStartDates().isEmpty()) {
            var latestPublicReviewDate = thesis.getPublicReviewStartDates().stream()
                .max(Comparator.naturalOrder()).stream().findFirst().get();
            commonExportDocument.setThesisDefenceDate(latestPublicReviewDate);
        }

        if (Objects.nonNull(thesis.getOrganisationUnit())) {
            commonExportDocument.setThesisGrantor(
                ExportOrganisationUnitConverter.toCommonExportModel(thesis.getOrganisationUnit(),
                    false));
        } else if (Objects.nonNull(thesis.getExternalOrganisationUnitName())) {
            commonExportDocument.setExternalThesisGrantorName(
                ExportMultilingualContentConverter.toCommonExportModel(
                    thesis.getExternalOrganisationUnitName()));
        } else {
            log.error("Thesis with ID {} does not seem to have any thesis grantor information.",
                commonExportDocument.getDatabaseId());
        }

        if (Objects.nonNull(thesis.getLanguage())) {
            commonExportDocument.getLanguageTags()
                .add(thesis.getLanguage().getLanguageCode().toLowerCase());
        }

        addPublisherInfo(commonExportDocument, thesis.getPublisher());

        if (Objects.nonNull(thesis.getSubstitutedBy())) {
            commonExportDocument.setSubstitutedBy(thesis.getSubstitutedBy().getId());
        }

        return commonExportDocument;
    }

    private static void setCommonFields(ExportDocument commonExportDocument, Document document,
                                        boolean computeRelations) {
        commonExportDocument.setTitle(
            ExportMultilingualContentConverter.toCommonExportModel(document.getTitle()));
        commonExportDocument.setSubtitle(
            ExportMultilingualContentConverter.toCommonExportModel(document.getSubTitle()));
        commonExportDocument.setDescription(
            ExportMultilingualContentConverter.toCommonExportModel(document.getDescription()));
        commonExportDocument.setKeywords(
            ExportMultilingualContentConverter.toCommonExportModel(document.getKeywords()));

        document.getContributors().stream()
            .sorted(Comparator.comparingInt(PersonContribution::getOrderNumber))
            .forEach(contributor -> {
                switch (contributor.getContributionType()) {
                    case AUTHOR:
                        commonExportDocument.getAuthors()
                            .add(createExportContribution(contributor));
                        break;
                    case EDITOR:
                        commonExportDocument.getEditors()
                            .add(createExportContribution(contributor));
                        break;
                    case ADVISOR:
                        commonExportDocument.getAdvisors()
                            .add(createExportContribution(contributor));
                        break;
                    case BOARD_MEMBER:
                        commonExportDocument.getBoardMembers()
                            .add(createExportContribution(contributor));
                        break;
                }
            });

        commonExportDocument.setUris(new ArrayList<>(document.getUris().stream().toList()));
        document.getFileItems().forEach(fileItem -> {
            if (Boolean.TRUE.equals(fileItem.getIsVerifiedData()) &&
                fileItem.getAccessRights().equals(AccessRights.OPEN_ACCESS)) {
                commonExportDocument.getUris()
                    .add(baseFrontendUrl + "api/file/" + fileItem.getServerFilename());
            }

            if (fileItem.getResourceType().equals(ResourceType.OFFICIAL_PUBLICATION) &&
                fileItem.getAccessRights().equals(AccessRights.OPEN_ACCESS)) {
                commonExportDocument.setOfficialFileName(fileItem.getServerFilename());
            }

            if (fileItem.getResourceType().equals(ResourceType.SUPPLEMENT)) {
                addDocumentFileInformation(commonExportDocument, fileItem);
            }
        });
        document.getProofs().forEach(fileItem -> {
            if (Boolean.TRUE.equals(fileItem.getIsVerifiedData()) &&
                fileItem.getAccessRights().equals(AccessRights.OPEN_ACCESS)) {
                commonExportDocument.getUris()
                    .add(baseFrontendUrl + "api/file/" + fileItem.getServerFilename());
            }
        });

        commonExportDocument.setDocumentDate(FlexibleDate.toISOString(document.getDocumentDate()));
        commonExportDocument.setDoi(document.getDoi());
        commonExportDocument.setScopus(document.getScopusId());
        commonExportDocument.setOpenAlex(document.getOpenAlexId());
        commonExportDocument.setWebOfScience(document.getWebOfScienceId());
        commonExportDocument.getOldIds().addAll(document.getOldIds());
        commonExportDocument.setResearchAreaIds(
            ExportResearchAreaConverter.researchAreaIds(document.getResearchAreas()));
        commonExportDocument.setFundingIds(
            new ArrayList<>(projectExportSource.findFundingIdsOfDocument(document.getId())));

        if (Objects.nonNull(document.getEvent())) {
            var event = new ExportEvent();
            event.setDatabaseId(document.getEvent().getId());
            event.setOldIds(document.getEvent().getOldIds());
            event.setName(ExportMultilingualContentConverter.toCommonExportModel(
                document.getEvent().getName()));
            commonExportDocument.setEvent(event);
        }

        if (computeRelations) {
            var relations = getRelatedInstitutions(document);
            commonExportDocument.getRelatedInstitutionIds().addAll(relations.a);
            commonExportDocument.getActivelyRelatedInstitutionIds().addAll(relations.b);
            commonExportDocument.getYearOfPublicationInstitutionIds().addAll(relations.c);
        }

        commonExportDocument.setOpenAccess(false);
        document.getFileItems().forEach(file -> {
            commonExportDocument.getFileFormats().add(file.getMimeType());
            if (file.getAccessRights().equals(AccessRights.OPEN_ACCESS)) {
                commonExportDocument.setOpenAccess(true);
            }

            addDocumentFileInformation(commonExportDocument, file);
        });

        if (document instanceof Thesis) {
            ((Thesis) document).getPreliminaryFiles().forEach(
                preliminaryFile -> addDocumentFileInformation(commonExportDocument,
                    preliminaryFile));

            ((Thesis) document).getPreliminarySupplements().forEach(
                preliminarySupplement -> addDocumentFileInformation(commonExportDocument,
                    preliminarySupplement));

            ((Thesis) document).getCommissionReports().forEach(
                commissionReport -> addDocumentFileInformation(commonExportDocument,
                    commissionReport));

            commonExportDocument.setResearchOutput(
                thesisResearchOutputRepository.findResearchOutputIdsForThesis(document.getId()));
        }

        commonExportDocument.setIsArchived(document.getIsArchived());

        if (Objects.nonNull(document.getDisplayPublisher()) &&
            !document.getDisplayPublisher().isEmpty()) {
            commonExportDocument.setDisplayPublisher(
                ExportMultilingualContentConverter.toCommonExportModel(
                    document.getDisplayPublisher()));
        }
    }

    private static void addDocumentFileInformation(ExportDocument commonExportDocument,
                                                   DocumentFile file) {
        var exportDocumentFile = new ExportDocumentFile();
        exportDocumentFile.setAccessRights(file.getAccessRights());
        exportDocumentFile.setLicense(file.getLicense());
        exportDocumentFile.setType(file.getResourceType());
        exportDocumentFile.setCreationDate(file.getCreateDate());
        exportDocumentFile.setLastUpdated(file.getLastModification());
        exportDocumentFile.setServerFilename(file.getServerFilename());
        exportDocumentFile.setFilename(file.getFilename());

        commonExportDocument.getDocumentFiles().add(exportDocumentFile);
    }

    private static ExportContribution createExportContribution(
        PersonDocumentContribution contribution) {
        var exportContribution = new ExportContribution();
        exportContribution.setOrderNumber(contribution.getOrderNumber());
        exportContribution.setDisplayName(
            contribution.getAffiliationStatement().getDisplayPersonName().toString());
        if (Objects.nonNull(contribution.getPerson())) {
            var person = new ExportPerson();
            person.setDatabaseId(contribution.getPerson().getId());
            person.setOldIds(contribution.getPerson().getOldIds());
            person.setName(new ExportPersonName(contribution.getPerson().getName().getFirstname(),
                contribution.getPerson().getName().getOtherName(),
                contribution.getPerson().getName().getLastname()));
            person.setOrcid(contribution.getPerson().getOrcid());
            person.setScopusAuthorId(contribution.getPerson().getScopusAuthorId());
            person.setOpenAlexId(contribution.getPerson().getOpenAlexId());
            person.setDeleted(isTombstone(contribution.getPerson()));
            exportContribution.setPerson(person);
        }

        if (Objects.nonNull(contribution.getInstitutions())) {
            exportContribution.setDeclaredContributions(
                contribution.getInstitutions().stream().map(BaseEntity::getId).toList());
        }

        return exportContribution;
    }

    private static String thesisDocumentDate(ExportDocument exportDocument) {
        var documentDate = exportDocument.getDocumentDate();

        return Objects.nonNull(documentDate) && documentDate.length() == 4 ?
            documentDate + "-01-01" : documentDate;
    }

    private static Triple<Set<Integer>, Set<Integer>, Set<Integer>> getRelatedInstitutions(
        Document document) {
        var relations = new HashSet<Integer>();
        var activeRelations = new HashSet<Integer>();
        var yearOfPublicationRelations = new HashSet<Integer>();

        var documentIndex = documentPublicationIndexRepository
            .findDocumentPublicationIndexByDatabaseId(document.getId())
            .orElseThrow(() -> new LoadingException(
                "Document with ID " + document.getId() + " is not indexed."));

        relations.addAll(documentIndex.getOrganisationUnitIds());
        yearOfPublicationRelations.addAll(
            documentIndex.getOrganisationUnitIdsYearOfPublication());

        if (documentIndex.getType().equals(DocumentPublicationType.THESIS.name())) {
            activeRelations.addAll(documentIndex.getOrganisationUnitIdsActive());
        } else {
            activeRelations.addAll(relations);
        }

        if (document instanceof Proceedings) {
            relations.addAll(
                documentRepository.findInstitutionIdsByProceedingsIdAndAuthorContribution(
                    document.getId()));
            activeRelations.addAll(relations);
        } else if (document instanceof Monograph) {
            relations.addAll(
                documentRepository.findInstitutionIdsByMonographIdAndAuthorContribution(
                    document.getId()));
            activeRelations.addAll(relations);
        }

        return new Triple<>(relations, activeRelations, yearOfPublicationRelations);
    }

    private static void addPublisherInfo(ExportDocument commonExportDocument, Publisher publisher) {
        if (Objects.nonNull(publisher)) {
            commonExportDocument.getPublishers().add(new ExportPublisher(
                ExportMultilingualContentConverter.toCommonExportModel(publisher.getName()),
                publisher.getId()));
        }
    }

    public static Publication toOpenaireModel(ExportDocument exportDocument,
                                              boolean supportLegacyIdentifiers,
                                              List<String> supportedLanguages,
                                              Map<String, String> typeToIdentifierSuffixMapping) {
        var openairePublication = new Publication();

        var identifierTypeSuffix =
            typeToIdentifierSuffixMapping.getOrDefault(exportDocument.getType().name(), "");
        if (supportLegacyIdentifiers && Objects.nonNull(exportDocument.getOldIds()) &&
            !exportDocument.getOldIds().isEmpty()) {
            openairePublication.setOldId("Publications/" + legacyIdentifierPrefix +
                exportDocument.getOldIds().stream().findFirst().get());
        } else {
            openairePublication.setOldId(
                "Publications/" + IdentifierUtil.identifierPrefix + exportDocument.getDatabaseId() +
                    identifierTypeSuffix);
        }

        openairePublication.setTitle(
            ExportMultilingualContentConverter.toOpenaireModel(exportDocument.getTitle()));
        openairePublication.setSubtitle(
            ExportMultilingualContentConverter.toOpenaireModel(exportDocument.getSubtitle()));

        openairePublication.setType(
            new ArrayList<>(List.of(inferPublicationCOARType(exportDocument))));

        if (!exportDocument.getLanguageTags().isEmpty()) {
            openairePublication.setLanguage(
                exportDocument.getLanguageTags().getFirst().toLowerCase());
        }

        setDocumentDate(exportDocument.getDocumentDate(), openairePublication::setPublicationDate);

        openairePublication.setNumber(exportDocument.getNumber());
        openairePublication.setVolume(exportDocument.getVolume());
        openairePublication.setIssue(exportDocument.getIssue());
        openairePublication.setStartPage(exportDocument.getStartPage());
        openairePublication.setEndPage(exportDocument.getEndPage());

        if (Objects.nonNull(exportDocument.getUris()) && !exportDocument.getUris().isEmpty()) {
            openairePublication.setUrl(new ArrayList<>());
            openairePublication.getUrl().add(exportDocument.getUris().getFirst());
        }

        openairePublication.setDoi(exportDocument.getDoi());
        openairePublication.setScpNumber(exportDocument.getScopus());
        openairePublication.setIssn(new ArrayList<>());


        if (Objects.nonNull(exportDocument.getEIssn()) && !exportDocument.getEIssn().isBlank()) {
            openairePublication.getIssn().add(exportDocument.getEIssn());
        }

        if (Objects.nonNull(exportDocument.getPrintIssn()) &&
            !exportDocument.getPrintIssn().isBlank()) {
            openairePublication.getIssn().add(exportDocument.getPrintIssn());
        }

        openairePublication.setIsbn(
            Objects.nonNull(exportDocument.getEIsbn()) && !exportDocument.getEIsbn().isBlank() ?
                exportDocument.getEIsbn() : exportDocument.getPrintIsbn());
        openairePublication.setEdition(exportDocument.getEdition());

        openairePublication.setAccess(
            (Objects.nonNull(exportDocument.getOpenAccess()) && exportDocument.getOpenAccess()) ?
                "http://purl.org/coar/access_right/c_abf2" :
                "http://purl.org/coar/access_right/c_14cb");

        if (Objects.nonNull(exportDocument.getJournal())) {
            openairePublication.setPublishedIn(new PublishedIn(
                ExportDocumentConverter.toOpenaireModel(exportDocument.getJournal(),
                    supportLegacyIdentifiers, supportedLanguages, typeToIdentifierSuffixMapping)));
        }

        if (Objects.nonNull(exportDocument.getProceedings())) {
            var partOf = new PartOf();
            ExportMultilingualContentConverter.setFieldFromPriorityContent(
                exportDocument.getProceedings().getTitle().stream(),
                Function.identity(),
                partOf::setDisplayName
            );
            partOf.setPublication(
                ExportDocumentConverter.toOpenaireModel(exportDocument.getProceedings(),
                    supportLegacyIdentifiers, supportedLanguages, typeToIdentifierSuffixMapping));
            openairePublication.setPartOf(partOf);
        } else if (Objects.nonNull(exportDocument.getMonograph())) {
            var partOf = new PartOf();
            ExportMultilingualContentConverter.setFieldFromPriorityContent(
                exportDocument.getMonograph().getTitle().stream(),
                Function.identity(),
                partOf::setDisplayName
            );
            partOf.setPublication(
                ExportDocumentConverter.toOpenaireModel(exportDocument.getMonograph(),
                    supportLegacyIdentifiers, supportedLanguages, typeToIdentifierSuffixMapping));
            openairePublication.setPartOf(partOf);
        }

        exportDocument.getDescription().stream()
            .min(Comparator.comparingInt(ExportMultilingualContent::getPriority))
            .map(mc ->
                List.of(
                    new MultilingualContent(mc.getLanguageTag().toLowerCase(), mc.getContent())))
            .ifPresent(openairePublication::set_abstract);

        openairePublication.set_abstract(
            ExportMultilingualContentConverter.toOpenaireModel(exportDocument.getDescription()));

        openairePublication.setKeywords(new ArrayList<>());
        exportDocument.getKeywords().forEach(mc -> {
            openairePublication.getKeywords()
                .add(new MultilingualContent(mc.getLanguageTag().toLowerCase(),
                    mc.getContent().replace("\n", ";")));
        });

        openairePublication.setAuthors(new ArrayList<>());
        exportDocument.getAuthors()
            .forEach(contribution -> {
                var personAttributes = new PersonAttributes();
                personAttributes.setDisplayName(contribution.getDisplayName());

                if (Objects.nonNull(contribution.getPerson())) {
                    personAttributes.setPerson(
                        ExportPersonConverter.toOpenaireModel(contribution.getPerson(),
                            supportLegacyIdentifiers, supportedLanguages));
                }

                openairePublication.getAuthors().add(personAttributes);
            });

        openairePublication.setEditors(new ArrayList<>());
        exportDocument.getEditors()
            .forEach(contribution -> {
                var personAttributes = new PersonAttributes();
                personAttributes.setDisplayName(contribution.getDisplayName());

                if (Objects.nonNull(contribution.getPerson())) {
                    personAttributes.setPerson(
                        ExportPersonConverter.toOpenaireModel(contribution.getPerson(),
                            supportLegacyIdentifiers, supportedLanguages));
                }

                openairePublication.getEditors().add(personAttributes);
            });

        openairePublication.setInstitutions(new ArrayList<>());
        exportDocument.getPublishers().forEach(publisher -> {
            var openairePublisher = new Institution();
            ExportMultilingualContentConverter.setFieldFromPriorityContent(
                publisher.getName().stream(),
                Function.identity(),
                openairePublisher::setDisplayName
            );
            openairePublication.getInstitutions().add(openairePublisher);
        });

        return openairePublication;
    }

    public static DC toDCModel(ExportDocument exportDocument, boolean supportLegacyIdentifiers,
                               List<String> supportedLanguages,
                               Map<String, String> typeToIdentifierSuffixMapping) {
        var dcPublication = new DC();

        setDCCommonFields(exportDocument, dcPublication, supportLegacyIdentifiers,
            supportedLanguages, typeToIdentifierSuffixMapping);

        return dcPublication;
    }

    public static ETDMSThesis toETDMSModel(ExportDocument exportDocument,
                                           boolean supportLegacyIdentifiers,
                                           List<String> supportedLanguages,
                                           Map<String, String> typeToIdentifierSuffixMapping) {
        var thesisType = new ThesisType();

        setDCCommonFields(exportDocument, thesisType, supportLegacyIdentifiers, supportedLanguages,
            typeToIdentifierSuffixMapping);

        if (exportDocument.getType().equals(ExportPublicationType.THESIS)) {
            var degree = new Degree();

            if (Objects.nonNull(exportDocument.getThesisGrantor())) {
                addContentToList(
                    exportDocument.getThesisGrantor().getName(),
                    ExportMultilingualContent::getContent,
                    content -> degree.getGrantor().add(content)
                );
            } else {
                addContentToList(
                    exportDocument.getExternalThesisGrantorName(),
                    ExportMultilingualContent::getContent,
                    content -> degree.getGrantor().add(content)
                );
            }

            degree.setLevel(
                new LevelType(String.valueOf(exportDocument.getThesisType().ordinal() % 3)));
            degree.getName().add(exportDocument.getThesisType().name());
            thesisType.setDegree(degree);
        }

        var thesis = new ETDMSThesis();
        thesis.setThesisType(thesisType);
        return thesis;
    }

    public static Marc21 toMARC21Model(ExportDocument exportDocument,
                                       boolean supportLegacyIdentifiers,
                                       List<String> supportedLanguages,
                                       Map<String, String> typeToIdentifierSuffixMapping) {
        Marc21 marc21 = new Marc21();
        marc21.setLeader("ca a2 n");

        var identifierTypeSuffix =
            typeToIdentifierSuffixMapping.getOrDefault(exportDocument.getType().name(), "");
        if (supportLegacyIdentifiers && Objects.nonNull(exportDocument.getOldIds()) &&
            !exportDocument.getOldIds().isEmpty()) {
            marc21.getControlFields()
                .add(new ControlField("001", legacyIdentifierPrefix +
                    exportDocument.getOldIds().stream().findFirst().get()));
        } else {
            marc21.getControlFields()
                .add(new ControlField("001",
                    identifierPrefix + exportDocument.getId() + identifierTypeSuffix));
        }

        if (Objects.nonNull(exportDocument.getDoi())) {
            marc21.getDataFields()
                .add(createDataField("024", "7", " ", "a", exportDocument.getDoi()));
        }

        CollectionOperations.getIntersection(clientLanguages, supportedLanguages).forEach(lang ->
            marc21.getDataFields().add(createDataField("856", "4", "1", "u",
                baseFrontendUrl + lang + "/scientific-results/thesis/" + exportDocument.getId()))
        );

        addContentToMarc21(marc21, "245", "1", "0", exportDocument.getTitle(),
            ExportMultilingualContent::getContent, "a");

        addContributorsToMarc21(marc21, exportDocument, DocumentContributionType.AUTHOR, "100", "1",
            " ");

        addContributorsToMarc21(marc21, exportDocument, DocumentContributionType.EDITOR, "700", "1",
            " ");
        addContributorsToMarc21(marc21, exportDocument, DocumentContributionType.ADVISOR, "700",
            "1", " ");
        addContributorsToMarc21(marc21, exportDocument, DocumentContributionType.BOARD_MEMBER,
            "700", "1", " ");

        addContentToMarc21(marc21, "520", " ", " ", exportDocument.getDescription(),
            ExportMultilingualContent::getContent, "a");

        addContentToMarc21(marc21, "650", " ", "7", exportDocument.getKeywords(),
            ExportMultilingualContent::getContent, "a");

        if (Objects.nonNull(exportDocument.getLanguageTags())) {
            exportDocument.getLanguageTags().forEach(tag -> marc21.getDataFields()
                .add(createDataField("041", " ", " ", "a", tag.toLowerCase())));
        }

        if (Objects.nonNull(exportDocument.getPublishers())) {
            exportDocument.getPublishers().forEach(publisher -> {
                addContentToMarc21(marc21, "260", " ", " ", publisher.getName(),
                    ExportMultilingualContent::getContent, "b");
            });
        }

        addContentToMarc21(marc21, "856", "4", "1",
            new ArrayList<>(exportDocument.getFileFormats()), Function.identity(), "q");

        var isOpenAccess = exportDocument.getOpenAccess();

        String accessRights = isOpenAccess ?
            "info:eu-repo/semantics/openAccess" :
            "info:eu-repo/semantics/metadataOnlyAccess";

        marc21.getDataFields().add(createDataField("506", " ", " ", "a", accessRights));
        marc21.getDataFields().add(createDataField("540", " ", " ", "a",
            "http://creativecommons.org/publicdomain/zero/1.0/"));

        return marc21;
    }

    private static void addContributorsToMarc21(Marc21 marc21, ExportDocument exportDocument,
                                                DocumentContributionType type,
                                                String tag, String ind1, String ind2) {
        List<ExportContribution> contributions;

        contributions = switch (type) {
            case AUTHOR -> exportDocument.getAuthors();
            case EDITOR -> exportDocument.getEditors();
            case ADVISOR -> exportDocument.getAdvisors();
            case BOARD_MEMBER -> exportDocument.getBoardMembers();
            case ASSOCIATED_EDITOR, INVITED_EDITOR, REVIEWER, PRESENTER, TRANSLATOR,
                 ASSISTANT_STAFF, ARGUER, OWNER -> null;
        };

        if (Objects.isNull(contributions)) {
            return; // should never happen as we don't call using REVIEWER type, left just in case
        }

        addContentToMarc21(
            marc21, tag, ind1, ind2,
            contributions.stream()
                .map(ExportContribution::getDisplayName)
                .collect(Collectors.toList()),
            Object::toString, "a"
        );
    }

    private static <T> void addContentToMarc21(Marc21 marc21, String tag, String ind1, String ind2,
                                               List<T> content, Function<T, String> extractor,
                                               String subfieldCode) {
        content.stream().map(extractor).forEach(value ->
            marc21.getDataFields().add(createDataField(tag, ind1, ind2, subfieldCode, value))
        );
    }

    private static DataField createDataField(String tag, String ind1, String ind2,
                                             String subfieldCode, String value) {
        var dataField = new DataField(tag, ind1, ind2, new ArrayList<>());
        dataField.getSubFields().add(new SubField(subfieldCode, value));
        return dataField;
    }

    public static Dim toDIMModel(ExportDocument exportDocument, boolean supportLegacyIdentifiers,
                                 List<String> supportedLanguages,
                                 Map<String, String> typeToIdentifierSuffixMapping) {
        var dimPublication = new Dim();

        var identifierTypeSuffix =
            typeToIdentifierSuffixMapping.getOrDefault(exportDocument.getType().name(), "");
        if (supportLegacyIdentifiers && Objects.nonNull(exportDocument.getOldIds()) &&
            !exportDocument.getOldIds().isEmpty()) {
            dimPublication.getFields().add(
                new DimField("dc", "identifier", "internal", null, null, null,
                    legacyIdentifierPrefix +
                        exportDocument.getOldIds().stream().findFirst().get()));
        } else {
            dimPublication.getFields().add(
                new DimField("dc", "identifier", "internal", null, null, null,
                    identifierPrefix + exportDocument.getDatabaseId() + identifierTypeSuffix));
        }

        exportDocument.getTitle().forEach(mc -> {
            var field = new DimField();
            field.setMdschema("dc");
            field.setElement("title");
            field.setLanguage(mc.getLanguageTag().toLowerCase());
            field.setValue(mc.getContent());
            dimPublication.getFields().add(field);
        });

        exportDocument.getAuthors().forEach(author -> {
            var field = new DimField();
            if (Objects.nonNull(author.getPerson()) &&
                Objects.nonNull(author.getPerson().getOrcid()) &&
                !author.getPerson().getOrcid().isBlank()) {
                field.setAuthority("orcid::" + author.getPerson().getOrcid());
                field.setConfidence("-1");
            }
            field.setMdschema("dc");
            field.setElement(
                exportDocument.getType().equals(ExportPublicationType.THESIS) ? "creator" :
                    "contributor");
            field.setQualifier("author");
            field.setValue(StringUtil.formatNameToLastNameFirst(author.getDisplayName()));
            dimPublication.getFields().add(field);
        });

        exportDocument.getEditors().forEach(editor -> {
            var field = new DimField();
            if (Objects.nonNull(editor.getPerson()) &&
                Objects.nonNull(editor.getPerson().getOrcid()) &&
                !editor.getPerson().getOrcid().isBlank()) {
                field.setAuthority("orcid::" + editor.getPerson().getOrcid());
                field.setConfidence("-1");
            }
            field.setMdschema("dc");
            field.setElement("contributor");
            field.setQualifier("editor");
            field.setValue(StringUtil.formatNameToLastNameFirst(editor.getDisplayName()));
            dimPublication.getFields().add(field);
        });

        exportDocument.getAdvisors().forEach(advisor -> {
            var field = new DimField();
            if (Objects.nonNull(advisor.getPerson()) &&
                Objects.nonNull(advisor.getPerson().getOrcid()) &&
                !advisor.getPerson().getOrcid().isBlank()) {
                field.setAuthority("orcid::" + advisor.getPerson().getOrcid());
                field.setConfidence("-1");
            }
            field.setMdschema("dc");
            field.setElement("contributor");
            field.setQualifier("advisor");
            field.setValue(StringUtil.formatNameToLastNameFirst(advisor.getDisplayName()));
            dimPublication.getFields().add(field);
        });

        exportDocument.getBoardMembers().forEach(boardMember -> {
            var field = new DimField();
            if (Objects.nonNull(boardMember.getPerson()) &&
                Objects.nonNull(boardMember.getPerson().getOrcid()) &&
                !boardMember.getPerson().getOrcid().isBlank()) {
                field.setAuthority("orcid::" + boardMember.getPerson().getOrcid());
                field.setConfidence("-1");
            }
            field.setMdschema("dc");
            field.setElement("contributor");
            field.setQualifier("board member");
            field.setValue(StringUtil.formatNameToLastNameFirst(boardMember.getDisplayName()));
            dimPublication.getFields().add(field);
        });

        exportDocument.getKeywords().forEach(mc -> {
            var field = new DimField();
            field.setMdschema("dc");
            field.setElement("subject");
            field.setLanguage(mc.getLanguageTag().toLowerCase());
            field.setValue(mc.getContent().replace("\n", ", "));
            dimPublication.getFields().add(field);
        });

        exportDocument.getDescription().forEach(mc -> {
            var field = new DimField();
            field.setMdschema("dc");
            field.setElement("description");
            field.setLanguage(mc.getLanguageTag().toLowerCase());
            field.setValue(mc.getContent().replace("\n", ", "));
            dimPublication.getFields().add(field);
        });

        exportDocument.getPublishers().forEach(publisher -> {
            publisher.getName().forEach(mc -> {
                var field = new DimField();
                field.setMdschema("dc");
                field.setElement("publisher");
                field.setLanguage(mc.getLanguageTag().toLowerCase());
                field.setValue(mc.getContent());
                dimPublication.getFields().add(field);
            });
        });

        if (Objects.nonNull(exportDocument.getJournal())) {
            exportDocument.getJournal().getTitle().forEach(title ->
                dimPublication.getFields().add(
                    new DimField("dc", "source", null,
                        title.getLanguageTag().toLowerCase(), null, null,
                        title.getContent()
                    )
                ));
        } else if (Objects.nonNull(exportDocument.getEvent())) {
            exportDocument.getEvent().getName().forEach(eventName ->
                dimPublication.getFields().add(
                    new DimField("dc", "source", "conference",
                        eventName.getLanguageTag().toLowerCase(), null, null,
                        eventName.getContent()
                    )
                )
            );

            if (Objects.nonNull(exportDocument.getProceedings())) {
                exportDocument.getProceedings().getTitle().forEach(title ->
                    dimPublication.getFields().add(
                        new DimField("dc", "source", null,
                            title.getLanguageTag().toLowerCase(), null, null,
                            title.getContent()
                        )
                    )
                );
            }
        }

        exportDocument.getLanguageTags().forEach(languageTag -> {
            var field = new DimField();
            field.setMdschema("dc");
            field.setElement("language");
            field.setQualifier("iso");
            field.setValue(languageTag.toLowerCase());
            dimPublication.getFields().add(field);
        });

        if (exportDocument.getType().equals(ExportPublicationType.THESIS)) {
            if (Objects.nonNull(exportDocument.getThesisDefenceDate())) {
                dimPublication.getFields()
                    .add(new DimField("dc", "date", "issued", null, null, null,
                        exportDocument.getThesisDefenceDate()
                            .format(DateTimeFormatter.ISO_LOCAL_DATE)));
            } else {
                dimPublication.getFields()
                    .add(new DimField("dc", "date", "issued", null, null, null,
                        thesisDocumentDate(exportDocument)));
            }

            if (StringUtil.valueExists(exportDocument.getOfficialFileName())) {
                dimPublication.getFields().add(
                    new DimField("dc", "identifier", "fulltext", null, null, null,
                        baseFrontendUrl + "api/file/" + exportDocument.getOfficialFileName()));
            }

            if (Objects.nonNull(exportDocument.getDocumentFiles()) &&
                !exportDocument.getDocumentFiles().isEmpty()) {
                exportDocument.getDocumentFiles().stream().filter(
                        df -> df.getType().equals(ResourceType.STATEMENT) &&
                            df.getAccessRights().equals(AccessRights.OPEN_ACCESS) &&
                            df.getLicense().equals(License.BY_NC_ND))
                    .forEach(openAccessReport ->
                        dimPublication.getFields().add(
                            new DimField("dc", "identifier", "report", null, null, null,
                                baseFrontendUrl + "api/file/" +
                                    openAccessReport.getServerFilename())));

                exportDocument.getDocumentFiles().stream().filter(
                        df -> df.getType().equals(ResourceType.SUPPLEMENT) &&
                            df.getAccessRights().equals(AccessRights.OPEN_ACCESS))
                    .forEach(openAccessReport ->
                        dimPublication.getFields().add(
                            new DimField("dc", "identifier", "supplement", null, null, null,
                                baseFrontendUrl + "api/file/" +
                                    openAccessReport.getServerFilename())));
            }
        } else {
            dimPublication.getFields().add(new DimField("dc", "date", "issued", null, null, null,
                exportDocument.getDocumentDate()));
        }

        String qualifier = getConcreteTypeIfRelevant(exportDocument);
        dimPublication.getFields().add(
            new DimField("dc", "type", qualifier, "en", null, null,
                exportDocument.getType().name()));

        if (Objects.nonNull(exportDocument.getThesisGrantor())) {
            exportDocument.getThesisGrantor().getName().forEach(mc -> {
                var field = new DimField();
                field.setMdschema("dc");
                field.setElement("publisher");
                field.setLanguage(mc.getLanguageTag().toLowerCase());
                field.setValue(mc.getContent());
                dimPublication.getFields().add(field);
            });
        } else if (Objects.nonNull(exportDocument.getExternalThesisGrantorName())) {
            exportDocument.getExternalThesisGrantorName().forEach(mc -> {
                var field = new DimField();
                field.setMdschema("dc");
                field.setElement("publisher");
                field.setLanguage(mc.getLanguageTag().toLowerCase());
                field.setValue(mc.getContent());
                dimPublication.getFields().add(field);
            });
        }

        if (Objects.nonNull(exportDocument.getDocumentFiles()) &&
            !exportDocument.getDocumentFiles().isEmpty()) {
            exportDocument.getDocumentFiles().stream().filter(file -> file.getType().equals(
                    ResourceType.OFFICIAL_PUBLICATION) && Objects.nonNull(file.getLicense()))
                .findFirst()
                .ifPresent(officialPublication -> {
                    var license = switch (officialPublication.getLicense()) {
                        case BY -> "Attribution";
                        case BY_SA -> "Attribution-ShareAlike";
                        case BY_NC -> "Attribution-NonCommercial";
                        case BY_NC_SA -> "Attribution-NonCommercial-ShareAlike";
                        case BY_ND -> "Attribution-NoDerivs";
                        case BY_NC_ND -> "Attribution-NonCommercial-NoDerivs";
                        case CC0 -> "PublicDomain";
                    };

                    dimPublication.getFields().add(
                        new DimField("dc", "rights", null,
                            null, null, null, license)
                    );
                });
        }

        CollectionOperations.getIntersection(clientLanguages, supportedLanguages).forEach(lang ->
            dimPublication.getFields()
                .add(new DimField("dc", "identifier", "uri", lang, null, null,
                    baseFrontendUrl + lang + "/scientific-results/" +
                        getConcreteEntityPath(exportDocument.getType()) + "/" +
                        exportDocument.getDatabaseId())));

        if (Objects.nonNull(exportDocument.getEIssn()) && !exportDocument.getEIssn().isBlank()) {
            dimPublication.getFields()
                .add(new DimField("dc", "identifier", "issn", null, null, null,
                    exportDocument.getEIssn()));
        }

        dimPublication.getFields().add(new DimField("dc", "citation", "spage", null, null, null,
            exportDocument.getStartPage()));
        dimPublication.getFields().add(new DimField("dc", "citation", "epage", null, null, null,
            exportDocument.getEndPage()));
        dimPublication.getFields().add(new DimField("dc", "citation", "volume", null, null, null,
            exportDocument.getVolume()));

        if (StringUtil.valueExists(exportDocument.getDoi())) {
            dimPublication.getFields().add(
                new DimField("dc", "identifier", "doi",
                    null, null, null,
                    exportDocument.getDoi()
                )
            );
        }

        if (StringUtil.valueExists(exportDocument.getScopus())) {
            dimPublication.getFields().add(
                new DimField("dc", "identifier", "scopus",
                    null, null, null,
                    exportDocument.getScopus().startsWith("2-s2.0-") ? exportDocument.getScopus() :
                        ("2-s2.0-" + exportDocument.getScopus())
                )
            );
        }

        if (StringUtil.valueExists(exportDocument.getOpenAlex())) {
            dimPublication.getFields().add(
                new DimField("dc", "identifier", "openalex",
                    null, null, null,
                    exportDocument.getOpenAlex()
                )
            );
        }

        if (StringUtil.valueExists(exportDocument.getWebOfScience())) {
            dimPublication.getFields().add(
                new DimField("dc", "identifier", "wos",
                    null, null, null,
                    exportDocument.getWebOfScience()
                )
            );
        }

        var issn =
            Objects.nonNull(exportDocument.getJournal()) ? getIssn(exportDocument.getJournal()) :
                getIssn(exportDocument);
        if (StringUtil.valueExists(issn)) {
            dimPublication.getFields().add(
                new DimField("dc", "identifier", "issn",
                    null, null, null, issn
                )
            );
        }

        var isbn =
            StringUtil.valueExists(exportDocument.getEIsbn()) ?
                exportDocument.getEIssn() : exportDocument.getPrintIsbn();
        if (StringUtil.valueExists(isbn)) {
            dimPublication.getFields().add(
                new DimField("dc", "identifier", "isbn",
                    null, null, null, isbn
                )
            );
        }

        return dimPublication;
    }

    private static void setDCCommonFields(ExportDocument exportDocument, DC dcPublication,
                                          boolean supportLegacyIdentifiers,
                                          List<String> supportedLanguages,
                                          Map<String, String> typeToIdentifierSuffixMapping) {
        if (exportDocument.getType().equals(ExportPublicationType.THESIS)) {
            if (Objects.nonNull(exportDocument.getThesisDefenceDate())) {
                dcPublication.getDate()
                    .add(exportDocument.getThesisDefenceDate()
                        .format(DateTimeFormatter.ISO_LOCAL_DATE));
            } else {
                dcPublication.getDate().add(thesisDocumentDate(exportDocument));
            }

            if (StringUtil.valueExists(exportDocument.getOfficialFileName())) {
                dcPublication.getIdentifier()
                    .add(baseFrontendUrl + "api/file/" + exportDocument.getOfficialFileName());
            }

            if (Objects.nonNull(exportDocument.getDocumentFiles()) &&
                !exportDocument.getDocumentFiles().isEmpty()) {
                exportDocument.getDocumentFiles().stream().filter(
                        df -> df.getType().equals(ResourceType.STATEMENT) &&
                            df.getAccessRights().equals(AccessRights.OPEN_ACCESS) &&
                            df.getLicense().equals(License.BY_NC_ND))
                    .forEach(openAccessReport ->
                        dcPublication.getIdentifier()
                            .add(baseFrontendUrl + "api/file/" +
                                openAccessReport.getServerFilename()));

                exportDocument.getDocumentFiles().stream().filter(
                        df -> df.getType().equals(ResourceType.SUPPLEMENT) &&
                            df.getAccessRights().equals(AccessRights.OPEN_ACCESS))
                    .forEach(openAccessReport ->
                        dcPublication.getIdentifier()
                            .add(baseFrontendUrl + "api/file/" +
                                openAccessReport.getServerFilename()));
            }
        } else {
            dcPublication.getDate().add(exportDocument.getDocumentDate());
        }

        dcPublication.getSource().add(repositoryName);

        if (supportLegacyIdentifiers && Objects.nonNull(exportDocument.getOldIds()) &&
            !exportDocument.getOldIds().isEmpty()) {
            dcPublication.getIdentifier().add(legacyIdentifierPrefix +
                exportDocument.getOldIds().stream().findFirst().get());
        }

        var identifierTypeSuffix =
            typeToIdentifierSuffixMapping.getOrDefault(exportDocument.getType().name(), "");
        dcPublication.getIdentifier()
            .add(identifierPrefix + exportDocument.getDatabaseId() + identifierTypeSuffix);

        String scheme = getConcreteTypeIfRelevant(exportDocument);
        dcPublication.getType().add(new DCType(exportDocument.getType().name(), null, scheme));

        CollectionOperations.getIntersection(clientLanguages, supportedLanguages)
            .forEach(lang -> dcPublication.getIdentifier().add(
                baseFrontendUrl + lang +
                    (!exportDocument.getType().equals(ExportPublicationType.PROCEEDINGS) ?
                        "/scientific-results/" : "") +
                    getConcreteEntityPath(exportDocument.getType()) + "/" +
                    exportDocument.getDatabaseId()));

        if (StringUtil.valueExists(exportDocument.getDoi())) {
            dcPublication.getIdentifier().add("doi:" + exportDocument.getDoi());
        }

        if (StringUtil.valueExists(exportDocument.getScopus())) {
            dcPublication.getIdentifier().add("scopus:" + exportDocument.getScopus());
        }

        if (StringUtil.valueExists(exportDocument.getOpenAlex())) {
            dcPublication.getIdentifier().add("openalex:" + exportDocument.getOpenAlex());
        }

        if (StringUtil.valueExists(exportDocument.getWebOfScience())) {
            dcPublication.getIdentifier().add("wos:" + exportDocument.getWebOfScience());
        }

        var issn =
            Objects.nonNull(exportDocument.getJournal()) ? getIssn(exportDocument.getJournal()) :
                getIssn(exportDocument);
        if (StringUtil.valueExists(issn)) {
            dcPublication.getIdentifier().add("issn:" + issn);
        }

        var isbn =
            StringUtil.valueExists(exportDocument.getEIsbn()) ?
                exportDocument.getEIssn() : exportDocument.getPrintIsbn();
        if (StringUtil.valueExists(isbn)) {
            dcPublication.getIdentifier().add("isbn:" + isbn);
        }

        addContentToList(
            exportDocument.getTitle(),
            ExportMultilingualContent::getContent,
            ExportMultilingualContent::getLanguageTag,
            (content, languageTag) -> dcPublication.getTitle()
                .add(new DCMultilingualContent(content, languageTag.toLowerCase()))
        );

        if (exportDocument.getType().equals(ExportPublicationType.THESIS)) {
            addContentToList(
                exportDocument.getAuthors(),
                ExportContribution::getDisplayName,
                content ->
                    dcPublication.getCreator().add(StringUtil.formatNameToLastNameFirst(content))
            );
        } else {
            addContentToList(
                exportDocument.getAuthors(),
                ExportContribution::getDisplayName,
                contribution -> Objects.nonNull(contribution.getPerson()) ?
                    Objects.requireNonNullElse(contribution.getPerson().getOrcid(), "") : "",
                (content, orcid) -> dcPublication.getContributor().add(
                    new Contributor(StringUtil.formatNameToLastNameFirst(content), "author",
                        (orcid.isBlank() ? "" : ("https://orcid.org/" + orcid))))
            );
        }

        addContentToList(
            exportDocument.getEditors(),
            ExportContribution::getDisplayName,
            contribution -> Objects.nonNull(contribution.getPerson()) ?
                Objects.requireNonNullElse(contribution.getPerson().getOrcid(), "") : "",
            (content, orcid) -> dcPublication.getContributor().add(
                new Contributor(StringUtil.formatNameToLastNameFirst(content), "editor",
                    (orcid.isBlank() ? "" : ("https://orcid.org/" + orcid))))
        );

        addContentToList(
            exportDocument.getAdvisors(),
            ExportContribution::getDisplayName,
            contribution -> Objects.nonNull(contribution.getPerson()) ?
                Objects.requireNonNullElse(contribution.getPerson().getOrcid(), "") : "",
            (content, orcid) -> dcPublication.getContributor().add(
                new Contributor(StringUtil.formatNameToLastNameFirst(content), "advisor",
                    (orcid.isBlank() ? "" : ("https://orcid.org/" + orcid))))
        );

        addContentToList(
            exportDocument.getBoardMembers(),
            ExportContribution::getDisplayName,
            contribution -> Objects.nonNull(contribution.getPerson()) ?
                Objects.requireNonNullElse(contribution.getPerson().getOrcid(), "") : "",
            (content, orcid) -> dcPublication.getContributor().add(
                new Contributor(StringUtil.formatNameToLastNameFirst(content), "board_member",
                    (orcid.isBlank() ? "" : ("https://orcid.org/" + orcid))))
        );

        addContentToList(
            exportDocument.getDescription(),
            ExportMultilingualContent::getContent,
            ExportMultilingualContent::getLanguageTag,
            (content, languageTag) -> dcPublication.getDescription()
                .add(new DCMultilingualContent(content, languageTag.toLowerCase()))
        );

        addContentToList(
            exportDocument.getKeywords(),
            ExportMultilingualContent::getContent,
            ExportMultilingualContent::getLanguageTag,
            (content, languageTag) -> dcPublication.getSubject()
                .add(new DCMultilingualContent(content.replace("\n", "; "),
                    languageTag.toLowerCase()))
        );

        addContentToList(
            exportDocument.getLanguageTags(),
            Function.identity(),
            content -> dcPublication.getLanguage().add(content.toLowerCase())
        );

        exportDocument.getPublishers().forEach(publisher ->
            publisher.getName().forEach(name ->
                dcPublication.getPublisher().add(new DCMultilingualContent(name.getContent(),
                    name.getLanguageTag().toLowerCase()))));

        addContentToList(
            exportDocument.getFileFormats(),
            Functions.identity(),
            content -> dcPublication.getFormat().add(content)
        );

        if (Objects.nonNull(exportDocument.getDoi()) && !exportDocument.getDoi().isBlank()) {
            dcPublication.getRelation()
                .add("info:eu-repo/semantics/altIdentifier/doi/" + exportDocument.getDoi());
        }

        dcPublication.getRights().add(
            (Objects.nonNull(exportDocument.getOpenAccess()) && exportDocument.getOpenAccess()) ?
                "info:eu-repo/semantics/openAccess" :
                "info:eu-repo/semantics/metadataOnlyAccess");
        dcPublication.getRights().add("http://creativecommons.org/publicdomain/zero/1.0/");
    }

    private static String getConcreteTypeIfRelevant(ExportDocument exportDocument) {
        return switch (exportDocument.getType()) {
            case JOURNAL_PUBLICATION -> exportDocument.getJournalPublicationType().name();
            case PROCEEDINGS_PUBLICATION -> exportDocument.getProceedingsPublicationType().name();
            case MONOGRAPH -> exportDocument.getMonographType().name();
            case MONOGRAPH_PUBLICATION -> exportDocument.getMonographPublicationType().name();
            case THESIS -> exportDocument.getThesisType().name();
            case GENETIC_MATERIAL -> exportDocument.getGeneticMaterialType().name();
            case PERFORMANCE_RELATED_OUTPUT ->
                exportDocument.getPerformanceRelatedOutputType().name();
            case MATERIAL_PRODUCT -> exportDocument.getMaterialProductType().name();
            default -> null;
        };
    }

    private static String getIssn(ExportDocument exportDocument) {
        return StringUtil.valueExists(exportDocument.getEIssn()) ?
            exportDocument.getEIssn() : exportDocument.getPrintIssn();
    }
}
