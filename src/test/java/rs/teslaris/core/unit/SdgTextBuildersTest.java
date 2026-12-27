package rs.teslaris.core.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import rs.teslaris.core.model.commontypes.LanguageTag;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.document.Journal;
import rs.teslaris.core.model.document.JournalPublication;
import rs.teslaris.core.model.person.Employment;
import rs.teslaris.core.model.person.ExpertiseOrSkill;
import rs.teslaris.core.model.person.LanguageKnowledge;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.sdg.SdgClassificationText;
import rs.teslaris.core.sdg.SdgTextBuilders;

public class SdgTextBuildersTest {

    private static MultiLingualContent content(String language, String text, int priority) {
        return new MultiLingualContent(new LanguageTag(language, language), text, priority);
    }

    @Test
    public void shouldPreferEnglishContent() {
        var contents = Set.of(content("SR", "Naslov", 1), content("EN", "Title", 2));

        assertEquals("Title", SdgTextBuilders.preferredContent(contents));
    }

    @Test
    public void shouldFallBackToHighestPriorityContent() {
        var contents = Set.of(content("SR", "Prvi", 1), content("DE", "Zweiter", 2),
            content("HU", " ", 0));

        assertEquals("Prvi", SdgTextBuilders.preferredContent(contents));
    }

    @Test
    public void shouldBuildDocumentTextWithJournalAsVenue() {
        var journal = new Journal();
        journal.setTitle(new HashSet<>(Set.of(content("EN", "Ocean Science", 1))));

        var publication = new JournalPublication();
        publication.setTitle(new HashSet<>(Set.of(content("EN", "Coral reefs", 1))));
        publication.setDescription(new HashSet<>(Set.of(content("EN", "We study reefs.", 1))));
        publication.setJournal(journal);

        assertEquals(new SdgClassificationText("Coral reefs", "We study reefs.", "Ocean Science"),
            SdgTextBuilders.forDocument(publication));
    }

    @Test
    public void shouldNotBuildDocumentTextWithoutTitle() {
        assertNull(SdgTextBuilders.forDocument(new JournalPublication()));
    }

    @Test
    public void shouldBuildPersonTextFromKeywordsAndExpertiseButNotLanguages() {
        var expertise = new ExpertiseOrSkill();
        expertise.setId(1);
        expertise.setName(new HashSet<>(Set.of(content("EN", "Hydrology", 1))));
        var language = new LanguageKnowledge();
        language.setId(2);
        language.setName(new HashSet<>(Set.of(content("EN", "English", 1))));

        var person = new Person();
        person.setKeyword(new HashSet<>(Set.of(content("EN", "water", 1))));
        person.setBiography(new HashSet<>(Set.of(content("EN", "Works on rivers.", 1))));
        person.setExpertisesAndSkills(new HashSet<>(Set.of(expertise, language)));

        assertEquals(new SdgClassificationText("water; Hydrology", "Works on rivers.", null),
            SdgTextBuilders.forPerson(person));
    }

    @Test
    public void shouldUseFirstBiographySentenceAsPersonTitleWithoutKeywords() {
        var person = new Person();
        person.setBiography(new HashSet<>(Set.of(
            content("EN", "Studies climate. Also teaches.", 1))));

        assertEquals(new SdgClassificationText("Studies climate.",
            "Studies climate. Also teaches.", null), SdgTextBuilders.forPerson(person));
    }

    @Test
    public void shouldNotBuildPersonTextWithoutAnyText() {
        assertNull(SdgTextBuilders.forPerson(new Person()));
    }

    @Test
    public void shouldNotBuildInvolvementTextWithoutDescription() {
        var employment = new Employment();
        employment.setDisplayOrganisationUnit(
            new HashSet<>(Set.of(content("EN", "Institute", 1))));

        assertNull(SdgTextBuilders.forInvolvement(employment));
    }

    @Test
    public void shouldBuildInvolvementTextFromOrganisationAndDescription() {
        var employment = new Employment();
        employment.setDisplayOrganisationUnit(
            new HashSet<>(Set.of(content("EN", "Institute", 1))));
        employment.setDescription(new HashSet<>(Set.of(content("EN", "Soil research.", 1))));

        assertEquals(new SdgClassificationText("Institute", "Soil research.", null),
            SdgTextBuilders.forInvolvement(employment));
    }

    @Test
    public void shouldCutFallbackTitleToTheFirstSentence() {
        assertEquals("One.", SdgTextBuilders.firstSentence("One. Two. Three."));
        assertEquals("No terminator", SdgTextBuilders.firstSentence("No terminator"));
    }
}
