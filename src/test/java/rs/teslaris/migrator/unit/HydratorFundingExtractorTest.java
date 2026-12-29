package rs.teslaris.migrator.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.model.funding.FundingType;
import rs.teslaris.core.service.interfaces.commontypes.LanguageService;
import rs.teslaris.core.service.interfaces.commontypes.LanguageTagService;
import rs.teslaris.core.service.interfaces.commontypes.ResearchAreaService;
import rs.teslaris.migrator.converter.hydrator.HydratorConversionUtil;
import rs.teslaris.migrator.converter.hydrator.HydratorFundingExtractor;
import rs.teslaris.migrator.converter.hydrator.HydratorProjectConverter;
import rs.teslaris.migrator.model.hydrator.HydratorProjectModel;
import rs.teslaris.migrator.util.MigrationLog;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class HydratorFundingExtractorTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final String ID_TYPES = "https://w3id.org/cerif/vocab/IdentifierTypes#";

    @Mock
    private LanguageTagService languageTagService;

    @Mock
    private LanguageService languageService;

    @Mock
    private ResearchAreaService researchAreaService;

    @Mock
    private MigrationLog migrationLog;

    private HydratorFundingExtractor extractor;

    private static String funding(String id, String startDate) {
        return funding(id, startDate, "FundingProgramme");
    }

    private static String funding(String id, String startDate, String type) {
        return """
            {"fundedBy": {"orgUnit": {"id": "OU1", "name": {"language": "en", "value": "Test Agency"},
               "rorId": "https://ror.org/00example",
               "identifiers": [{"type": "%sRingGold", "value": "12345"}]}},
             "fundedAs": {"funding": {"id": "%s", "grantId": "GA-1",
               "type": {"value": "https://example.com/vocab#%s"},
               "name": {"language": "en", "value": "Test Programme 2020"},
               "amount": {"currency": "eur", "value": "1500.50"},
               "duration": {"startDate": "%s", "endDate": "2021-12-31"},
               "identifiers": [{"type": "%sDOI", "value": "10.1234/test"},
                               {"type": "%sProjectReference", "value": "TEST/0001/2020"},
                               {"type": "%sQREN", "value": "QREN-1"}]}}}
            """.formatted(ID_TYPES, id, type, startDate, ID_TYPES, ID_TYPES, ID_TYPES);
    }

    private static List<String> contents(List<MultilingualContentDTO> values) {
        return values.stream().map(MultilingualContentDTO::getContent).toList();
    }

    @BeforeEach
    void setUp() {
        var conversionUtil =
            new HydratorConversionUtil(languageTagService, languageService, researchAreaService);
        extractor = new HydratorFundingExtractor(conversionUtil,
            new HydratorProjectConverter(conversionUtil, migrationLog), migrationLog);
    }

    private HydratorProjectModel.ProjectDocument document(String funded) throws Exception {
        return MAPPER.readValue("""
            {"id": "doc-1", "record": {"metadata": {"project": {
              "projectId": "TEST001",
              "oaMandate": {"mandated": "True", "uri": "https://example.com/oa-policy"},
              "consortium": {
                "coordinator": [{"orgUnit": {"name": {"value": "Test Coordinator"}}}],
                "partner": [{"orgUnit": {"name": {"value": "Test Partner"},
                  "amount": {"currency": "EUR", "value": "1000"}}}]},
              "funded": %s}}}}
            """.formatted(funded), HydratorProjectModel.ProjectDocument.class);
    }

    @Test
    void shouldMapFunding() throws Exception {
        var record = document("[" + funding("F1", "2020-01-01") + "]");

        var result = extractor.extract(record);

        assertEquals(1, result.size());
        var item = result.getFirst();
        assertEquals("TEST001#funding#F1", item.sourceKey());
        assertNull(item.rejection());
        var dto = item.funding();
        assertEquals("Test Programme 2020", dto.getName().getFirst().getContent());
        assertEquals("10.1234/test", dto.getDoi());
        assertEquals(Set.of("TEST/0001/2020", "QREN-1"), dto.getInternalIdentifiers());
        assertEquals("GA-1", dto.getGrantAgreementId());
        assertEquals(1500.50, dto.getAmount().getAmount());
        assertEquals("EUR", dto.getAmount().getCurrencyCode());
        assertEquals(new FlexibleDateDTO(2020, 1, 1, null), dto.getDateFrom());
        assertEquals(new FlexibleDateDTO(2021, 12, 31, null), dto.getDateTo());
        assertEquals(Boolean.TRUE, dto.getOaMandated());
        assertEquals("https://example.com/oa-policy", dto.getOaMandateUrl());
        assertEquals(Set.of(FundingType.FUNDING_PROGRAM), dto.getFundingTypes());
        assertEquals(Set.of("F1"), dto.getOldIds());
        assertEquals("SCIPROJ", dto.getImportSource());
    }

    private HydratorProjectModel.ProjectDocument documentWithProgram(String program, String type,
                                                                     String funded)
        throws Exception {
        var identifiers = new ArrayList<String>();
        if (Objects.nonNull(program)) {
            identifiers.add("{\"type\": \"%sFundingProgram\", \"value\": \"%s\"}"
                .formatted(ID_TYPES, program));
        }
        if (Objects.nonNull(type)) {
            identifiers.add("{\"type\": \"%sFundingProgramType\", \"value\": \"%s\"}"
                .formatted(ID_TYPES, type));
        }

        return MAPPER.readValue("""
                {"id": "doc-1", "record": {"metadata": {"project": {
                  "projectId": "TEST001", "identifiers": [%s], "funded": [%s]}}}}
                """.formatted(String.join(",", identifiers), funded),
            HydratorProjectModel.ProjectDocument.class);
    }

    @Test
    void shouldSetProgramFromTypeAndCallWhenProgramDiffersFromName() throws Exception {
        var dto = extractor.extract(documentWithProgram(" Other Call ", "Test Type",
            funding("F1", "2020-01-01"))).getFirst().funding();

        assertEquals(List.of("Test Type"), contents(dto.getDisplayProgram()));
        assertEquals(List.of("Other Call"), contents(dto.getDisplayCall()));
    }

    @Test
    void shouldSkipCallWhenProgramRepeatsNameAndTypeExists() throws Exception {
        var dto = extractor.extract(documentWithProgram(" test  PROGRAMME 2020 ", "Test Type",
            funding("F1", "2020-01-01"))).getFirst().funding();

        assertEquals(List.of("Test Type"), contents(dto.getDisplayProgram()));
        assertTrue(dto.getDisplayCall().isEmpty());
    }

    @Test
    void shouldSetCallOnlyWhenTypeIsMissingAndProgramDiffersFromName() throws Exception {
        var dto = extractor.extract(documentWithProgram("Other Call", null,
            funding("F1", "2020-01-01"))).getFirst().funding();

        assertTrue(dto.getDisplayProgram().isEmpty());
        assertEquals(List.of("Other Call"), contents(dto.getDisplayCall()));
    }

    @Test
    void shouldSetProgramWhenTypeIsMissingAndProgramRepeatsName() throws Exception {
        var dto = extractor.extract(documentWithProgram("Test Programme 2020", null,
            funding("F1", "2020-01-01"))).getFirst().funding();

        assertEquals(List.of("Test Programme 2020"), contents(dto.getDisplayProgram()));
        assertTrue(dto.getDisplayCall().isEmpty());
    }

    @Test
    void shouldApplyProgramRulesToEveryFundingOfTheProject() throws Exception {
        var result = extractor.extract(documentWithProgram("Other Call", "Test Type",
            funding("F1", "2020-01-01") + "," + funding("F2", "2020-01-01")));

        assertEquals(2, result.size());
        result.forEach(item -> {
            assertEquals(List.of("Test Type"), contents(item.funding().getDisplayProgram()));
            assertEquals(List.of("Other Call"), contents(item.funding().getDisplayCall()));
        });
    }

    @Test
    void shouldLeaveProgramAndCallEmptyWhenProjectHasNone() throws Exception {
        var dto = extractor.extract(document("[" + funding("F1", "2020-01-01") + "]"))
            .getFirst().funding();

        assertTrue(dto.getDisplayProgram().isEmpty());
        assertTrue(dto.getDisplayCall().isEmpty());
    }

    @Test
    void shouldReportFurtherFundingPrograms() throws Exception {
        var record = MAPPER.readValue("""
                {"id": "doc-1", "record": {"metadata": {"project": {
                  "projectId": "TEST001",
                  "identifiers": [{"type": "%sFundingProgram", "value": "Test Programme"},
                                  {"type": "%sFundingProgram", "value": "Other Programme"}],
                  "funded": [%s]}}}}
                """.formatted(ID_TYPES, ID_TYPES, funding("F1", "2020-01-01")),
            HydratorProjectModel.ProjectDocument.class);

        var result = extractor.extract(record);

        assertEquals("Test Programme",
            result.getFirst().funding().getDisplayCall().getFirst().getContent());
        verify(migrationLog).valueDropped(anyString(), eq("PROJECT_FUNDING"), eq("TEST001"),
            eq("CW-002-MAP-000019"), eq("1 further funding program(s) not carried over"));
    }

    @Test
    void shouldPassFunderIdentifiersToResolver() throws Exception {
        var funder = extractor.extract(document("[" + funding("F1", "2020-01-01") + "]"))
            .getFirst().funder();

        assertEquals("Test Agency", funder.name());
        var identifiers = funder.otherIdentifiers().identifiers();
        assertEquals("12345", identifiers.get(0).identifier());
        assertEquals("RingGold", identifiers.get(0).type());
        assertEquals("ROR", identifiers.get(1).type());
    }

    @Test
    void shouldMapKnownFundingTypes() throws Exception {
        var result = extractor.extract(document("[" + funding("F1", "2020-01-01", "Contract") +
            "," + funding("F2", "2020-01-01", "Gift") + "," +
            funding("F3", "2020-01-01", "Call") + "," +
            funding("F4", "2020-01-01", "Grant") + "," +
            funding("F5", "2020-01-01", "Tender") + "," +
            funding("F6", "2020-01-01", "InternalFunding") + "," +
            funding("F7", "2020-01-01", "Award") + "]"));

        assertEquals(Set.of(FundingType.CONTRACT), result.get(0).funding().getFundingTypes());
        assertEquals(Set.of(FundingType.GIFT), result.get(1).funding().getFundingTypes());
        assertEquals(Set.of(FundingType.CALL), result.get(2).funding().getFundingTypes());
        assertEquals(Set.of(FundingType.GRANT), result.get(3).funding().getFundingTypes());
        assertEquals(Set.of(FundingType.TENDER), result.get(4).funding().getFundingTypes());
        assertEquals(Set.of(FundingType.INTERNAL_FUNDING),
            result.get(5).funding().getFundingTypes());
        assertEquals(Set.of(FundingType.AWARD), result.get(6).funding().getFundingTypes());
        verify(migrationLog, never()).valueDropped(anyString(), anyString(), anyString(),
            eq("CW-002-MAP-000002"), anyString());
    }

    @Test
    void shouldLogMissingTypeVocabulary() throws Exception {
        var result =
            extractor.extract(document("[" + funding("F1", "2020-01-01", "Unknown") + "]"));

        assertTrue(result.getFirst().funding().getFundingTypes().isEmpty());
        verify(migrationLog).valueDropped(anyString(), eq("PROJECT_FUNDING"),
            eq("TEST001#funding#F1"), eq("CW-002-MAP-000002"),
            eq("funding type 'Unknown' has no vocabulary"));
    }

    @Test
    void shouldMapFundingTypeFromIdSuffix() throws Exception {
        var expected = new LinkedHashMap<String, FundingType>();
        expected.put("100DFA", FundingType.GRANT);
        expected.put("100FAC", FundingType.GRANT);
        expected.put("100PRJ", FundingType.PROJECT);
        expected.put("100FP7", FundingType.PROJECT);
        expected.put("100H20", FundingType.PROJECT);
        expected.put("100B30", FundingType.PROJECT);
        expected.put("100EEC", FundingType.EMPLOYMENT);
        expected.put("100UID", FundingType.INSTITUTIONAL_FUNDING);
        expected.put("100COL", FundingType.INSTITUTIONAL_FUNDING);

        for (var entry : expected.entrySet()) {
            var result = extractor.extract(
                document("[" + funding(entry.getKey(), "2020-01-01") + "]"));

            assertEquals(Set.of(entry.getValue()), result.getFirst().funding().getFundingTypes(),
                entry.getKey());
        }
        verify(migrationLog, never()).valueDropped(anyString(), anyString(), anyString(),
            eq("CW-002-MAP-000002"), anyString());
    }

    @Test
    void shouldPreferIdSuffixOverSourceType() throws Exception {
        var result =
            extractor.extract(document("[" + funding("100EEC", "2020-01-01", "Contract") + "]"));

        assertEquals(Set.of(FundingType.EMPLOYMENT), result.getFirst().funding().getFundingTypes());
    }

    @Test
    void shouldLogUnknownIdSuffixAndUseSourceType() throws Exception {
        var result =
            extractor.extract(document("[" + funding("100XYZ", "2020-01-01", "Contract") + "]"));

        assertEquals(Set.of(FundingType.CONTRACT), result.getFirst().funding().getFundingTypes());
        verify(migrationLog).valueDropped(anyString(), eq("PROJECT_FUNDING"),
            eq("TEST001#funding#100XYZ"), eq("CW-002-MAP-000002"),
            eq("funding id suffix 'XYZ' has no funding type"));
    }

    @Test
    void shouldFallBackToProjectTitleWhenFundingHasNoName() throws Exception {
        var funded = funding("F1", "2020-01-01")
            .replace("\"name\": {\"language\": \"en\", \"value\": \"Test Programme 2020\"},", "");
        var record = MAPPER.readValue("""
            {"id": "doc-1", "record": {"metadata": {"project": {
              "projectId": "TEST001",
              "titles": [{"language": "en", "value": "Test Project"},
                         {"language": "pt", "value": "Projeto Teste"}],
              "funded": [%s]}}}}
            """.formatted(funded), HydratorProjectModel.ProjectDocument.class);

        var dto = extractor.extract(record).getFirst().funding();

        assertEquals(List.of("Test Project", "Projeto Teste"), contents(dto.getName()));
    }

    @Test
    void shouldMapEveryFundingOfProject() throws Exception {
        var result = extractor.extract(document(
            "[" + funding("F1", "2020-01-01") + "," + funding("F2", "2020-06-01") + "]"));

        assertEquals(2, result.size());
        assertEquals("F2", result.get(1).sourceId());
    }

    @Test
    void shouldRejectInvalidDate() throws Exception {
        var result = extractor.extract(document("[" + funding("F1", "2020-02-30") + "]"));

        assertEquals("invalid date '2020-02-30'", result.getFirst().rejection());
    }

    @Test
    void shouldCarryConsortiumAmountsToTheOnlyFunding() throws Exception {
        var result = extractor.extract(document("[" + funding("F1", "2020-01-01") + "]"));

        var amounts = result.getFirst().consortiumAmounts();
        assertEquals(1, amounts.size());
        assertEquals(2, amounts.getFirst().orderNumber());
        assertEquals("1000", amounts.getFirst().amount().value());
    }

    @Test
    void shouldNotCarryConsortiumAmountsWhenThereAreSeveralFundings() throws Exception {
        var result = extractor.extract(document(
            "[" + funding("F1", "2020-01-01") + "," + funding("F2", "2020-01-01") + "]"));

        assertEquals(2, result.size());
        assertTrue(result.stream().allMatch(dto -> dto.consortiumAmounts().isEmpty()));
    }
}
