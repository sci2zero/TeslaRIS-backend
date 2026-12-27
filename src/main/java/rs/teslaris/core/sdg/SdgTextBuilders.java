package rs.teslaris.core.sdg;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.util.StringUtils;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.document.Document;
import rs.teslaris.core.model.document.Event;
import rs.teslaris.core.model.document.JournalPublication;
import rs.teslaris.core.model.document.OrganisationUnitContribution;
import rs.teslaris.core.model.document.PersonContribution;
import rs.teslaris.core.model.document.PersonDocumentContribution;
import rs.teslaris.core.model.document.PersonEventContribution;
import rs.teslaris.core.model.document.PersonPublicationSeriesContribution;
import rs.teslaris.core.model.document.ProceedingsPublication;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.person.Education;
import rs.teslaris.core.model.person.Involvement;
import rs.teslaris.core.model.person.LanguageKnowledge;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.util.language.LanguageAbbreviations;

public final class SdgTextBuilders {

    private static final int MAX_FALLBACK_TITLE_LENGTH = 300;

    private static final String TOPIC_DELIMITER = "; ";

    private static final String PARAGRAPH_DELIMITER = "\n\n";


    private SdgTextBuilders() {
    }

    public static SdgClassificationText forDocument(Document document) {
        var title = preferredContent(document.getTitle());
        if (!StringUtils.hasText(title)) {
            return null;
        }

        return new SdgClassificationText(title, preferredContent(document.getDescription()),
            venueOf(document));
    }

    public static SdgClassificationText forPerson(Person person) {
        var topics = new ArrayList<String>();
        addIfPresent(topics, preferredContent(person.getKeyword()));

        if (Objects.nonNull(person.getExpertisesAndSkills())) {
            person.getExpertisesAndSkills().stream()
                .filter(expertise -> Objects.nonNull(expertise) &&
                    !(expertise instanceof LanguageKnowledge))
                .map(expertise -> preferredContent(expertise.getName()))
                .forEach(name -> addIfPresent(topics, name));
        }

        var biography = preferredContent(person.getBiography());

        if (!topics.isEmpty()) {
            return new SdgClassificationText(String.join(TOPIC_DELIMITER, topics), biography,
                null);
        }

        if (StringUtils.hasText(biography)) {
            return new SdgClassificationText(firstSentence(biography), biography, null);
        }

        return null;
    }

    public static SdgClassificationText forInvolvement(Involvement involvement) {
        var description = preferredContent(involvement.getDescription());
        if (!StringUtils.hasText(description)) {
            return null;
        }

        var title = involvement instanceof Education education
            ? preferredContent(education.getTitle())
            : null;

        if (!StringUtils.hasText(title)) {
            title = organisationUnitName(involvement.getOrganisationUnit(),
                involvement.getDisplayOrganisationUnit());
        }

        return withFallbackTitle(title,
            paragraphs(description, preferredContent(involvement.getKeywords())));
    }

    public static SdgClassificationText forPersonContribution(PersonContribution contribution) {
        var description = preferredContent(contribution.getContributionDescription());
        if (!StringUtils.hasText(description)) {
            return null;
        }

        var title = switch (contribution) {
            case PersonDocumentContribution documentContribution ->
                Objects.nonNull(documentContribution.getDocument())
                    ? preferredContent(documentContribution.getDocument().getTitle())
                    : null;
            case PersonEventContribution eventContribution -> firstNonBlank(
                eventName(eventContribution.getEvent()),
                preferredContent(eventContribution.getDisplayEvent()));
            case PersonPublicationSeriesContribution seriesContribution ->
                Objects.nonNull(seriesContribution.getPublicationSeries())
                    ? preferredContent(seriesContribution.getPublicationSeries().getTitle())
                    : null;
            default -> null;
        };

        return withFallbackTitle(title,
            paragraphs(description, preferredContent(contribution.getKeywords())));
    }

    public static SdgClassificationText forOrganisationUnitContribution(
        OrganisationUnitContribution contribution) {
        var description = preferredContent(contribution.getContributionDescription());
        if (!StringUtils.hasText(description)) {
            return null;
        }

        return withFallbackTitle(organisationUnitName(contribution.getOrganisationUnit(),
            contribution.getDisplayOrganisationUnit()), description);
    }

    public static SdgClassificationText withFallbackTitle(String title, String abstractText) {
        if (StringUtils.hasText(title)) {
            return new SdgClassificationText(title.trim(), abstractText, null);
        }

        if (!StringUtils.hasText(abstractText)) {
            return null;
        }

        return new SdgClassificationText(firstSentence(abstractText), abstractText, null);
    }

    public static String preferredContent(Collection<MultiLingualContent> contents) {
        if (Objects.isNull(contents) || contents.isEmpty()) {
            return null;
        }

        var usable = contents.stream()
            .filter(content -> Objects.nonNull(content) &&
                StringUtils.hasText(content.getContent()))
            .toList();

        var byPriority = Comparator.comparingInt(MultiLingualContent::getPriority);

        return usable.stream()
            .filter(SdgTextBuilders::isEnglish)
            .min(byPriority)
            .or(() -> usable.stream().min(byPriority))
            .map(content -> content.getContent().trim())
            .orElse(null);
    }

    public static String paragraphs(String... parts) {
        var joined = Stream.of(parts)
            .filter(StringUtils::hasText)
            .map(String::trim)
            .collect(Collectors.joining(PARAGRAPH_DELIMITER));

        return joined.isEmpty() ? null : joined;
    }

    public static String firstNonBlank(String... candidates) {
        return Stream.of(candidates)
            .filter(StringUtils::hasText)
            .map(String::trim)
            .findFirst()
            .orElse(null);
    }

    public static String firstSentence(String text) {
        var trimmed = text.trim();
        var end = trimmed.length();

        for (var terminator : List.of(". ", "! ", "? ", "\n")) {
            var index = trimmed.indexOf(terminator);
            if (index > 0 && index + 1 < end) {
                end = index + 1;
            }
        }

        var sentence = trimmed.substring(0, Math.min(end, MAX_FALLBACK_TITLE_LENGTH)).trim();
        return sentence.isEmpty() ? trimmed.substring(0,
            Math.min(trimmed.length(), MAX_FALLBACK_TITLE_LENGTH)) : sentence;
    }

    private static String venueOf(Document document) {
        return switch (document) {
            case JournalPublication journalPublication ->
                Objects.nonNull(journalPublication.getJournal())
                    ? preferredContent(journalPublication.getJournal().getTitle())
                    : null;
            case ProceedingsPublication proceedingsPublication -> firstNonBlank(
                Objects.nonNull(proceedingsPublication.getProceedings())
                    ? preferredContent(proceedingsPublication.getProceedings().getTitle())
                    : null,
                eventName(proceedingsPublication.getEvent()),
                Objects.nonNull(proceedingsPublication.getProceedings())
                    ? eventName(proceedingsPublication.getProceedings().getEvent())
                    : null);
            default -> null;
        };
    }

    private static String eventName(Event event) {
        return Objects.nonNull(event) ? preferredContent(event.getName()) : null;
    }

    private static String organisationUnitName(OrganisationUnit organisationUnit,
                                               Collection<MultiLingualContent> displayName) {
        return firstNonBlank(
            Objects.nonNull(organisationUnit) ? preferredContent(organisationUnit.getName()) :
                null,
            preferredContent(displayName));
    }

    private static boolean isEnglish(MultiLingualContent content) {
        var language = content.getLanguage();
        return Objects.nonNull(language) && Objects.nonNull(language.getLanguageTag()) &&
            language.getLanguageTag().toUpperCase(Locale.ROOT)
                .startsWith(LanguageAbbreviations.ENGLISH);
    }

    private static void addIfPresent(List<String> target, String value) {
        if (StringUtils.hasText(value)) {
            target.add(value.trim());
        }
    }
}
