package rs.teslaris.revisioner.unit;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.document.JournalPublicationDTO;
import rs.teslaris.core.dto.funding.FundingDTO;
import rs.teslaris.core.dto.project.ProjectDTO;
import rs.teslaris.revisioner.util.fixators.LostCharacterRules;
import rs.teslaris.revisioner.util.fixators.impl.LostCharacterFixator;

public class LostCharacterFixatorTest {

    private final LostCharacterFixator lostCharacterFixator = new LostCharacterFixator();

    private static MultilingualContentDTO content(String text) {
        var multilingualContent = new MultilingualContentDTO();
        multilingualContent.setContent(text);
        return multilingualContent;
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "Red tide in Ainan, Ehime [¿¿¿¿¿¿¿¿¿¿¿¿·¿¿¿¿¿¿¿]|Red tide in Ainan, Ehime",
        "Noncoding RNA in blood [¿¿¿¿¿¿¿RNA¿¿¿¿¿]|Noncoding RNA in blood",
        "Fish stress response  [¿¿¿¿¿¿]|Fish stress response",
        "Natural Yellow tail (¿¿¿¿¿¿¿¿¿¿)|Natural Yellow tail",
        "Natural Yellow tail (¿¿¿¿¿¿¿|Natural Yellow tail",
        "Fish [¿¿¿¿:¿¿¿¿] and (note) here|Fish and (note) here",
        "In the area of ¿¿Cellular Biology.|In the area of Cellular Biology.",
        "Area of ¿¿periphery in the area of ¿¿Rio de Janeiro|Area of periphery in the area of Rio de Janeiro"
    })
    public void shouldRemoveLostCharacterTraces(String text, String expected) {
        assertEquals(expected, LostCharacterRules.normalise(text));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "¿Qué pasa?",
        "Academia de Studii Economice din Bucure¿ti",
        "¿¿¿¿, ¿¿¿¿¿¿¿¿ ¿ ¿¿¿¿ ¿¿¿¿¿¿¿¿: ¿¿¿¿¿¿-¿¿¿¿",
        "Plain title without lost characters"
    })
    public void shouldLeaveTextUntouchedWhenNothingCanBeRecovered(String text) {
        assertEquals(text, LostCharacterRules.normalise(text));
    }

    @Test
    public void shouldCleanProjectName() {
        var project = new ProjectDTO();
        project.setName(List.of(content("Development of export quality Yellow tail [¿¿¿¿¿¿]")));

        lostCharacterFixator.applyFix(project);

        assertEquals("Development of export quality Yellow tail",
            project.getName().getFirst().getContent());
    }

    @Test
    public void shouldCleanFundingNameAndDescription() {
        var funding = new FundingDTO();
        funding.setName(List.of(content("Artificial breeding system for fish [¿¿¿¿¿¿¿¿]")));
        funding.setDescription(List.of(content("Studies in the area of ¿¿Education.")));

        lostCharacterFixator.applyFix(funding);

        assertEquals("Artificial breeding system for fish",
            funding.getName().getFirst().getContent());
        assertEquals("Studies in the area of Education.",
            funding.getDescription().getFirst().getContent());
    }

    @Test
    public void shouldCleanDocumentTitle() {
        var document = new JournalPublicationDTO();
        document.setTitle(List.of(content("Somatic cell epigenetics in fish [¿¿¿¿¿¿¿¿¿]")));

        lostCharacterFixator.applyFix(document);

        assertEquals("Somatic cell epigenetics in fish",
            document.getTitle().getFirst().getContent());
    }

    @Test
    public void shouldIgnoreMissingFields() {
        assertDoesNotThrow(() -> lostCharacterFixator.applyFix(new ProjectDTO()));
        assertDoesNotThrow(() -> lostCharacterFixator.applyFix(new FundingDTO()));
        assertDoesNotThrow(() -> lostCharacterFixator.applyFix(new JournalPublicationDTO()));
    }
}
