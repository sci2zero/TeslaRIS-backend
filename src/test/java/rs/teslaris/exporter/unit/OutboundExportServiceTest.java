package rs.teslaris.exporter.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.bson.Document;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.test.util.ReflectionTestUtils;
import rs.teslaris.core.model.document.JournalPublicationType;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.oaipmh.common.OAIPMHResponse;
import rs.teslaris.core.model.oaipmh.dspaceinternal.Dim;
import rs.teslaris.core.model.oaipmh.dspaceinternal.DimField;
import rs.teslaris.core.model.oaipmh.dublincore.DC;
import rs.teslaris.core.model.oaipmh.dublincore.DCType;
import rs.teslaris.core.model.oaipmh.etdms.ETDMSThesis;
import rs.teslaris.core.model.oaipmh.etdms.ThesisType;
import rs.teslaris.core.repository.institution.OrganisationUnitsRelationRepository;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.util.exceptionhandling.exception.LoadingException;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.exporter.model.common.ExportContribution;
import rs.teslaris.exporter.model.common.ExportDocument;
import rs.teslaris.exporter.model.common.ExportPerson;
import rs.teslaris.exporter.model.common.ExportPublicationType;
import rs.teslaris.exporter.model.converter.ExportConverterBase;
import rs.teslaris.exporter.service.impl.OutboundExportServiceImpl;
import rs.teslaris.exporter.util.ExportDataFormat;
import rs.teslaris.exporter.util.ExportHandlersConfigurationLoader;

@SpringBootTest
public class OutboundExportServiceTest {

    @Mock
    private MongoTemplate mongoTemplate;

    @Mock
    private OrganisationUnitService organisationUnitService;

    @Mock
    private OrganisationUnitsRelationRepository organisationUnitsRelationRepository;

    @InjectMocks
    private OutboundExportServiceImpl outboundExportService;


    @BeforeAll
    public static void setup() {
        var handler =
            new ExportHandlersConfigurationLoader.Handler("handler", "1",
                "name", "description", "en",
                true, null, null,
                List.of(new ExportHandlersConfigurationLoader.Set("openaire_cris_publications",
                    "OpenAIRE_CRIS_publications", "Publications", "ExportDocument",
                    "PROCEEDINGS,PROCEEDINGS_PUBLICATION,MONOGRAPH,MONOGRAPH_PUBLICATION,JOURNAL,JOURNAL_PUBLICATION,THESIS",
                    null, null, null, true, false, true)), List.of("oai_cerif_openaire", "dim"),
                null, false,
                null, Map.of());

        var filterHandler =
            new ExportHandlersConfigurationLoader.Handler("filterHandler", "1",
                "name", "description", "en",
                true, null, null,
                List.of(new ExportHandlersConfigurationLoader.Set("theses", "theses", "Theses",
                    "ExportDocument", "THESIS", "thesis_type:PHD", null,
                    "open_access=bool:true;is_archived?=bool:true", true, false, false)),
                List.of("oai_cerif_openaire", "dim"), null, false, null, Map.of());

        var suffixHandler =
            new ExportHandlersConfigurationLoader.Handler("suffixHandler", "1",
                "name", "description", "en",
                true, null, null,
                List.of(new ExportHandlersConfigurationLoader.Set("openaire_cris_publications",
                    "OpenAIRE_CRIS_publications", "Publications", "ExportDocument",
                    "JOURNAL,THESIS", null, null, null, true, false, true)),
                List.of("oai_cerif_openaire", "dim"), Map.of("JOURNAL", "ps"), false, null,
                Map.of());

        var mocked = mockStatic(ExportHandlersConfigurationLoader.class);
        mocked.when(() -> ExportHandlersConfigurationLoader.getHandlerByIdentifier("handler"))
            .thenReturn(
                Optional.of(handler));
        mocked.when(() -> ExportHandlersConfigurationLoader.getHandlerByIdentifier("filterHandler"))
            .thenReturn(Optional.of(filterHandler));
        mocked.when(() -> ExportHandlersConfigurationLoader.getHandlerByIdentifier("suffixHandler"))
            .thenReturn(Optional.of(suffixHandler));
    }

    private static void collectValues(Object node, String key, List<Object> values) {
        if (node instanceof Document document) {
            if (document.containsKey(key)) {
                values.add(document.get(key));
            }

            document.values().forEach(child -> collectValues(child, key, values));
        } else if (node instanceof List<?> nodes) {
            nodes.forEach(child -> collectValues(child, key, values));
        }
    }

    private static List<Object> valuesOf(Document query, String key) {
        var values = new ArrayList<>();
        collectValues(query, key, values);

        return values;
    }

    private static boolean acceptsAMissingField(Document query, String key) {
        return valuesOf(query, key).stream().anyMatch(value -> value instanceof Document condition
            && Boolean.FALSE.equals(condition.get("$exists")));
    }

    private Document queryOfListRecords(String handlerName, String set) {
        var document = new ExportDocument();
        document.setDatabaseId(1);
        document.setLastUpdated(new Date());
        document.setType(ExportPublicationType.THESIS);

        when(mongoTemplate.find(any(Query.class), eq(ExportDocument.class)))
            .thenReturn(List.of(document));
        when(mongoTemplate.count(any(Query.class), eq(ExportDocument.class))).thenReturn(1L);
        when(organisationUnitService.findOne(any())).thenReturn(new OrganisationUnit());

        outboundExportService.listRequestedRecords(handlerName, "dim", "2023-01-01",
            "2023-12-31", set, new OAIPMHResponse(), 0, true);

        var captor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).count(captor.capture(), eq(ExportDocument.class));

        return captor.getValue().getQueryObject();
    }

    @Test
    void shouldLetATombstoneOfTheSetPassEveryContentFilter() {
        // When
        var query = queryOfListRecords("filterHandler", "theses");

        // Then
        assertTrue(valuesOf(query, "deleted").contains(true));
        assertFalse(valuesOf(query, "type").isEmpty());
        assertFalse(valuesOf(query, "related_institution_ids").isEmpty());
    }

    @Test
    void shouldAcceptAMissingFieldOnlyForAnOptionalAdditionalFilter() {
        // When
        var query = queryOfListRecords("filterHandler", "theses");

        // Then
        assertTrue(valuesOf(query, "open_access").contains(true));
        assertFalse(acceptsAMissingField(query, "open_access"));

        assertTrue(valuesOf(query, "is_archived").contains(true));
        assertTrue(acceptsAMissingField(query, "is_archived"));

        assertTrue(acceptsAMissingField(query, "thesis_type"));
    }

    @Test
    void shouldLetATombstonePassTheInstitutionFilterOfASingleRecord() {
        // Given
        var tombstone = new ExportDocument();
        tombstone.setDatabaseId(11);
        tombstone.setLastUpdated(new Date());
        tombstone.setType(ExportPublicationType.THESIS);
        tombstone.setDeleted(true);

        when(mongoTemplate.findOne(any(Query.class), eq(ExportDocument.class)))
            .thenReturn(tombstone);

        var response = new OAIPMHResponse();

        // When
        var result = outboundExportService.listRequestedRecord("handler", "dim",
            "oai:CRIS.UNS:Publications/(TESLARIS)11", response);

        // Then
        assertNotNull(result);
        assertNull(response.getError());
        assertEquals("deleted", result.getRecord().getHeader().getStatus());

        var captor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).findOne(captor.capture(), eq(ExportDocument.class));
        var query = captor.getValue().getQueryObject();

        assertTrue(valuesOf(query, "deleted").contains(true));
        assertFalse(valuesOf(query, "related_institution_ids").isEmpty());
    }

    @Test
    void shouldApplyCustomMappingsToEtdmsThesis() {
        // Given
        var thesisType = new ThesisType();
        thesisType.getType().add(new DCType("THESIS", null, "PHD"));
        var thesis = new ETDMSThesis(thesisType);

        var handler = new ExportHandlersConfigurationLoader.Handler("etdmsHandler", "1",
            "name", "description", "en",
            true, null, null,
            List.of(new ExportHandlersConfigurationLoader.Set("theses", "theses", "Theses",
                "ExportDocument", "THESIS", null, null, null, true, false, false)),
            List.of("oai_etdms"), null, false, null,
            Map.of("THESIS", "(DEFAULT)Thesis§etdms"));
        when(organisationUnitService.findOne(any())).thenReturn(new OrganisationUnit());

        // When
        ExportConverterBase.applyCustomMappings(thesis, ExportDataFormat.ETD_MS,
            organisationUnitService, handler);

        // Then
        assertEquals(1, thesis.getThesisType().getType().size());
        assertEquals("Thesis", thesis.getThesisType().getType().getFirst().getValue());
        assertEquals("etdms", thesis.getThesisType().getType().getFirst().getScheme());
    }

    @Test
    void shouldKeepTypeFilterOfAnIdentifierThatCarriesASuffix() {
        // Given
        var journal = new ExportDocument();
        journal.setDatabaseId(5);
        journal.setLastUpdated(new Date());
        journal.setType(ExportPublicationType.JOURNAL);

        when(mongoTemplate.findOne(any(Query.class), eq(ExportDocument.class)))
            .thenReturn(journal);

        // When
        outboundExportService.listRequestedRecord("suffixHandler", "dim",
            "oai:CRIS.UNS:Publications/(TESLARIS)5_ps", new OAIPMHResponse());

        // Then
        var captor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).findOne(captor.capture(), eq(ExportDocument.class));
        var query = captor.getValue().getQueryObject();

        assertTrue(valuesOf(query, "type").toString().contains("JOURNAL"));
        assertFalse(valuesOf(query, "type").toString().contains("THESIS"));
        assertTrue(valuesOf(query, "database_id").contains(5));
    }

    @Test
    void shouldRestrictASingleRecordToTheTypesAndFiltersOfItsSet() {
        // Given
        var thesis = new ExportDocument();
        thesis.setDatabaseId(51336);
        thesis.setLastUpdated(new Date());
        thesis.setType(ExportPublicationType.THESIS);

        when(mongoTemplate.findOne(any(Query.class), eq(ExportDocument.class)))
            .thenReturn(thesis);
        when(organisationUnitService.findOne(any())).thenReturn(new OrganisationUnit());

        // When
        outboundExportService.listRequestedRecord("filterHandler", "dim",
            "oai:CRIS.UNS:Theses/(TESLARIS)51336", new OAIPMHResponse());

        // Then
        var captor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).findOne(captor.capture(), eq(ExportDocument.class));
        var query = captor.getValue().getQueryObject();

        assertTrue(valuesOf(query, "type").toString().contains("THESIS"));
        assertFalse(valuesOf(query, "type").toString().contains("JOURNAL"));
        assertTrue(valuesOf(query, "open_access").contains(true));
        assertTrue(acceptsAMissingField(query, "is_archived"));
        assertTrue(acceptsAMissingField(query, "thesis_type"));
        assertTrue(valuesOf(query, "deleted").contains(true));
    }

    @Test
    void shouldReadTheSuffixOnlyAfterTheIdOfAnIdentifier() {
        // Given
        var journal = new ExportDocument();
        journal.setDatabaseId(5);
        journal.setLastUpdated(new Date());
        journal.setType(ExportPublicationType.JOURNAL);

        when(mongoTemplate.findOne(any(Query.class), eq(ExportDocument.class)))
            .thenReturn(journal);

        // When
        outboundExportService.listRequestedRecord("suffixHandler", "dim",
            "oai:CRIS_UNS:Publications/(CRIS_UNS)5_ps", new OAIPMHResponse());
        outboundExportService.listRequestedRecord("suffixHandler", "dim",
            "oai:CRIS_UNS:Publications/(CRIS_UNS)5", new OAIPMHResponse());

        // Then
        var captor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate, times(2)).findOne(captor.capture(), eq(ExportDocument.class));
        var suffixed = captor.getAllValues().get(0).getQueryObject();
        var plain = captor.getAllValues().get(1).getQueryObject();

        assertTrue(valuesOf(suffixed, "database_id").contains(5));
        assertTrue(valuesOf(suffixed, "type").toString().contains("JOURNAL"));
        assertFalse(valuesOf(suffixed, "type").toString().contains("THESIS"));

        assertTrue(valuesOf(plain, "database_id").contains(5));
        assertTrue(valuesOf(plain, "type").toString().contains("THESIS"));
        assertFalse(valuesOf(plain, "type").toString().contains("JOURNAL"));
    }

    @Test
    void shouldLeaveSuffixedTypesOutOfAnIdentifierWithoutSuffix() {
        // Given
        var thesis = new ExportDocument();
        thesis.setDatabaseId(5);
        thesis.setLastUpdated(new Date());
        thesis.setType(ExportPublicationType.THESIS);

        when(mongoTemplate.findOne(any(Query.class), eq(ExportDocument.class)))
            .thenReturn(thesis);
        when(organisationUnitService.findOne(any())).thenReturn(new OrganisationUnit());

        // When
        outboundExportService.listRequestedRecord("suffixHandler", "dim",
            "oai:CRIS.UNS:Publications/(TESLARIS)5", new OAIPMHResponse());

        // Then
        var captor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).findOne(captor.capture(), eq(ExportDocument.class));
        var query = captor.getValue().getQueryObject();

        assertTrue(valuesOf(query, "type").toString().contains("THESIS"));
        assertFalse(valuesOf(query, "type").toString().contains("JOURNAL"));
    }

    @Test
    void shouldDropMissingComponentsFromTheHandlerFormatForAPartialDate() {
        // Given
        var handler = new ExportHandlersConfigurationLoader.Handler("datedHandler", "1",
            "name", "description", "sr",
            true, "dd.MM.yyyy.", null, List.of(), List.of("oai_dc", "dim"), null, false, null,
            Map.of("PROCEEDINGS_PUBLICATION", "(DEFAULT)Conference Paper@en"));

        var dc = new DC();
        dc.getType().add(new DCType("PROCEEDINGS_PUBLICATION", null, null));
        dc.getDate().addAll(List.of("2022", "2022-11", "2022-11-05"));

        var dim = new Dim();
        dim.getFields().add(
            new DimField("dc", "type", null, null, null, null, "PROCEEDINGS_PUBLICATION"));
        dim.getFields().add(new DimField("dc", "date", "issued", null, null, null, "2022-11"));
        dim.getFields().add(
            new DimField("dc", "date", "available", null, null, null, "2022-11-05"));

        // When
        ExportConverterBase.applyCustomMappings(dc, ExportDataFormat.DUBLIN_CORE,
            organisationUnitService, handler);
        ExportConverterBase.applyCustomMappings(dim, ExportDataFormat.DSPACE_INTERNAL_MODEL,
            organisationUnitService, handler);

        // Then
        assertEquals(List.of("2022.", "11.2022.", "05.11.2022."), dc.getDate());
        assertEquals(List.of("11.2022.", "05.11.2022."), dim.getFields().stream()
            .filter(field -> field.getElement().equals("date"))
            .map(DimField::getValue).toList());
    }

    @ParameterizedTest
    @CsvSource(value = {
        "dd.MM.yyyy.|2022.|11.2022.",
        "yyyy-MM-dd|2022|2022-11",
        "MM/dd/yyyy|2022|11/2022",
        "d. M. yyyy|2022|11. 2022"
    }, delimiter = '|')
    void shouldRenderPartialDatesInEveryHandlerFormat(String dateFormat, String year,
                                                      String yearMonth) {
        // Given
        var handler = new ExportHandlersConfigurationLoader.Handler("datedHandler", "1",
            "name", "description", "sr",
            true, dateFormat, null, List.of(), List.of("oai_dc"), null, false, null,
            Map.of("PROCEEDINGS_PUBLICATION", "(DEFAULT)Conference Paper@en"));

        var dc = new DC();
        dc.getType().add(new DCType("PROCEEDINGS_PUBLICATION", null, null));
        dc.getDate().addAll(List.of("2022", "2022-11"));

        // When
        ExportConverterBase.applyCustomMappings(dc, ExportDataFormat.DUBLIN_CORE,
            organisationUnitService, handler);

        // Then
        assertEquals(List.of(year, yearMonth), dc.getDate());
    }

    @Test
    void shouldForceRightsOfEtdmsThesis() {
        // Given
        var thesisType = new ThesisType();
        thesisType.getRights().add("info:eu-repo/semantics/metadataOnlyAccess");
        var thesis = new ETDMSThesis(thesisType);

        // When
        ExportConverterBase.performExceptionalHandlingWhereAbsolutelyNecessary(thesis,
            ExportDataFormat.ETD_MS, ExportDocument.class, null);

        // Then
        assertEquals(List.of("info:eu-repo/semantics/openAccess",
                "http://creativecommons.org/licenses/by-sa/2.0/uk/"),
            thesis.getThesisType().getRights());
    }

    @Test
    void shouldConvertRecordThatEmbedsPersonWithoutName() {
        // Given
        var namelessPerson = new ExportPerson();
        namelessPerson.setDatabaseId(2);
        namelessPerson.setDeleted(true);
        var contribution = new ExportContribution();
        contribution.setDisplayName("Doe, John");
        contribution.setPerson(namelessPerson);

        var document = new ExportDocument();
        document.setDatabaseId(1);
        document.setLastUpdated(new Date());
        document.setType(ExportPublicationType.JOURNAL_PUBLICATION);
        document.setJournalPublicationType(JournalPublicationType.RESEARCH_ARTICLE);
        document.getAuthors().add(contribution);

        when(mongoTemplate.find(any(Query.class), eq(ExportDocument.class)))
            .thenReturn(List.of(document));
        when(mongoTemplate.count(any(Query.class), eq(ExportDocument.class))).thenReturn(1L);

        var response = new OAIPMHResponse();

        // When
        var result = outboundExportService.listRequestedRecords("handler", "oai_cerif_openaire",
            "2023-01-01", "2023-12-31", "openaire_cris_publications", response, 0, false);

        // Then
        assertNotNull(result);
        assertNull(response.getError());
        assertEquals(1, result.getRecords().size());
        assertNotNull(result.getRecords().getFirst().getMetadata());
    }

    @Test
    void shouldSkipRecordThatDoesNotConvertAndKeepTheRest() {
        // Given
        var convertible = new ExportDocument();
        convertible.setDatabaseId(1);
        convertible.setLastUpdated(new Date());
        convertible.setType(ExportPublicationType.JOURNAL_PUBLICATION);
        convertible.setJournalPublicationType(JournalPublicationType.RESEARCH_ARTICLE);

        var broken = new ExportDocument();
        broken.setDatabaseId(2);
        broken.setLastUpdated(new Date());
        broken.setType(ExportPublicationType.THESIS);
        broken.setThesisType(rs.teslaris.core.model.document.ThesisType.PHD);

        when(mongoTemplate.find(any(Query.class), eq(ExportDocument.class)))
            .thenReturn(List.of(convertible, broken));
        when(mongoTemplate.count(any(Query.class), eq(ExportDocument.class))).thenReturn(2L);
        when(organisationUnitService.findOne(any())).thenThrow(
            new NotFoundException("No organisation unit."));

        var response = new OAIPMHResponse();

        // When
        var result = outboundExportService.listRequestedRecords("handler", "dim",
            "2023-01-01", "2023-12-31", "openaire_cris_publications", response, 0, false);

        // Then
        assertNotNull(result);
        assertNull(response.getError());
        assertEquals(1, result.getRecords().size());
        assertNotNull(result.getRecords().getFirst().getMetadata());
    }

    @BeforeEach
    public void setUp() {
        ReflectionTestUtils.setField(ExportConverterBase.class, "repositoryName", "CRIS UNS");
        ReflectionTestUtils.setField(ExportConverterBase.class, "baseFrontendUrl",
            "test://test.test");
        ReflectionTestUtils.setField(ExportConverterBase.class, "clientLanguages",
            new ArrayList<>());
        ReflectionTestUtils.setField(outboundExportService, "baseUrl", "test://test.test");
        ReflectionTestUtils.setField(outboundExportService, "repositoryName", "CRIS UNS");
        ReflectionTestUtils.setField(outboundExportService, "adminEmail", "admin@test.com");
    }

    @Test
    void shouldListRequestedRecordsWhenPresentedWithValidRequest() {
        // Given
        var document = new ExportDocument();
        document.setOpenAccess(true);
        document.setLastUpdated(new Date());
        document.setType(ExportPublicationType.JOURNAL_PUBLICATION);
        document.setJournalPublicationType(JournalPublicationType.RESEARCH_ARTICLE);
        when(mongoTemplate.find(any(Query.class), eq(ExportDocument.class)))
            .thenReturn(List.of(document));
        when(mongoTemplate.count(any(Query.class), eq(ExportDocument.class))).thenReturn(1L);
        when(organisationUnitService.findOne(any())).thenReturn(new OrganisationUnit());

        // When
        var result = outboundExportService.listRequestedRecords("handler", "dim",
            "2023-01-01", "2023-12-31", "openaire_cris_publications", new OAIPMHResponse(), 0,
            false);

        // Then
        assertNotNull(result);
        assertFalse(result.getRecords().isEmpty());
    }

    @Test
    void shouldReturnFormatErrorListRequestedRecordsWhenInvalidMetadataPrefix() {
        // Given
        var response = new OAIPMHResponse();

        // When
        var result = outboundExportService.listRequestedRecords("handler", "INVALID_PREFIX",
            "2023-01-01", "2023-12-31", "openaire_cris_publications", response, 0, false);

        // Then
        assertNull(result);
        assertEquals("cannotDisseminateFormat", response.getError().getCode());
    }

    @Test
    void shouldListRequestedRecordWhenPresentedWithValidRequest() {
        // Given
        var document = new ExportDocument();
        document.setOpenAccess(true);
        document.setLastUpdated(new Date());
        document.setType(ExportPublicationType.JOURNAL_PUBLICATION);
        document.setJournalPublicationType(JournalPublicationType.REVIEW_ARTICLE);
        when(mongoTemplate.findOne(any(Query.class), eq(ExportDocument.class)))
            .thenReturn(document);
        when(organisationUnitService.findOne(any())).thenReturn(new OrganisationUnit());

        var response = new OAIPMHResponse();

        // When
        var result = outboundExportService.listRequestedRecord("handler", "dim",
            "oai:repo:(Teslaris)123", response);

        // Then
        assertNotNull(result);
        assertNotNull(result.getRecord());
    }

    @Test
    void shouldReturnNotFoundErrorWhenRecordNotFound() {
        // Given
        when(mongoTemplate.findOne(any(Query.class), eq(ExportDocument.class)))
            .thenReturn(null);

        var response = new OAIPMHResponse();

        // When
        var result = outboundExportService.listRequestedRecord("handler", "oai_cerif_openaire",
            "oai:repo:(TESLARIS)123", response);

        // Then
        assertNull(result);
        assertEquals("idDoesNotExist", response.getError().getCode());
    }

    @Test
    void shouldIdentifyHandler() {
        // Given
        var earliestDocument = new ExportDocument();
        var earliestDate = new Date();
        earliestDocument.setLastUpdated(earliestDate);
        when(mongoTemplate.findOne(any(Query.class), eq(ExportDocument.class))).thenReturn(
            earliestDocument);

        // When
        var result = outboundExportService.identifyHandler("handler");

        // Then
        assertNotNull(result);
        assertEquals("test://test.test/api/export/handler", result.getBaseURL());
        assertEquals("CRIS UNS", result.getRepositoryName());
        assertEquals("2.0", result.getProtocolVersion());
        assertEquals("admin@test.com", result.getAdminEmail());
        assertEquals(
            earliestDate.toInstant().atZone(ZoneId.systemDefault()).toLocalDate().toString(),
            result.getEarliestDatestamp());
        assertEquals("persistent", result.getDeletedRecord());
        assertEquals("YYYY-MM-DD", result.getGranularity());
        assertEquals(3, result.getDescription().size());
        verify(mongoTemplate).findOne(any(Query.class), eq(ExportDocument.class));
    }

    @Test
    void shouldThrowLoadingExceptionWhenIdentifyingNonExistingHandler() {
        // When
        assertThrows(LoadingException.class,
            () -> outboundExportService.identifyHandler("invalidHandlerId"));

        // Then (LoadingException should be thrown)
    }

    @Test
    void testListMetadataFormatsForHandler() {
        // When
        var result = outboundExportService.listMetadataFormatsForHandler("handler");

        // Then
        assertNotNull(result);
        assertEquals(2, result.getMetadataFormat().size());
        assertEquals("oai_cerif_openaire",
            result.getMetadataFormat().getFirst().getMetadataPrefix());
        assertEquals("dim", result.getMetadataFormat().get(1).getMetadataPrefix());
    }

    @Test
    void testListMetadataFormatsForHandlerThrowsException() {
        // When
        assertThrows(LoadingException.class,
            () -> outboundExportService.listMetadataFormatsForHandler("invalidHandlerId"));

        // Then (LoadingException should be thrown)
    }
}
