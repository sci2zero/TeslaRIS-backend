package rs.teslaris.exporter.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import rs.teslaris.core.model.commontypes.ApplicableEntityType;
import rs.teslaris.exporter.util.PushTargetsConfigurationLoader.Auth;
import rs.teslaris.exporter.util.PushTargetsConfigurationLoader.AuthType;
import rs.teslaris.exporter.util.PushTargetsConfigurationLoader.PushTarget;
import rs.teslaris.exporter.util.push.NavigationIdentifiers;

public class NavigationIdentifiersTest {

    private static final String NAMESPACE = "http://vivo.example/individual/";

    private static PushTarget target(String hostUrl, List<String> entityTypes) {
        return target(hostUrl, "vivo", entityTypes);
    }

    private static PushTarget target(String hostUrl, String profile, List<String> entityTypes) {
        return new PushTarget("vivo-local", profile, true, "http://vivo.example/api/sparqlUpdate",
            "http://graph.example", NAMESPACE, new Auth(AuthType.NONE, null, null), 100, null,
            List.of("EN"), entityTypes, null, null, hostUrl);
    }

    @Test
    public void shouldBuildUrlTemplateOfConfiguredHost() {
        // Given
        var target = target("http://localhost:8080/vivo", List.of("persons"));

        // When
        var description = NavigationIdentifiers.describe(target);

        // Then
        assertEquals("http://localhost:8080/vivo/display/{ID}", description.urlTemplate());
        assertEquals("vivo-local", description.code());
        assertEquals("VIVO", description.title());
    }

    @Test
    public void shouldIgnoreTrailingSlashOfConfiguredHost() {
        // Given
        var target = target("http://localhost:8080/vivo//", List.of("persons"));

        // When
        var description = NavigationIdentifiers.describe(target);

        // Then
        assertEquals("http://localhost:8080/vivo/display/{ID}", description.urlTemplate());
    }

    @Test
    public void shouldUseLocalNameAsPathOfUnknownProfile() {
        // Given
        var target = target("http://other.example/app", "other", List.of("persons"));

        // When
        var description = NavigationIdentifiers.describe(target);

        // Then
        assertEquals("http://other.example/app/{ID}", description.urlTemplate());
    }

    @Test
    public void shouldFallBackToNamespaceWhenHostIsMissing() {
        // Given
        var target = target(null, List.of("persons"));

        // When
        var description = NavigationIdentifiers.describe(target);

        // Then
        assertEquals(NAMESPACE + "{ID}", description.urlTemplate());
    }

    @Test
    public void shouldDeriveApplicableTypesOfPushedSets() {
        // Given
        var target = target(null, List.of("persons", "documents", "research_areas"));

        // When
        var description = NavigationIdentifiers.describe(target);

        // Then
        assertTrue(description.applicableTypes().contains(ApplicableEntityType.PERSON));
        assertTrue(description.applicableTypes().contains(ApplicableEntityType.DOCUMENT));
        assertTrue(
            description.applicableTypes().contains(ApplicableEntityType.PUBLICATION_SERIES));
        assertFalse(description.applicableTypes().contains(ApplicableEntityType.PROJECT));
    }
}
