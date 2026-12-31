package rs.teslaris.exporter.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.mongodb.core.query.Query;
import rs.teslaris.core.model.project.PersonProjectContributionType;
import rs.teslaris.core.model.skgif.common.SKGIFAgentRef;
import rs.teslaris.core.util.persistence.IdentifierUtil;
import rs.teslaris.exporter.model.common.ExportContribution;
import rs.teslaris.exporter.model.common.ExportDocument;
import rs.teslaris.exporter.model.common.ExportFunding;
import rs.teslaris.exporter.model.common.ExportPerson;
import rs.teslaris.exporter.model.common.ExportProject;
import rs.teslaris.exporter.model.common.ExportProjectPersonContribution;
import rs.teslaris.exporter.model.common.ExportPublicationType;
import rs.teslaris.exporter.model.converter.skgif.GrantConverter;
import rs.teslaris.exporter.model.converter.skgif.ResearchProductConverter;
import rs.teslaris.exporter.model.converter.skgif.VenueConverter;
import rs.teslaris.exporter.util.skgif.GrantFilteringUtil;
import rs.teslaris.exporter.util.skgif.ResearchProductFilteringUtil;
import rs.teslaris.exporter.util.skgif.SKGIFFilterCriteria;
import rs.teslaris.exporter.util.skgif.SKGIFLocalIdentifier;
import rs.teslaris.exporter.util.skgif.VenueFilteringUtil;

public class SKGIFHiddenPersonTest {

    private static final String HIDDEN_PERSON_EXCLUDED = "\"person.deleted\": {\"$ne\": true}";

    private String originalPrefix;

    private String originalLegacyPrefix;

    private static ExportPerson person(int id, boolean hidden) {
        var person = new ExportPerson();
        person.setDatabaseId(id);
        person.setDeleted(hidden);
        return person;
    }

    private static ExportContribution contribution(int personId, String name, boolean hidden) {
        var contribution = new ExportContribution();
        contribution.setPerson(person(personId, hidden));
        contribution.setDisplayName(name);
        contribution.setDeclaredContributions(new ArrayList<>());
        return contribution;
    }

    private static ExportDocument document(ExportPublicationType type) {
        var document = new ExportDocument();
        document.setDatabaseId(1);
        document.setType(type);
        return document;
    }

    private static void assertLinked(Object reference, int personId) {
        assertEquals(SKGIFLocalIdentifier.of(SKGIFLocalIdentifier.PERSON, personId), reference);
    }

    private static void assertOnlyNamed(Object reference, String name) {
        var agent = assertInstanceOf(SKGIFAgentRef.class, reference);
        assertEquals(name, agent.getName());
        assertTrue(agent.getLocalIdentifier().contains(SKGIFAgentRef.GENERATED_PREFIX));
    }

    @BeforeEach
    void setUp() {
        originalPrefix = IdentifierUtil.identifierPrefix;
        originalLegacyPrefix = IdentifierUtil.legacyIdentifierPrefix;
        IdentifierUtil.identifierPrefix = "(TESLARIS)";
        IdentifierUtil.legacyIdentifierPrefix = "(LEGACY)";
    }

    @AfterEach
    void tearDown() {
        IdentifierUtil.identifierPrefix = originalPrefix;
        IdentifierUtil.legacyIdentifierPrefix = originalLegacyPrefix;
    }

    @Test
    void shouldLinkOnlyVisibleContributorsOfProduct() {
        // Given
        var document = document(ExportPublicationType.JOURNAL_PUBLICATION);
        document.setAuthors(new ArrayList<>(List.of(contribution(5, "Visible Author", false),
            contribution(6, "Hidden Author", true))));

        // When
        var contributions =
            ResearchProductConverter.toSKGIF(document).getFirst().getContributions();

        // Then
        assertLinked(contributions.get(0).getBy(), 5);
        assertOnlyNamed(contributions.get(1).getBy(), "Hidden Author");
    }

    @Test
    void shouldLinkOnlyVisibleEditorsAndBoardMembersOfVenue() {
        // Given
        var document = document(ExportPublicationType.JOURNAL);
        document.setEditors(new ArrayList<>(List.of(contribution(5, "Visible Editor", false),
            contribution(6, "Hidden Editor", true))));
        document.setBoardMembers(
            new ArrayList<>(List.of(contribution(7, "Hidden Member", true))));

        // When
        var contributions = VenueConverter.toSKGIF(document).getFirst().getContributions();

        // Then
        assertLinked(contributions.get(0).getBy(), 5);
        assertOnlyNamed(contributions.get(1).getBy(), "Hidden Editor");
        assertOnlyNamed(contributions.get(2).getBy(), "Hidden Member");
    }

    @Test
    void shouldNotLinkHiddenContributorOfGrant() {
        // Given
        var contribution = new ExportProjectPersonContribution();
        contribution.setPerson(person(6, true));
        contribution.setDisplayName("Hidden Leader");
        contribution.setContributionType(PersonProjectContributionType.PRINCIPLE_INVESTIGATOR);
        var project = new ExportProject();
        project.setPersons(new ArrayList<>(List.of(contribution)));
        var funding = new ExportFunding();
        funding.setDatabaseId(9);
        funding.setProject(project);

        // When
        var contributions = GrantConverter.toSKGIF(funding).getFirst().getContributions();

        // Then
        assertOnlyNamed(contributions.getFirst().getBy(), "Hidden Leader");
    }

    @ParameterizedTest
    @ValueSource(strings = {"contributions.by:(TESLARIS)person-6",
        "contributions.by.identifiers.value:0000-0001-2345-6789"})
    void shouldNotFindProductsByHiddenPerson(String filter) {
        // Given
        var query = new Query();

        // When
        ResearchProductFilteringUtil.addQueryFilters(new SKGIFFilterCriteria(filter), query);

        // Then
        assertTrue(query.getQueryObject().toJson().contains(HIDDEN_PERSON_EXCLUDED));
    }

    @Test
    void shouldNotFindVenuesAndGrantsByHiddenPerson() {
        // Given
        var venueQuery = new Query();
        var grantQuery = new Query();
        var filter = "contributions.by:(TESLARIS)person-6";

        // When
        VenueFilteringUtil.addQueryFilters(new SKGIFFilterCriteria(filter), venueQuery);
        GrantFilteringUtil.addQueryFilters(new SKGIFFilterCriteria(filter), grantQuery);

        // Then
        assertTrue(venueQuery.getQueryObject().toJson().contains(HIDDEN_PERSON_EXCLUDED));
        assertTrue(grantQuery.getQueryObject().toJson().contains(HIDDEN_PERSON_EXCLUDED));
    }

    @ParameterizedTest
    @ValueSource(strings = {"contributions.by:(TESLARIS)person-6",
        "contributions.by.identifiers.value:0000-0001-2345-6789",
        "contributions.declared_affiliations:(TESLARIS)organisation-2"})
    void shouldSearchProductsByStoredAdvisorField(String filter) {
        // Given
        var query = new Query();

        // When
        ResearchProductFilteringUtil.addQueryFilters(new SKGIFFilterCriteria(filter), query);

        // Then
        var json = query.getQueryObject().toJson();
        assertTrue(json.contains("\"advisors\""));
        assertFalse(json.contains("\"advisor\""));
    }
}
