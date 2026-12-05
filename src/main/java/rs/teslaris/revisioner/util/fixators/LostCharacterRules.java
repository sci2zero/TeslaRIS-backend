package rs.teslaris.revisioner.util.fixators;

import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;

/**
 * The traces of characters a source could not encode and wrote as "¿" (a Japanese title in
 * brackets, a lost quote before a word), removed. A single "¿" is kept, being a valid Spanish
 * mark, and so is a text that would keep no letter or digit.
 */
public final class LostCharacterRules {

    private static final Pattern LOST_BRACKETED =
        Pattern.compile("[ \\t]*[\\[(][^\\[\\]()]*¿¿[^\\[\\]()]*(?:[\\])]|$)");

    private static final Pattern LOST_RUN = Pattern.compile("¿{2,}(?:[\\s·:,.\\-]*¿+)*");

    private static final Pattern LETTER_OR_DIGIT = Pattern.compile("[\\p{L}\\p{N}]");

    private static final Pattern HORIZONTAL_WHITESPACE = Pattern.compile("[ \\t]{2,}");


    private LostCharacterRules() {
    }

    public static String normalise(String text) {
        if (Objects.isNull(text) || !text.contains("¿¿")) {
            return text;
        }

        var withoutBracketed = LOST_BRACKETED.matcher(text).replaceAll("");
        var withoutRuns = LOST_RUN.matcher(withoutBracketed).replaceAll("");
        var normalised = HORIZONTAL_WHITESPACE.matcher(withoutRuns).replaceAll(" ").strip();

        return LETTER_OR_DIGIT.matcher(normalised).find() ? normalised : text;
    }

    public static void normalise(List<MultilingualContentDTO> multilingualContent) {
        if (Objects.isNull(multilingualContent)) {
            return;
        }

        multilingualContent.stream().filter(Objects::nonNull)
            .forEach(content -> content.setContent(normalise(content.getContent())));
    }
}
