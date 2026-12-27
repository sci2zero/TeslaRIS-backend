package rs.teslaris.core.converter.document;

import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import lombok.NoArgsConstructor;
import org.apache.logging.log4j.util.Strings;
import org.jbibtex.BibTeXEntry;
import org.jbibtex.Key;
import org.jbibtex.StringValue;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.MessageSource;
import org.springframework.context.NoSuchMessageException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.commontypes.MultilingualContentConverter;
import rs.teslaris.core.converter.commontypes.ResearchAreaConverter;
import rs.teslaris.core.converter.commontypes.SdgGoalScoreConverter;
import rs.teslaris.core.converter.person.PersonContributionConverter;
import rs.teslaris.core.dto.commontypes.TableExportRequestDTO;
import rs.teslaris.core.dto.document.DocumentDTO;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.document.Document;
import rs.teslaris.core.model.document.GeneticMaterial;
import rs.teslaris.core.model.document.IntangibleProduct;
import rs.teslaris.core.model.document.IntellectualProperty;
import rs.teslaris.core.model.document.JournalPublication;
import rs.teslaris.core.model.document.MaterialProduct;
import rs.teslaris.core.model.document.Monograph;
import rs.teslaris.core.model.document.MonographPublication;
import rs.teslaris.core.model.document.PerformanceRelatedOutput;
import rs.teslaris.core.model.document.Proceedings;
import rs.teslaris.core.model.document.ProceedingsPublication;
import rs.teslaris.core.model.document.Thesis;
import rs.teslaris.core.util.language.LanguageAbbreviations;
import rs.teslaris.core.util.search.StringUtil;

@Transactional
@Component
@NoArgsConstructor
public class DocumentPublicationConverter {

    private static MessageSource messageSource;

    @Autowired
    private DocumentPublicationConverter(MessageSource messageSource) {
        DocumentPublicationConverter.messageSource = messageSource;
    }


    public static DocumentDTO toDTO(Document document) {
        var dto = new DocumentDTO();
        setCommonFields(document, dto);
        return dto;
    }

    public static DocumentDTO toTypedDTO(Document document) {
        return switch (document) {
            case JournalPublication journalPublication ->
                JournalPublicationConverter.toDTO(journalPublication);
            case ProceedingsPublication proceedingsPublication ->
                ProceedingsPublicationConverter.toDTO(proceedingsPublication);
            case Proceedings proceedings -> ProceedingsConverter.toDTO(proceedings);
            case Monograph monograph -> MonographConverter.toDTO(monograph);
            case MonographPublication monographPublication ->
                MonographPublicationConverter.toDTO(monographPublication);
            case Thesis thesis -> ThesisConverter.toDTO(thesis);
            case IntangibleProduct intangibleProduct ->
                IntangibleProductConverter.toDTO(intangibleProduct);
            case IntellectualProperty intellectualProperty ->
                IntellectualPropertyConverter.toDTO(intellectualProperty);
            case MaterialProduct materialProduct -> MaterialProductConverter.toDTO(materialProduct);
            case GeneticMaterial geneticMaterial -> GeneticMaterialConverter.toDTO(geneticMaterial);
            case PerformanceRelatedOutput performanceRelatedOutput ->
                PerformanceRelatedOutputConverter.toDTO(performanceRelatedOutput);
            default -> toDTO(document);
        };
    }

    protected static void setCommonFields(Document publication, DocumentDTO publicationDTO) {
        publicationDTO.setId(publication.getId());
        publicationDTO.setTitle(
            MultilingualContentConverter.getMultilingualContentDTO(publication.getTitle()));
        publicationDTO.setSubTitle(
            MultilingualContentConverter.getMultilingualContentDTO(publication.getSubTitle()));
        publicationDTO.setDescription(
            MultilingualContentConverter.getMultilingualContentDTO(publication.getDescription()));
        publicationDTO.setKeywords(
            MultilingualContentConverter.getMultilingualContentDTO(publication.getKeywords()));
        publicationDTO.setRemark(
            MultilingualContentConverter.getMultilingualContentDTO(publication.getRemark()));

        publicationDTO.setGeoSpaceDescription(
            MultilingualContentConverter.getMultilingualContentDTO(
                publication.getGeoSpaceDescription()));
        publicationDTO.setChronologicalSpaceDescription(
            MultilingualContentConverter.getMultilingualContentDTO(
                publication.getChronologicalSpaceDescription()));
        publicationDTO.setCity(
            MultilingualContentConverter.getMultilingualContentDTO(publication.getCity()));
        publicationDTO.setEdition(
            MultilingualContentConverter.getMultilingualContentDTO(publication.getEdition()));

        if (Objects.nonNull(publication.getCountry())) {
            publicationDTO.setCountryId(publication.getCountry().getId());
            publicationDTO.setCountryName(MultilingualContentConverter.getMultilingualContentDTO(
                publication.getCountry().getName()));
        }

        publicationDTO.setContributions(
            PersonContributionConverter.documentContributionToDTO(publication.getContributors()));

        publicationDTO.setUris(publication.getUris());
        publicationDTO.setSdgs(SdgGoalScoreConverter.toDTO(publication.getSdgs()));
        publicationDTO.setDocumentDate(FlexibleDateConverter.toDTO(publication.getDocumentDate()));
        publicationDTO.setDoi(publication.getDoi());
        publicationDTO.setScopusId(publication.getScopusId());
        publicationDTO.setOpenAlexId(publication.getOpenAlexId());
        publicationDTO.setWebOfScienceId(publication.getWebOfScienceId());
        publicationDTO.setHandleId(publication.getHandleId());
        publicationDTO.setArxivId(publication.getArxivId());
        publicationDTO.setPubmedId(publication.getPubmedId());
        publicationDTO.setSsrnId(publication.getSsrnId());
        publicationDTO.setNationalId(publication.getNationalId());

        publicationDTO.setIsMetadataValid(publication.getIsMetadataValid());
        publicationDTO.setAreFilesValid(publication.getAreFilesValid());
        publicationDTO.setIsArchived(publication.getIsArchived());
        publicationDTO.setPeerReviewed(publication.getPeerReviewed());
        publicationDTO.setOpenAccess(publication.getOpenAccess());
        publicationDTO.setPublicationStatus(publication.getPublicationStatus());

        if (Objects.nonNull(publication.getEvent())) {
            publicationDTO.setEventId(publication.getEvent().getId());
        }

        publication.getFileItems().forEach(
            fileItem -> publicationDTO.getFileItems().add(DocumentFileConverter.toDTO(fileItem)));

        publication.getProofs()
            .forEach(proof -> publicationDTO.getProofs().add(DocumentFileConverter.toDTO(proof)));

        publication.getResearchAreas().forEach(researchArea -> {
            publicationDTO.getResearchAreasId().add(researchArea.getId());
            publicationDTO.getResearchAreas().add(ResearchAreaConverter.toDTO(researchArea));
        });
    }

    public static void setCommonFields(Document publication, BibTeXEntry entry,
                                       String defaultLanguageTag) {
        setMCBibTexField(publication.getTitle(), entry, BibTeXEntry.KEY_TITLE, defaultLanguageTag);
        setMCBibTexField(publication.getSubTitle(), entry, new Key("subtitle"), defaultLanguageTag);
        setMCBibTexField(publication.getDescription(), entry, new Key("abstract"),
            defaultLanguageTag);
        setMCBibTexField(publication.getKeywords(), entry, new Key("keywords"), defaultLanguageTag);

        if (Objects.nonNull(publication.getContributors()) &&
            !publication.getContributors().isEmpty()) {
            PersonContributionConverter.toBibTexAuthors(publication.getContributors(), entry);
        }

        if (FlexibleDate.isDatePresentAndValid(publication.getDocumentDate())) {
            entry.addField(BibTeXEntry.KEY_YEAR,
                new StringValue(String.valueOf(publication.getDocumentDate().getYear()),
                    StringValue.Style.BRACED));
        }

        if (StringUtil.valueExists(publication.getDoi())) {
            entry.addField(BibTeXEntry.KEY_DOI,
                new StringValue(publication.getDoi(), StringValue.Style.BRACED));
        }

        if (StringUtil.valueExists(publication.getScopusId())) {
            entry.addField(new Key("scopusId"),
                new StringValue(publication.getScopusId(), StringValue.Style.BRACED));
        }

        if (StringUtil.valueExists(publication.getOpenAlexId())) {
            entry.addField(new Key("openAlexId"),
                new StringValue(publication.getOpenAlexId(), StringValue.Style.BRACED));
        }

        if (StringUtil.valueExists(publication.getWebOfScienceId())) {
            entry.addField(new Key("wosId"),
                new StringValue(publication.getWebOfScienceId(), StringValue.Style.BRACED));
        }

        if (Objects.nonNull(publication.getEvent())) {
            setMCBibTexField(publication.getEvent().getName(), entry, new Key("event"),
                defaultLanguageTag);
        }

        if (Objects.nonNull(publication.getUris()) && !publication.getUris().isEmpty()) {
            entry.addField(BibTeXEntry.KEY_URL,
                new StringValue(Strings.join(publication.getUris(), ' '),
                    StringValue.Style.BRACED));
        }
    }

    public static void setCommonTaggedFields(Document publication, StringBuilder sb,
                                             String defaultLanguageTag, boolean refMan) {
        setMCTaggedField(publication.getTitle(), sb, refMan ? "TI" : "%T", defaultLanguageTag);
        setMCTaggedField(publication.getSubTitle(), sb, refMan ? "ST" : "%Z", defaultLanguageTag);
        setMCTaggedField(publication.getDescription(), sb, refMan ? "AB" : "%X",
            defaultLanguageTag);
        setMCTaggedField(publication.getKeywords(), sb, refMan ? "KW" : "%K", defaultLanguageTag);

        if (Objects.nonNull(publication.getContributors())) {
            PersonContributionConverter.toTaggedAuthors(publication.getContributors(), sb, refMan);
        }

        if (StringUtil.valueExists(publication.getDoi())) {
            sb.append(refMan ? "DO  - " : "%R ").append(publication.getDoi()).append("\n");
        }

        if (FlexibleDate.isDatePresentAndValid(publication.getDocumentDate())) {
            sb.append(refMan ? "PY  - " : "%D ").append(publication.getDocumentDate().getYear())
                .append("\n");
        }

        if (Objects.nonNull(publication.getUris()) && !publication.getUris().isEmpty()) {
            for (String uri : publication.getUris()) {
                sb.append(refMan ? "UR  - " : "%U ").append(uri).append("\n");
            }
        }
    }

    protected static void setMCBibTexField(Set<MultiLingualContent> content, BibTeXEntry entry,
                                           Key fieldKey, String defaultLanguageTag) {
        if (Objects.isNull(content) || content.isEmpty()) {
            return;
        }

        var defaultLanguage = !defaultLanguageTag.isBlank() ? defaultLanguageTag.toUpperCase() :
            LanguageAbbreviations.ENGLISH;
        var localizedContent =
            MultilingualContentConverter.getLocalizedContentWithLocale(content, defaultLanguage);
        var defaultContent = localizedContent.a;
        defaultLanguage = localizedContent.b;

        if (defaultContent.isEmpty()) {
            var firstEntry = content.stream().findFirst();
            if (firstEntry.isEmpty()) {
                return; // should never happen
            }

            defaultContent = firstEntry.get().getContent();
            defaultLanguage = firstEntry.get().getLanguage().getLanguageTag();
        }

        entry.addField(fieldKey, new StringValue(defaultContent, StringValue.Style.BRACED));

        var finalDefaultLanguage = defaultLanguage;
        content.forEach(mc -> {
            if (Objects.nonNull(mc.getLanguage()) && Objects.nonNull(mc.getContent()) &&
                !mc.getLanguage().getLanguageTag().equalsIgnoreCase(finalDefaultLanguage)) {
                var langKey =
                    new Key(fieldKey.getValue() + "[" + mc.getLanguage().getLanguageTag() + "]");
                entry.addField(langKey, new StringValue(mc.getContent(), StringValue.Style.BRACED));
            }
        });
    }


    protected static void setMCTaggedField(Set<MultiLingualContent> content, StringBuilder sb,
                                           String fieldTag, String defaultLanguageTag) {
        if (Objects.isNull(content) || content.isEmpty()) {
            return;
        }

        var defaultLanguage = !defaultLanguageTag.isBlank() ? defaultLanguageTag.toUpperCase() :
            LanguageAbbreviations.ENGLISH;
        var localizedContent =
            MultilingualContentConverter.getLocalizedContentWithLocale(content, defaultLanguage);
        var defaultContent = localizedContent.a;
        defaultLanguage = localizedContent.b;

        if (defaultContent.isEmpty()) {
            var firstEntry = content.stream().findFirst();
            if (firstEntry.isEmpty()) {
                return; // should never happen
            }
            defaultContent = firstEntry.get().getContent();
            defaultLanguage = firstEntry.get().getLanguage().getLanguageTag();
        }

        sb.append(fieldTag).append(fieldTag.startsWith("%") ? " " : "  - ").append(defaultContent)
            .append("\n");

        if (!fieldTag.equals("TI")) {
            return;
        }

        var finalDefaultLanguage = defaultLanguage;
        content.forEach(mc -> {
            if (Objects.nonNull(mc.getLanguage()) && Objects.nonNull(mc.getContent()) &&
                !mc.getLanguage().getLanguageTag().equalsIgnoreCase(finalDefaultLanguage)) {
                sb.append("TT  - ").append(mc.getContent()).append("\n");
            }
        });
    }

    public static BibTeXEntry toBibTeXEntry(Document document, String defaultLanguageTag) {
        return switch (document) {
            case Thesis thesis -> ThesisConverter.toBibTexEntry(thesis, defaultLanguageTag);
            case IntangibleProduct intangibleProduct -> IntangibleProductConverter.toBibTexEntry(
                intangibleProduct, defaultLanguageTag);
            case IntellectualProperty intellectualProperty ->
                IntellectualPropertyConverter.toBibTexEntry(
                    intellectualProperty, defaultLanguageTag);
            case JournalPublication journalPublication ->
                JournalPublicationConverter.toBibTexEntry(journalPublication, defaultLanguageTag);
            case Monograph monograph ->
                MonographConverter.toBibTexEntry(monograph, defaultLanguageTag);
            case MonographPublication monographPublication ->
                MonographPublicationConverter.toBibTexEntry(monographPublication,
                    defaultLanguageTag);
            case Proceedings proceedings ->
                ProceedingsConverter.toBibTexEntry(proceedings, defaultLanguageTag);
            case ProceedingsPublication proceedingsPublication ->
                ProceedingsPublicationConverter.toBibTexEntry(proceedingsPublication,
                    defaultLanguageTag);
            case MaterialProduct materialProduct ->
                MaterialProductConverter.toBibTexEntry(materialProduct, defaultLanguageTag);
            case GeneticMaterial geneticMaterial ->
                GeneticMaterialConverter.toBibTexEntry(geneticMaterial, defaultLanguageTag);
            case PerformanceRelatedOutput performanceRelatedOutput ->
                PerformanceRelatedOutputConverter.toBibTexEntry(performanceRelatedOutput,
                    defaultLanguageTag);
            default -> throw new IllegalArgumentException(
                "Unsupported document type: " + document.getClass().getSimpleName());
        };
    }

    public static String toTaggedFormat(Document document, String defaultLanguageTag,
                                        boolean refMan) {
        return switch (document) {
            case Thesis thesis ->
                ThesisConverter.toTaggedFormat(thesis, defaultLanguageTag, refMan);
            case IntangibleProduct intangibleProduct ->
                IntangibleProductConverter.toTaggedFormat(intangibleProduct, defaultLanguageTag,
                    refMan);
            case IntellectualProperty intellectualProperty ->
                IntellectualPropertyConverter.toTaggedFormat(intellectualProperty,
                    defaultLanguageTag, refMan);
            case JournalPublication journalPublication ->
                JournalPublicationConverter.toTaggedFormat(journalPublication, defaultLanguageTag,
                    refMan);
            case Monograph monograph ->
                MonographConverter.toTaggedFormat(monograph, defaultLanguageTag, refMan);
            case MonographPublication monographPublication ->
                MonographPublicationConverter.toTaggedFormat(monographPublication,
                    defaultLanguageTag, refMan);
            case Proceedings proceedings ->
                ProceedingsConverter.toTaggedFormat(proceedings, defaultLanguageTag, refMan);
            case ProceedingsPublication proceedingsPublication ->
                ProceedingsPublicationConverter.toTaggedFormat(proceedingsPublication,
                    defaultLanguageTag, refMan);
            case MaterialProduct materialProduct ->
                MaterialProductConverter.toTaggedFormat(materialProduct, defaultLanguageTag,
                    refMan);
            case GeneticMaterial geneticMaterial ->
                GeneticMaterialConverter.toTaggedFormat(geneticMaterial, defaultLanguageTag,
                    refMan);
            case PerformanceRelatedOutput performanceRelatedOutput ->
                PerformanceRelatedOutputConverter.toTaggedFormat(performanceRelatedOutput,
                    defaultLanguageTag, refMan);
            default -> throw new IllegalArgumentException(
                "Unsupported document type: " + document.getClass().getSimpleName());
        };
    }

    public static String getBibliographicExportEntity(TableExportRequestDTO request,
                                                      Document document) {
        return switch (request.getExportFileType()) {
            case BIB -> StringUtil.bibTexEntryToString(
                DocumentPublicationConverter.toBibTeXEntry(document, request.getExportLanguage()));
            case RIS ->
                DocumentPublicationConverter.toTaggedFormat(document, request.getExportLanguage(),
                    true);
            case ENW ->
                DocumentPublicationConverter.toTaggedFormat(document, request.getExportLanguage(),
                    false);
            default -> throw new IllegalStateException("Unexpected value: " +
                request.getExportFileType()); // should never happen
        };
    }

    protected static String getAuthorReprintString(String defaultLanguageTag) {
        defaultLanguageTag = defaultLanguageTag.toLowerCase();

        try {
            return messageSource.getMessage(
                "authorReprint",
                new Object[] {},
                Locale.forLanguageTag(defaultLanguageTag)
            );
        } catch (NoSuchMessageException e) {
            return messageSource.getMessage(
                "authorReprint",
                new Object[] {},
                Locale.forLanguageTag(LanguageAbbreviations.ENGLISH.toLowerCase())
            );
        }
    }
}
