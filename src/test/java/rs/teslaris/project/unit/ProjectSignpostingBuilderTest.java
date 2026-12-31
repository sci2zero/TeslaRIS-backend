package rs.teslaris.project.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.util.ReflectionTestUtils;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.dto.funding.FundingDTO;
import rs.teslaris.core.dto.project.ProjectDTO;
import rs.teslaris.core.model.commontypes.AccessLevel;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.funding.FundingType;
import rs.teslaris.core.model.identifier.Identifier;
import rs.teslaris.core.util.persistence.IdentifierUtil;
import rs.teslaris.core.util.signposting.LinksetFormat;
import rs.teslaris.project.indexrepository.funding.FundingIndexRepository;
import rs.teslaris.project.model.funding.Funding;
import rs.teslaris.project.model.identifier.ProjectIdentifier;
import rs.teslaris.project.repository.funding.FundingRepository;
import rs.teslaris.project.repository.identifier.FundingIdentifierRepository;
import rs.teslaris.project.repository.identifier.ProjectIdentifierRepository;
import rs.teslaris.project.util.ProjectSignpostingBuilder;

public class ProjectSignpostingBuilderTest {

    private static final String GRANT_URL = "https://api.test/api/skg-if/grants/(TEST)grant-";

    private final ProjectIdentifierRepository projectIdentifierRepository =
        mock(ProjectIdentifierRepository.class);

    private final FundingIdentifierRepository fundingIdentifierRepository =
        mock(FundingIdentifierRepository.class);

    private final FundingRepository fundingRepository = mock(FundingRepository.class);

    private final ProjectSignpostingBuilder builder =
        new ProjectSignpostingBuilder(projectIdentifierRepository, fundingIdentifierRepository,
            fundingRepository, mock(FundingIndexRepository.class));

    private String originalPrefix;


    @BeforeEach
    public void setUp() {
        originalPrefix = IdentifierUtil.identifierPrefix;
        IdentifierUtil.identifierPrefix = "(TEST)";
        ReflectionTestUtils.setField(builder, "baseUrl", "https://api.test");
        ReflectionTestUtils.setField(builder, "frontendUrl", "https://app.test/");
        ReflectionTestUtils.setField(builder, "defaultLocale", "sr");
    }

    @AfterEach
    public void tearDown() {
        IdentifierUtil.identifierPrefix = originalPrefix;
    }

    @Test
    public void shouldCiteDoiAndRelateRaid() {
        var links = projectLinks(project("10.1234/abc", "10.5678/raid"));

        assertEquals(List.of("<https://doi.org/10.1234/abc>; rel=\"cite-as\""), citeAs(links));
        assertTrue(links.contains(
            "<https://raid.org/10.5678/raid>; rel=\"related\"; type=\"text/html\""));
    }

    @Test
    public void shouldCiteRaidWithoutDoi() {
        var links = projectLinks(project("", "10.5678/raid"));

        assertEquals(List.of("<https://raid.org/10.5678/raid>; rel=\"cite-as\""), citeAs(links));
        assertFalse(links.stream().anyMatch(link -> link.contains("rel=\"related\"")));
    }

    @Test
    public void shouldCiteLandingPageWithoutPersistentIdentifier() {
        assertEquals(List.of("<https://app.test/sr/project/1>; rel=\"cite-as\""),
            citeAs(projectLinks(project(null, null))));
        assertEquals(List.of("<https://app.test/sr/funding/2>; rel=\"cite-as\""),
            citeAs(fundingLinks(funding(Set.of(FundingType.GRANT), null))));
    }

    @Test
    public void shouldRelateOnlyResolvableIdentifiers() {
        when(projectIdentifierRepository.findIdentifiersForProjectAndIdentifierAccessLevel(1,
            AccessLevel.OPEN)).thenReturn(List.of(
            projectIdentifier("https://registry.test/{ID}", "77"),
            projectIdentifier(null, "88")));

        var links = projectLinks(project("10.1234/abc", null));

        assertTrue(links.contains(
            "<https://registry.test/77>; rel=\"related\"; type=\"text/html\""));
        assertFalse(links.stream().anyMatch(link -> link.contains("88")));
    }

    @Test
    public void shouldRelateProjectOnlyToPublicExportedGrants() {
        when(fundingRepository.findByProjectId(1)).thenReturn(List.of(
            fundingEntity(5, true, Set.of(FundingType.GRANT), null),
            fundingEntity(6, false, Set.of(FundingType.GRANT), null),
            fundingEntity(7, true, Set.of(FundingType.CALL), null),
            fundingEntity(8, true, Set.of(FundingType.CALL), LocalDate.of(2025, 1, 1))));

        var grants = projectLinks(project("10.1234/abc", null)).stream()
            .filter(link -> link.contains("/skg-if/")).toList();

        assertEquals(List.of(
            "<" + GRANT_URL + "5>; rel=\"related\"; type=\"application/json\"",
            "<" + GRANT_URL + "8>; rel=\"related\"; type=\"application/json\""), grants);
    }

    @Test
    public void shouldDescribeFundingWithGrant() {
        var links = fundingLinks(funding(Set.of(FundingType.GRANT), null));

        assertTrue(links.contains(
            "<" + GRANT_URL + "2>; rel=\"describedby\"; type=\"application/json\""));
        assertTrue(links.contains(
            "<" + GRANT_URL + "2?format=ttl>; rel=\"describedby\"; type=\"text/turtle\""));
    }

    @Test
    public void shouldNotLinkGrantOfUnawardedCall() {
        var links = fundingLinks(funding(Set.of(FundingType.CALL), null));

        assertFalse(links.stream().anyMatch(link -> link.contains("/skg-if/")));
    }

    @Test
    public void shouldNotLinkAgreements() {
        var agreement = new DocumentFileResponseDTO();
        agreement.setServerFilename("agreement.pdf");
        var funding = funding(Set.of(FundingType.GRANT), null);
        funding.setAgreements(List.of(agreement));

        assertFalse(fundingLinks(funding).stream().anyMatch(link -> link.contains("agreement")));
        assertFalse(
            builder.buildFundingLinkset(funding, LinksetFormat.JSON).contains("agreement"));
    }

    @Test
    public void shouldBuildLinksetWithAnchorsAndReverseLinks() {
        var linkset = builder.buildProjectLinkset(project("10.1234/abc", null),
            LinksetFormat.LINKSET);

        assertTrue(linkset.contains("<https://schema.org/AboutPage> ; rel=\"type\" ; " +
            "anchor=\"https://app.test/sr/project/1\""));
        assertTrue(linkset.contains("<https://app.test/sr/project/1> ; rel=\"describes\" ; " +
            "type=\"text/html\" ; anchor=\"https://api.test/api/project/1\""));
    }

    private List<String> projectLinks(ProjectDTO project) {
        return builder.buildProjectHeaders(project).get(HttpHeaders.LINK);
    }

    private List<String> fundingLinks(FundingDTO funding) {
        return builder.buildFundingHeaders(funding).get(HttpHeaders.LINK);
    }

    private List<String> citeAs(List<String> links) {
        return links.stream().filter(link -> link.contains("rel=\"cite-as\"")).toList();
    }

    private ProjectDTO project(String doi, String raid) {
        var project = new ProjectDTO();
        project.setId(1);
        project.setDoi(doi);
        project.setRaid(raid);
        return project;
    }

    private FundingDTO funding(Set<FundingType> types, LocalDate dateAwarded) {
        var funding = new FundingDTO();
        funding.setId(2);
        funding.setFundingTypes(types);
        funding.setDateAwarded(FlexibleDateDTO.of(dateAwarded));
        return funding;
    }

    private Funding fundingEntity(Integer id, boolean publicationCandidate,
                                  Set<FundingType> types, LocalDate dateAwarded) {
        var funding = new Funding();
        funding.setId(id);
        funding.setPublicationCandidate(publicationCandidate);
        funding.setFundingTypes(new HashSet<>(types));
        funding.setDateAwarded(FlexibleDate.of(dateAwarded));
        return funding;
    }

    private ProjectIdentifier projectIdentifier(String urlTemplate, String value) {
        var identifier = new Identifier();
        identifier.setCode("registry");
        identifier.setUrlTemplate(urlTemplate);

        var projectIdentifier = new ProjectIdentifier();
        projectIdentifier.setIdentifier(identifier);
        projectIdentifier.setValue(value);
        return projectIdentifier;
    }
}
