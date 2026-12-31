package rs.teslaris.exporter.model.converter.skgif;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.skgif.common.SKGIFAgentRef;
import rs.teslaris.core.model.skgif.common.SKGIFIdentifier;
import rs.teslaris.core.util.language.LanguageAbbreviations;
import rs.teslaris.core.util.persistence.IdentifierUtil;
import rs.teslaris.core.util.search.StringUtil;
import rs.teslaris.exporter.model.common.ExportDocument;
import rs.teslaris.exporter.model.common.ExportMultilingualContent;
import rs.teslaris.exporter.model.common.ExportPerson;
import rs.teslaris.exporter.util.skgif.SKGIFLocalIdentifier;

public class BaseConverter {

    /**
     * A reference to a person or an organisation. A record gives its identifier, and a name with
     * no record behind it gives a nested object, because a plain name is read as a relative IRI
     * in RDF and collapses onto the base address.
     */
    protected static Object agentReference(Integer databaseId, String displayName,
                                           String entityType) {
        if (Objects.nonNull(databaseId)) {
            return SKGIFLocalIdentifier.of(entityType, databaseId);
        }

        if (!StringUtil.valueExists(displayName)) {
            return null;
        }

        return new SKGIFAgentRef(
            IdentifierUtil.identifierPrefix + SKGIFAgentRef.GENERATED_PREFIX + entityType + "-" +
                toSlug(displayName), entityType, displayName.trim());
    }

    protected static Object personReference(ExportPerson person, String displayName) {
        var linkable = Objects.nonNull(person) && !Boolean.TRUE.equals(person.getDeleted());

        return agentReference(linkable ? person.getDatabaseId() : null, displayName,
            SKGIFLocalIdentifier.PERSON);
    }

    private static String toSlug(String value) {
        var slug = value.trim().toLowerCase()
            .replaceAll("[^a-z0-9]+", "-")
            .replaceAll("(^-|-$)", "");

        return slug.length() > 60 ? slug.substring(0, 60) : slug;
    }

    protected static Map<String, String> toLanguageMap(
        List<ExportMultilingualContent> exportMC) {
        if (Objects.isNull(exportMC) || exportMC.isEmpty()) {
            return null;
        }

        var languageMap = new HashMap<String, String>();
        exportMC.stream()
            .filter(Objects::nonNull)
            .filter(mc -> StringUtil.valueExists(mc.getLanguageTag()) &&
                StringUtil.valueExists(mc.getContent()))
            .sorted(Comparator.comparingInt(ExportMultilingualContent::getPriority))
            .forEach(mc -> languageMap.putIfAbsent(mc.getLanguageTag().toLowerCase(),
                mc.getContent()));

        return languageMap.isEmpty() ? null : languageMap;
    }

    protected static String toDateTime(String date) {
        return switch (date.length()) {
            case 4 -> date + "-01-01T00:00:00";
            case 7 -> date + "-01T00:00:00";
            case 10 -> date + "T00:00:00";
            default -> date;
        };
    }

    protected static LocalDateTime toStartDateTime(FlexibleDate date) {
        var start = FlexibleDate.toLocalDate(date);
        return Objects.nonNull(start) ? start.atStartOfDay() : null;
    }

    protected static LocalDateTime toEndDateTime(FlexibleDate date) {
        var end = FlexibleDate.toLocalDateEnd(date);
        return Objects.nonNull(end) ? end.atTime(23, 59, 59) : null;
    }

    protected static String extractTitleFromMC(List<ExportMultilingualContent> exportMC) {
        if (Objects.isNull(exportMC)) {
            return "";
        }

        return exportMC.stream()
            .filter(
                mc -> mc.getLanguageTag().equalsIgnoreCase(LanguageAbbreviations.ENGLISH))
            .findFirst()
            .orElse(
                exportMC.stream().findFirst().orElse(
                    new ExportMultilingualContent(LanguageAbbreviations.ENGLISH, "",
                        1))).getContent();
    }

    protected static void populateIdentifiers(List<SKGIFIdentifier> identifiers,
                                              ExportDocument document) {
        if (StringUtil.valueExists(document.getDoi())) {
            identifiers.add(new SKGIFIdentifier("doi", document.getDoi()));
        }

        if (StringUtil.valueExists(document.getScopus())) {
            identifiers.add(new SKGIFIdentifier("url",
                "https://www.scopus.com/pages/publications/" + document.getScopus()));
        }

        if (StringUtil.valueExists(document.getOpenAlex())) {
            identifiers.add(new SKGIFIdentifier("openalex", document.getOpenAlex()));
        }

        if (StringUtil.valueExists(document.getEIssn())) {
            identifiers.add(new SKGIFIdentifier("eissn", document.getEIssn()));
        }

        if (StringUtil.valueExists(document.getPrintIssn())) {
            identifiers.add(new SKGIFIdentifier("issn", document.getPrintIssn()));
        }

        if (StringUtil.valueExists(document.getEIsbn())) {
            identifiers.add(new SKGIFIdentifier("isbn", document.getEIsbn()));
        } else if (StringUtil.valueExists(document.getPrintIsbn())) {
            identifiers.add(new SKGIFIdentifier("isbn", document.getPrintIsbn()));
        }
    }
}
