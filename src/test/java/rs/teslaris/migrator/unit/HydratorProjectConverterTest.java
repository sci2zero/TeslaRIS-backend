package rs.teslaris.migrator.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.model.project.OrganisationUnitProjectContributionType;
import rs.teslaris.core.model.project.PersonProjectContributionType;
import rs.teslaris.core.model.project.ProjectStatus;
import rs.teslaris.core.service.interfaces.commontypes.LanguageService;
import rs.teslaris.core.service.interfaces.commontypes.LanguageTagService;
import rs.teslaris.core.service.interfaces.commontypes.ResearchAreaService;
import rs.teslaris.core.util.functional.Pair;
import rs.teslaris.migrator.converter.hydrator.HydratorConversionUtil;
import rs.teslaris.migrator.converter.hydrator.HydratorProjectConverter;
import rs.teslaris.migrator.model.hydrator.HydratorProjectModel;
import rs.teslaris.migrator.util.MigrationLog;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class HydratorProjectConverterTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String FULL_PROJECT = """
        {"projectId": "TEST001",
         "acronym": "TP",
         "titles": [{"language": "en", "value": "Test Project"},
                    {"language": "pt", "value": "Projeto de Teste"}],
         "abstracts": [{"language": "en", "value": "not applicable"}],
         "keywords": [{"language": "en", "value": "testing,quality"}],
         "identifiers": [
           {"type": "https://w3id.org/cerif/vocab/IdentifierTypes#ProjectReference",
            "value": "TEST/0001/2020"},
           {"type": "https://w3id.org/cerif/vocab/IdentifierTypes#QREN", "value": "QREN-1"},
           {"type": "https://w3id.org/cerif/vocab/IdentifierTypes#FundingProgram",
            "value": "Test Programme"},
           {"type": "https://w3id.org/cerif/vocab/IdentifierTypes#URL",
            "value": " https://example.com/project "}],
         "startDate": "2018-01-01", "endDate": "2020-12-31",
         "subjects": [{"language": "en", "value": "Natural sciences"},
                      {"language": "pt", "value": "Ciências naturais"}]}
        """;
    @Mock
    private LanguageTagService languageTagService;
    @Mock
    private LanguageService languageService;
    @Mock
    private ResearchAreaService researchAreaService;
    @Mock
    private MigrationLog migrationLog;
    private HydratorProjectConverter converter;

    @BeforeEach
    void setUp() {
        when(researchAreaService.getResearchAreaNames("EN")).thenReturn(List.of(
            new Pair<>(20, "natural sciences"),
            new Pair<>(21, "mechanical engineering")));

        converter = new HydratorProjectConverter(
            new HydratorConversionUtil(languageTagService, languageService, researchAreaService),
            migrationLog);
    }

    private HydratorProjectModel.ProjectDocument document(String project) throws Exception {
        return MAPPER.readValue("""
            {"id": "doc-1", "record": {"metadata": {"project": %s}}}
            """.formatted(project), HydratorProjectModel.ProjectDocument.class);
    }

    @Test
    void shouldMapFlatAttributes() throws Exception {
        var result = converter.toDTO(document(FULL_PROJECT));

        assertEquals("TEST001", result.sourceId());
        assertNull(result.rejection());
        var dto = result.project();
        assertEquals(2, dto.getName().size());
        assertEquals("Test Project", dto.getName().get(0).getContent());
        assertEquals(1, dto.getName().get(0).getPriority());
        assertEquals("PT", dto.getName().get(1).getLanguageTag());
        assertEquals(2, dto.getName().get(1).getPriority());
        assertEquals("TP", dto.getNameAbbreviation().getFirst().getContent());
        assertEquals("not applicable", dto.getDescription().getFirst().getContent());
        assertEquals("testing,quality", dto.getKeywords().getFirst().getContent());
        assertEquals(new FlexibleDateDTO(2018, 1, 1, null), dto.getDateFrom());
        assertEquals(new FlexibleDateDTO(2020, 12, 31, null), dto.getDateTo());
        assertEquals(Set.of(20), dto.getResearchAreasId());
        assertTrue(dto.getPersons().isEmpty());
        assertTrue(dto.getOrganisations().isEmpty());
        assertEquals(Set.of("TEST001"), dto.getOldIds());
        assertEquals("TEST/0001/2020", dto.getNationalId());
        assertEquals("SCIPROJ", dto.getImportSource());
    }

    @Test
    void shouldKeepProjectIdentifiersOnly() throws Exception {
        var dto = converter.toDTO(document(FULL_PROJECT)).project();

        assertEquals(Set.of("TEST/0001/2020", "QREN-1"), dto.getInternalIdentifiers());
    }

    @Test
    void shouldDropFundingProgramOnlyWithoutFundings() throws Exception {
        converter.toDTO(document(FULL_PROJECT));

        verify(migrationLog).valueDropped(anyString(), eq("PROJECT"), eq("TEST001"),
            eq("CW-002-MAP-000019"), eq("funding program not kept: project has no funding"));

        clearInvocations(migrationLog);
        converter.toDTO(document(FULL_PROJECT.replace("\"acronym\"",
            "\"funded\": [{\"fundedAs\": {\"funding\": {\"id\": \"F1\"}}}], \"acronym\"")));

        verify(migrationLog, never()).valueDropped(anyString(), eq("PROJECT"), eq("TEST001"),
            eq("CW-002-MAP-000019"), anyString());
    }

    @Test
    void shouldMapUrlIdentifierToUris() throws Exception {
        var dto = converter.toDTO(document(FULL_PROJECT)).project();

        assertEquals(Set.of("https://example.com/project"), dto.getUris());
        verify(migrationLog, never()).valueDropped(anyString(), eq("PROJECT"), eq("TEST001"),
            eq("CW-002-MAP-000019"), eq("identifier type 'URL' not mapped"));
    }

    @Test
    void shouldNotReportFundingProgramTypeAsUnmapped() throws Exception {
        var dto = converter.toDTO(document(FULL_PROJECT
                .replace("#FundingProgram\"", "#FundingProgramType\"")
                .replace("\"acronym\"",
                    "\"funded\": [{\"fundedAs\": {\"funding\": {\"id\": \"F1\"}}}], \"acronym\"")))
            .project();

        assertEquals(Set.of("TEST/0001/2020", "QREN-1"), dto.getInternalIdentifiers());
        verify(migrationLog, never()).valueDropped(anyString(), eq("PROJECT"), eq("TEST001"),
            eq("CW-002-MAP-000019"), eq("identifier type 'FundingProgramType' not mapped"));
    }

    @Test
    void shouldLeaveProjectTypesEmpty() throws Exception {
        var dto = converter.toDTO(document(FULL_PROJECT)).project();

        assertNull(dto.getCollaborationType());
        assertNull(dto.getResearchType());
        verify(migrationLog, never()).valueDropped(anyString(), eq("PROJECT"), eq("TEST001"),
            eq("CW-002-MAP-000016/000035"), anyString());
    }

    @Test
    void shouldConcludeProjectThatHasEnded() throws Exception {
        var dto = converter.toDTO(document(FULL_PROJECT)).project();

        assertEquals(ProjectStatus.CONCLUDED, dto.getStatus());
    }

    @Test
    void shouldTreatFutureEndAsOngoing() throws Exception {
        var dto = converter.toDTO(document("""
                {"projectId": "TEST002", "titles": [{"language": "en", "value": "Test"}],
                 "startDate": "%s", "endDate": "%s"}
                """.formatted(LocalDate.now().minusYears(1), LocalDate.now().plusYears(1))))
            .project();

        assertEquals(ProjectStatus.ONGOING, dto.getStatus());
    }

    @Test
    void shouldTreatFutureStartAsSubmitted() throws Exception {
        var dto = converter.toDTO(document("""
                {"projectId": "TEST002", "titles": [{"language": "en", "value": "Test"}],
                 "startDate": "%s", "endDate": "%s"}
                """.formatted(LocalDate.now().plusMonths(1), LocalDate.now().plusYears(2))))
            .project();

        assertEquals(ProjectStatus.SUBMITTED, dto.getStatus());
    }

    @Test
    void shouldTreatProjectWithoutDatesAsOngoing() throws Exception {
        var dto = converter.toDTO(document("""
            {"projectId": "TEST002", "titles": [{"language": "en", "value": "Test"}]}
            """)).project();

        assertEquals(ProjectStatus.ONGOING, dto.getStatus());
    }

    @Test
    void shouldSkipBlankAcronym() throws Exception {
        var dto = converter.toDTO(document("""
            {"projectId": "TEST003", "acronym": " ",
             "titles": [{"language": "en", "value": "Test"}]}
            """)).project();

        assertTrue(dto.getNameAbbreviation().isEmpty());
    }

    @Test
    void shouldRejectInvalidDate() throws Exception {
        var result = converter.toDTO(document("""
            {"projectId": "TEST004", "titles": [{"language": "en", "value": "Test"}],
             "startDate": "2020-02-30"}
            """));

        assertEquals("invalid date '2020-02-30'", result.rejection());
    }

    @Test
    void shouldSkipRecordWithoutProjectId() throws Exception {
        assertNull(converter.toDTO(document("{\"titles\": []}")));
    }

    @Test
    void shouldSplitSubjectLevelsOnSlash() throws Exception {
        var dto = converter.toDTO(document("""
            {"projectId": "TEST005", "titles": [{"language": "en", "value": "Test"}],
             "subjects": [{"language": "en",
                           "value": "Engineering and technology/Mechanical engineering"}]}
            """)).project();

        assertEquals(Set.of(21), dto.getResearchAreasId());
    }

    @Test
    void shouldOrderConsortiumByRole() throws Exception {
        var result = converter.toDTO(document("""
            {"projectId": "TEST006", "titles": [{"language": "en", "value": "Test"}],
             "consortium": {
               "partner": [{"orgUnit": {"name": {"value": "Test Partner"},
                 "amount": {"currency": "EUR", "value": "10"}}}],
               "coordinator": [{"orgUnit": {"name": {"value": "Test Coordinator"},
                 "identifiers": [{"type": "https://w3id.org/cerif/vocab/IdentifierTypes#RingGold",
                                  "value": "12345"}]}}],
               "contractor": [{"orgUnit": {"name": {"value": "Test Contractor"}}}]}}
            """));

        var consortium = result.consortium();
        assertEquals(3, consortium.size());
        assertEquals(OrganisationUnitProjectContributionType.COORDINATOR, consortium.get(0).type());
        assertEquals(1, consortium.get(0).orderNumber());
        assertEquals("RingGold",
            consortium.get(0).institution().otherIdentifiers().identifiers().getFirst().type());
        assertEquals(OrganisationUnitProjectContributionType.CONTRACTOR, consortium.get(1).type());
        assertEquals(OrganisationUnitProjectContributionType.PARTNER, consortium.get(2).type());
        assertEquals(3, consortium.get(2).orderNumber());
        assertNull(consortium.get(0).amount());
        assertEquals("10", consortium.get(2).amount().value());
    }

    @Test
    void shouldLeaveConsortiumAmountsToTheOnlyFunding() throws Exception {
        var result = converter.toDTO(document("""
            {"projectId": "TEST008", "titles": [{"language": "en", "value": "Test"}],
             "funded": [{"fundedAs": {"funding": {"id": "F1"}}}],
             "consortium": {
               "partner": [{"orgUnit": {"name": {"value": "Test Partner"},
                 "amount": {"currency": "EUR", "value": "10"}}}]}}
            """));

        assertNull(result.consortium().getFirst().amount());
    }

    @Test
    void shouldMakeOnlyFirstPrincipalInvestigatorPrincipal() throws Exception {
        var result = converter.toDTO(document("""
            {"projectId": "TEST009", "titles": [{"language": "en", "value": "Test"}],
             "team": {"principalInvestigator": [
               {"person": {"personName": "John Doe"}},
               {"person": {"personName": "Jane Smith"}},
               {"person": {"personName": "Mark Brown"}}]}}
            """));

        var team = result.team();
        assertEquals(3, team.size());
        assertEquals(PersonProjectContributionType.PRINCIPLE_INVESTIGATOR, team.get(0).type());
        assertEquals("John Doe", team.get(0).name());
        assertEquals(PersonProjectContributionType.CO_PRINCIPLE_INVESTIGATOR, team.get(1).type());
        assertEquals("Jane Smith", team.get(1).name());
        assertEquals(PersonProjectContributionType.CO_PRINCIPLE_INVESTIGATOR, team.get(2).type());
        assertEquals(3, team.get(2).orderNumber());
    }

    @Test
    void shouldReadTeamInRoleOrderWithIdentifiers() throws Exception {
        var result = converter.toDTO(document("""
            {"projectId": "TEST007", "titles": [{"language": "en", "value": "Test"}],
             "team": {
               "members": [
                 {"person": {"personName": "Jane Smith",
                   "identifier": [{"item": {"orcid": "https://orcid.org/0000-0002-1825-0097"}}]}},
                 {"person": {}}],
               "principalInvestigator": [{"person": {"personName": "John Doe",
                 "identifier": [{"type": "https://www.wikidata.org/wiki/Q122584897",
                                 "value": "AAAA-BBBB-CCCC"}]}}],
               "contact": {"person": {"personName": "John Doe",
                 "orcid": "https://orcid.org/0000-0002-1825-009x"}}}}
            """));

        var team = result.team();
        assertEquals(3, team.size());
        assertEquals(PersonProjectContributionType.PRINCIPLE_INVESTIGATOR, team.get(0).type());
        assertEquals("AAAA-BBBB-CCCC", team.get(0).cienciaId());
        assertEquals(PersonProjectContributionType.CONTACT, team.get(1).type());
        assertEquals("0000-0002-1825-009X", team.get(1).orcid());
        assertEquals(PersonProjectContributionType.TEAM_MEMBER, team.get(2).type());
        assertEquals("Jane Smith", team.get(2).name());
        assertEquals("0000-0002-1825-0097", team.get(2).orcid());
        assertEquals(3, team.get(2).orderNumber());
        verify(migrationLog).valueDropped(anyString(), eq("PROJECT"), eq("TEST007"),
            eq("CW-002-MAP-000028"), eq("TEAM_MEMBER without name and identifier"));
    }
}
