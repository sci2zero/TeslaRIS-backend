package rs.teslaris.importer.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.mongodb.client.result.UpdateResult;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import rs.teslaris.core.dto.document.JournalPublicationResponseDTO;
import rs.teslaris.core.dto.document.ProceedingsPublicationDTO;
import rs.teslaris.core.dto.institution.OrganisationUnitDTO;
import rs.teslaris.core.dto.person.PersonResponseDTO;
import rs.teslaris.core.indexmodel.DocumentPublicationIndex;
import rs.teslaris.core.indexmodel.DocumentPublicationType;
import rs.teslaris.core.indexrepository.DocumentPublicationIndexRepository;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.document.Conference;
import rs.teslaris.core.model.document.Journal;
import rs.teslaris.core.model.document.JournalPublication;
import rs.teslaris.core.model.document.Proceedings;
import rs.teslaris.core.model.document.ProceedingsPublication;
import rs.teslaris.core.model.person.Contact;
import rs.teslaris.core.model.person.PersonalInfo;
import rs.teslaris.core.model.person.PostalAddress;
import rs.teslaris.core.repository.document.JournalPublicationRepository;
import rs.teslaris.core.repository.document.ProceedingsPublicationRepository;
import rs.teslaris.core.service.interfaces.commontypes.LanguageTagService;
import rs.teslaris.core.service.interfaces.document.ConferenceService;
import rs.teslaris.core.service.interfaces.document.DocumentPublicationService;
import rs.teslaris.core.service.interfaces.document.JournalService;
import rs.teslaris.core.service.interfaces.document.ProceedingsService;
import rs.teslaris.core.service.interfaces.document.PublicationSeriesService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.person.PersonService;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.core.util.exceptionhandling.exception.RecordAlreadyLoadedException;
import rs.teslaris.importer.dto.JournalPublicationLoadDTO;
import rs.teslaris.importer.dto.LoadingConfigurationDTO;
import rs.teslaris.importer.dto.ProceedingsPublicationLoadDTO;
import rs.teslaris.importer.model.common.DocumentImport;
import rs.teslaris.importer.model.common.Event;
import rs.teslaris.importer.model.common.MultilingualContent;
import rs.teslaris.importer.model.common.OrganisationUnit;
import rs.teslaris.importer.model.common.Person;
import rs.teslaris.importer.model.common.PersonDocumentContribution;
import rs.teslaris.importer.model.common.PersonName;
import rs.teslaris.importer.model.converter.load.publication.JournalPublicationConverter;
import rs.teslaris.importer.model.converter.load.publication.ProceedingsPublicationConverter;
import rs.teslaris.importer.service.impl.CommonLoaderImpl;
import rs.teslaris.importer.service.interfaces.LoadingConfigurationService;
import rs.teslaris.importer.utility.DataSet;
import rs.teslaris.importer.utility.LoadProgressReport;
import rs.teslaris.importer.utility.ProgressReportUtility;

@SpringBootTest
public class CommonLoaderTest {

    @Mock
    private MongoTemplate mongoTemplate;

    @Mock
    private JournalPublicationConverter journalPublicationConverter;

    @Mock
    private ProceedingsPublicationConverter proceedingsPublicationConverter;

    @Mock
    private OrganisationUnitService organisationUnitService;

    @Mock
    private JournalService journalService;

    @Mock
    private ConferenceService conferenceService;

    @Mock
    private ProceedingsService proceedingsService;

    @Mock
    private LanguageTagService languageTagService;

    @Mock
    private PublicationSeriesService publicationSeriesService;

    @Mock
    private PersonService personService;

    @Mock
    private LoadingConfigurationService loadingConfigurationService;

    @Mock
    private DocumentPublicationService documentPublicationService;

    @Mock
    private DocumentPublicationIndexRepository documentPublicationIndexRepository;

    @Mock
    private JournalPublicationRepository journalPublicationRepository;

    @Mock
    private ProceedingsPublicationRepository proceedingsPublicationRepository;

    @InjectMocks
    private CommonLoaderImpl commonLoader;


    private static Stream<Arguments> argumentSources() {
        return Stream.of(
            Arguments.of(1),
            Arguments.of((Object) null)
        );
    }

    @ParameterizedTest
    @EnumSource(value = DocumentPublicationType.class, names = {"PROCEEDINGS_PUBLICATION",
        "JOURNAL_PUBLICATION"})
    void shouldLoadRecordsWizardWhenDataIsValid(DocumentPublicationType publicationType) {
        // Given
        var userId = 1;
        var lastLoadedId = "someId";

        var progressReport = new LoadProgressReport();
        progressReport.setLastLoadedIdentifier(lastLoadedId);
        progressReport.setLastLoadedId(new ObjectId(ProgressReportUtility.DEFAULT_HEX_ID));
        when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId, null,
            mongoTemplate)).thenReturn(progressReport);

        var expectedQuery = new Query();
        expectedQuery.addCriteria(Criteria.where("import_users_id").in(userId));
        expectedQuery.addCriteria(Criteria.where("is_loaded").is(false));
        expectedQuery.addCriteria(Criteria.where("_id").gte(progressReport.getLastLoadedId()));
        expectedQuery.limit(1);

        var documentImport = new DocumentImport();
        documentImport.setPublicationType(publicationType);
        documentImport.setId(ProgressReportUtility.DEFAULT_HEX_ID);

        if (publicationType.equals(DocumentPublicationType.JOURNAL_PUBLICATION)) {
            documentImport.setPublishedIn(List.of(new MultilingualContent()));
        } else {
            documentImport.setEvent(new Event() {{
                setName(List.of(new MultilingualContent()));
            }});
        }

        when(mongoTemplate.findOne(expectedQuery, DocumentImport.class,
            "documentImports")).thenReturn(documentImport);
        when(proceedingsPublicationConverter.toImportDTO(documentImport)).thenReturn(
            new ProceedingsPublicationLoadDTO());
        when(journalPublicationConverter.toImportDTO(documentImport)).thenReturn(
            new JournalPublicationLoadDTO());

        // When
        var result = commonLoader.loadRecordsWizard(userId, null, null);

        // Then
        assertNotNull(result);
    }

    @Test
    void shouldLoadRecordsWizardWhenWithoutProgressReport() {
        // Given
        var userId = 1;

        when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId, null,
            mongoTemplate)).thenReturn(null);

        var expectedQuery = new Query();
        expectedQuery.addCriteria(Criteria.where("import_users_id").in(userId));
        expectedQuery.addCriteria(Criteria.where("is_loaded").is(false));
        expectedQuery.addCriteria(Criteria.where("identifier").gte(""));
        expectedQuery.limit(1);

        var documentImport = new DocumentImport();
        documentImport.setPublicationType(DocumentPublicationType.PROCEEDINGS_PUBLICATION);
        documentImport.setId(ProgressReportUtility.DEFAULT_HEX_ID);
        documentImport.setEvent(new Event() {{
            setName(List.of(new MultilingualContent()));
        }});
        when(mongoTemplate.findOne(expectedQuery, DocumentImport.class,
            "documentImports")).thenReturn(documentImport);
        when(proceedingsPublicationConverter.toImportDTO(documentImport)).thenReturn(
            new ProceedingsPublicationLoadDTO());

        // When
        var result = commonLoader.loadRecordsWizard(userId, null, null);

        // Then
        assertNotNull(result);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void shouldNotLoadRecordsWizard_whenNoRecordFound(Boolean importByUser) {
        // Given
        var identifier = 1;

        when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, identifier,
            identifier,
            mongoTemplate)).thenReturn(null);

        var expectedQuery = new Query();
        if (importByUser) {
            expectedQuery.addCriteria(Criteria.where("import_users_id").in(identifier));
        } else {
            expectedQuery.addCriteria(Criteria.where("import_institutions_id").in(identifier));
        }
        expectedQuery.addCriteria(Criteria.where("is_loaded").is(false));
        expectedQuery.addCriteria(Criteria.where("identifier").gte(""));
        expectedQuery.limit(1);

        when(mongoTemplate.findOne(expectedQuery, DocumentImport.class,
            "documentImports")).thenReturn(null);

        // When
        Object result;
        if (importByUser) {
            result = commonLoader.loadRecordsWizard(identifier, null, null);
        } else {
            result = commonLoader.loadRecordsWizard(null, identifier, null);
        }

        // Then
        assertNull(result);
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "507f1f77bcf86cd799439011"})
    void shouldNotLoadRecordsWizard_whenNoRecordFound(String recordIdParam) {
        // Given
        var identifier = 1;
        String recordId = "null".equals(recordIdParam) ? null : recordIdParam;

        var expectedQuery = new Query();
        expectedQuery.addCriteria(Criteria.where("import_users_id").in(identifier));
        expectedQuery.addCriteria(Criteria.where("is_loaded").is(false));

        if (recordId != null) {
            expectedQuery.addCriteria(Criteria.where("_id").gte(new ObjectId(recordId)));
        } else {
            var progressReport = mock(LoadProgressReport.class);
            var lastLoadedId = new ObjectId();

            when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, identifier,
                null, mongoTemplate)).thenReturn(progressReport);
            when(progressReport.getLastLoadedId()).thenReturn(lastLoadedId);

            expectedQuery.addCriteria(Criteria.where("_id").gte(lastLoadedId));
        }

        expectedQuery.limit(1);

        when(mongoTemplate.findOne(expectedQuery, DocumentImport.class,
            "documentImports")).thenReturn(null);

        // When
        Object result = commonLoader.loadRecordsWizard(identifier, null, recordId);

        // Then
        assertNull(result);
        verify(mongoTemplate)
            .findOne(expectedQuery, DocumentImport.class, "documentImports");
    }

    @ParameterizedTest
    @MethodSource("argumentSources")
    void shouldMarkRecordAsLoadedSuccessfully(Integer oldPublicationId) {
        // Given
        var userId = 1;
        var lastLoadedId = "someId";

        var progressReport = new LoadProgressReport();
        progressReport.setLastLoadedIdentifier(lastLoadedId);
        when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId, null,
            mongoTemplate)).thenReturn(progressReport);

        var oldDocument = new JournalPublication();

        if (Objects.nonNull(oldPublicationId)) {
            when(documentPublicationService.findDocumentDuplicates(any(), any(), any(),
                any(), any(), any())).thenReturn(
                new PageImpl<>(List.of(new DocumentPublicationIndex() {{
                    setDatabaseId(1);
                }})));
            when(documentPublicationService.findOne(1)).thenReturn(oldDocument);
        }

        var entityClass = DataSet.getClassForValue(DataSet.DOCUMENT_IMPORTS.getStringValue());

        var query = new Query();
        query.addCriteria(Criteria.where("identifier").is(lastLoadedId));
        query.addCriteria(Criteria.where("import_users_id").is(userId));
        query.addCriteria(Criteria.where("loaded").is(false));

        var updateOperation = new Update();
        updateOperation.set("loaded", true);

        doReturn(loadedRecord("SCOPUS", "85123456789")).when(mongoTemplate)
            .findAndModify(eq(query), eq(updateOperation),
                any(FindAndModifyOptions.class), eq(entityClass));

        // When
        commonLoader.markRecordAsLoaded(userId, null, oldPublicationId, null);

        if (Objects.nonNull(oldPublicationId)) {
            verify(documentPublicationService, times(1)).findDocumentDuplicates(any(), any(),
                any(), any(), any(), any());

            verify(documentPublicationService, times(1)).findOne(1);
            verify(documentPublicationService, times(1)).save(any());
            assertEquals("85123456789", oldDocument.getScopusId());
        }
    }

    private DocumentImport loadedRecord(String source, String identifier) {
        var record = new DocumentImport();
        record.setSource(source);

        switch (source) {
            case "SCOPUS" -> record.setScopusId(identifier);
            case "OPEN_ALEX" -> record.setOpenAlexId(identifier);
            case "WEB_OF_SCIENCE" -> record.setWebOfScienceId(identifier);
            default -> record.setIdentifier(identifier);
        }

        return record;
    }

    private JournalPublication stampedOldDocument(String source, String identifier) {
        return stampedOldDocument(loadedRecord(source, identifier), new JournalPublication());
    }

    private JournalPublication stampedOldDocument(DocumentImport loadedRecord,
                                                  JournalPublication oldDocument) {
        var userId = 1;

        var progressReport = new LoadProgressReport();
        progressReport.setLastLoadedIdentifier("someId");
        when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId, null,
            mongoTemplate)).thenReturn(progressReport);

        when(documentPublicationService.findDocumentDuplicates(any(), any(), any(),
            any(), any(), any())).thenReturn(
            new PageImpl<>(List.of(new DocumentPublicationIndex() {{
                setDatabaseId(1);
            }})));
        when(documentPublicationService.findOne(1)).thenReturn(oldDocument);

        var entityClass = DataSet.getClassForValue(DataSet.DOCUMENT_IMPORTS.getStringValue());
        doReturn(loadedRecord).when(mongoTemplate)
            .findAndModify(any(Query.class), any(Update.class),
                any(FindAndModifyOptions.class), eq(entityClass));

        commonLoader.markRecordAsLoaded(userId, null, 1, null);

        return oldDocument;
    }

    @Test
    void shouldStampEveryIdentifierTheEnrichedRecordCarries() {
        // Given
        var enrichedRecord = loadedRecord("SCOPUS", "85123456789");
        enrichedRecord.setOpenAlexId("W123456789");
        enrichedRecord.setWebOfScienceId("000123456789012");

        // When
        var oldDocument = stampedOldDocument(enrichedRecord, new JournalPublication());

        // Then
        assertEquals("85123456789", oldDocument.getScopusId());
        assertEquals("W123456789", oldDocument.getOpenAlexId());
        assertEquals("000123456789012", oldDocument.getWebOfScienceId());
        verify(documentPublicationService, times(1)).save(oldDocument);
    }

    @Test
    void shouldOverwriteOnlyIdentifierOfSourceTheRecordCameFrom() {
        // Given
        var enrichedRecord = loadedRecord("SCOPUS", "85123456789");
        enrichedRecord.setOpenAlexId("W123456789");

        var oldDocument = new JournalPublication();
        oldDocument.setScopusId("85000000000");
        oldDocument.setOpenAlexId("W999999999");

        // When
        stampedOldDocument(enrichedRecord, oldDocument);

        // Then
        assertEquals("85123456789", oldDocument.getScopusId());
        assertEquals("W999999999", oldDocument.getOpenAlexId());
        verify(documentPublicationService, times(1)).save(oldDocument);
    }

    @Test
    void shouldStampIdentifiersOfOtherSourcesWhenRecordHasNoIdentifierOfItsOwnSource() {
        // Given
        var enrichedRecord = loadedRecord("BIBTEX", "someCitationKey2024");
        enrichedRecord.setScopusId("85123456789");

        // When
        var oldDocument = stampedOldDocument(enrichedRecord, new JournalPublication());

        // Then
        assertEquals("85123456789", oldDocument.getScopusId());
        verify(documentPublicationService, times(1)).save(oldDocument);
    }

    @Test
    void shouldNotSaveOldDocumentWhenItAlreadyHoldsTheHarvestedIdentifiers() {
        // Given
        var oldDocument = new JournalPublication();
        oldDocument.setScopusId("85123456789");

        // When
        stampedOldDocument(loadedRecord("SCOPUS", "85123456789"), oldDocument);

        // Then
        assertEquals("85123456789", oldDocument.getScopusId());
        verify(documentPublicationService, never()).save(any());
    }

    @Test
    void shouldStripSourceSchemeFromStampedScopusIdentifier() {
        // When
        var oldDocument = stampedOldDocument("SCOPUS", "SCOPUS_ID:85123456789");

        // Then
        assertEquals("85123456789", oldDocument.getScopusId());
        verify(documentPublicationService, times(1)).save(oldDocument);
    }

    @Test
    void shouldStampWebOfScienceIdentifierIntoItsOwnColumn() {
        // When
        var oldDocument = stampedOldDocument("WEB_OF_SCIENCE", "000123456789012");

        // Then
        assertEquals("000123456789012", oldDocument.getWebOfScienceId());
        assertNull(oldDocument.getScopusId());
        verify(documentPublicationService, times(1)).save(oldDocument);
    }

    @Test
    void shouldStampOpenAlexIdentifierIntoItsOwnColumn() {
        // When
        var oldDocument = stampedOldDocument("OPEN_ALEX", "W123456789");

        // Then
        assertEquals("W123456789", oldDocument.getOpenAlexId());
        assertNull(oldDocument.getScopusId());
        verify(documentPublicationService, times(1)).save(oldDocument);
    }

    @Test
    void shouldNotStampOldDocumentForSourceWithoutIdentifierColumn() {
        // When
        var oldDocument = stampedOldDocument("BIBTEX", "someCitationKey2024");

        // Then
        assertNull(oldDocument.getScopusId());
        assertNull(oldDocument.getOpenAlexId());
        assertNull(oldDocument.getWebOfScienceId());
        verify(documentPublicationService, never()).save(any());
    }

    @ParameterizedTest
    @MethodSource("argumentSources")
    void shouldThrowExceptionWhenRecordAlreadyLoaded(Integer oldPublicationId) {
        // Given
        var userId = 1;
        var lastLoadedId = "someId";

        var progressReport = new LoadProgressReport();
        progressReport.setLastLoadedIdentifier(lastLoadedId);
        when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId, null,
            mongoTemplate)).thenReturn(progressReport);

        var entityClass = DataSet.getClassForValue(DataSet.DOCUMENT_IMPORTS.getStringValue());

        var query = new Query();
        query.addCriteria(Criteria.where("identifier").is(lastLoadedId));
        query.addCriteria(Criteria.where("import_users_id").is(userId));
        query.addCriteria(Criteria.where("loaded").is(false));

        var updateOperation = new Update();
        updateOperation.set("loaded", true);

        when(mongoTemplate.findAndModify(query, updateOperation,
            new FindAndModifyOptions().returnNew(true).upsert(false), entityClass)).thenReturn(
            null);

        // When
        assertThrows(RecordAlreadyLoadedException.class,
            () -> commonLoader.markRecordAsLoaded(userId, null, oldPublicationId, null));

        // Then (RecordAlreadyLoadedException should be thrown)
    }

    @Test
    void shouldSkipRecordSuccessfullyWhenNextRecordExists() {
        // Given
        var userId = 1;
        var lastLoadedId = "someId";
        var nextRecordId = "nextId";

        var progressReport = new LoadProgressReport();
        progressReport.setLastLoadedIdentifier(lastLoadedId);
        progressReport.setLastLoadedId(new ObjectId(ProgressReportUtility.DEFAULT_HEX_ID));
        when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId, null,
            mongoTemplate)).thenReturn(progressReport);

        var nextRecordQuery = new Query();
        nextRecordQuery.addCriteria(Criteria.where("import_users_id").in(userId));
        nextRecordQuery.addCriteria(Criteria.where("is_loaded").is(false));
        nextRecordQuery.addCriteria(Criteria.where("_id").gt(progressReport.getLastLoadedId()));

        var nextRecord = new DocumentImport();
        nextRecord.setIdentifier(nextRecordId);
        nextRecord.setId(ProgressReportUtility.DEFAULT_HEX_ID);
        when(mongoTemplate.findOne(nextRecordQuery, DocumentImport.class)).thenReturn(nextRecord);

        // When
        commonLoader.skipRecord(userId, null, false);

        // Then
        assertEquals(nextRecordId, progressReport.getLastLoadedIdentifier());
        verify(mongoTemplate).save(progressReport);
        ProgressReportUtility.deleteProgressReport(DataSet.DOCUMENT_IMPORTS, userId, null,
            mongoTemplate);
    }

    @Test
    void shouldSkipRecordSuccessfullyWhenNoNextRecordExists() {
        // Given
        var userId = 1;
        var lastLoadedId = "someId";

        var progressReport = new LoadProgressReport();
        progressReport.setLastLoadedIdentifier(lastLoadedId);
        progressReport.setLastLoadedId(new ObjectId(ProgressReportUtility.DEFAULT_HEX_ID));
        when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId, null,
            mongoTemplate)).thenReturn(progressReport);

        var nextRecordQuery = new Query();
        nextRecordQuery.addCriteria(Criteria.where("import_users_id").in(userId));
        nextRecordQuery.addCriteria(Criteria.where("is_loaded").is(false));
        nextRecordQuery.addCriteria(Criteria.where("identifier").gt(lastLoadedId));

        when(mongoTemplate.findOne(nextRecordQuery, DocumentImport.class)).thenReturn(null);

        // When
        commonLoader.skipRecord(userId, null, false);

        // Then
        assertEquals(ProgressReportUtility.DEFAULT_HEX_ID,
            progressReport.getLastLoadedId().toHexString());
        verify(mongoTemplate).save(progressReport);
        ProgressReportUtility.deleteProgressReport(DataSet.DOCUMENT_IMPORTS, userId, null,
            mongoTemplate);
    }

    @Test
    void shouldIgnoreRecordAndAdvanceToNextRecord() {
        // Given
        var userId = 1;

        var progressReport = new LoadProgressReport();
        progressReport.setLastLoadedIdentifier("someId");
        progressReport.setLastLoadedId(new ObjectId(ProgressReportUtility.DEFAULT_HEX_ID));
        when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId, null,
            mongoTemplate)).thenReturn(progressReport);

        when(mongoTemplate.updateFirst(any(Query.class), any(Update.class),
            eq(DocumentImport.class))).thenReturn(UpdateResult.acknowledged(1L, 1L, null));

        // When
        commonLoader.ignoreRecord(userId, null);

        // Then
        verify(mongoTemplate).updateFirst(any(Query.class),
            eq(new Update().set("loaded", true).set("ignored", true)),
            eq(DocumentImport.class));
        verify(mongoTemplate).save(progressReport);
    }

    @Test
    void shouldThrowWhenIgnoringRecordWithoutProgressReport() {
        // Given
        var userId = 1;
        when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId, null,
            mongoTemplate)).thenReturn(null);

        // When & Then
        assertThrows(NotFoundException.class, () -> commonLoader.ignoreRecord(userId, null));
        verify(mongoTemplate, never()).updateFirst(any(Query.class), any(Update.class),
            eq(DocumentImport.class));
    }

    @Test
    void shouldFindIgnoredRecordsAndMapTitleAuthorsAndYear() {
        // Given
        var institutionId = 5;
        var pageable = PageRequest.of(0, 10);

        var record = new DocumentImport();
        record.setId("507f1f77bcf86cd799439011");
        record.setTitle(List.of(new MultilingualContent("EN", "English title", 1),
            new MultilingualContent("SR", "Srpski naslov", 2)));
        record.setPublicationType(DocumentPublicationType.PROCEEDINGS_PUBLICATION);
        record.setDocumentDate("2023-05-01");
        record.setDoi("10.1000/xyz");

        var secondAuthor = new PersonDocumentContribution();
        secondAuthor.setOrderNumber(2);
        var secondPerson = new Person();
        secondPerson.setName(new PersonName("Jane", null, "Doe"));
        secondAuthor.setPerson(secondPerson);

        var firstAuthor = new PersonDocumentContribution();
        firstAuthor.setOrderNumber(1);
        var firstPerson = new Person();
        firstPerson.setName(new PersonName("John", "M.", "Smith"));
        firstAuthor.setPerson(firstPerson);

        record.setContributions(List.of(secondAuthor, firstAuthor));

        when(mongoTemplate.count(any(Query.class), eq(DocumentImport.class))).thenReturn(1L);
        when(mongoTemplate.find(any(Query.class), eq(DocumentImport.class))).thenReturn(
            List.of(record));

        // When
        var result = commonLoader.findIgnoredRecords(institutionId, pageable);

        // Then
        assertEquals(1, result.getTotalElements());
        var dto = result.getContent().getFirst();
        assertEquals("507f1f77bcf86cd799439011", dto.getId());
        assertEquals("Srpski naslov", dto.getTitleSr());
        assertEquals("English title", dto.getTitleOther());
        assertEquals("John M. Smith; Jane Doe", dto.getAuthorNames());
        assertEquals("PROCEEDINGS_PUBLICATION", dto.getType());
        assertEquals(2023, dto.getYear());
        assertEquals("10.1000/xyz", dto.getDoi());
    }

    @Test
    void shouldFallBackToOtherTitleWhenSerbianTitleIsMissing() {
        // Given
        var record = new DocumentImport();
        record.setId("507f1f77bcf86cd799439011");
        record.setTitle(List.of(new MultilingualContent("EN", "English title", 1)));
        record.setPublicationType(DocumentPublicationType.JOURNAL_PUBLICATION);

        when(mongoTemplate.count(any(Query.class), eq(DocumentImport.class))).thenReturn(1L);
        when(mongoTemplate.find(any(Query.class), eq(DocumentImport.class))).thenReturn(
            List.of(record));

        // When
        var dto = commonLoader.findIgnoredRecords(null, PageRequest.of(0, 10))
            .getContent().getFirst();

        // Then
        assertEquals("English title", dto.getTitleSr());
        assertEquals("English title", dto.getTitleOther());
        assertEquals("", dto.getAuthorNames());
        assertNull(dto.getYear());
    }

    @Test
    void shouldRestoreIgnoredRecord() {
        // Given
        when(mongoTemplate.updateFirst(any(Query.class), any(Update.class),
            eq(DocumentImport.class))).thenReturn(UpdateResult.acknowledged(1L, 1L, null));

        // When
        commonLoader.restoreIgnoredRecord("507f1f77bcf86cd799439011");

        // Then
        verify(mongoTemplate).updateFirst(any(Query.class),
            eq(new Update().set("loaded", false).set("ignored", false)),
            eq(DocumentImport.class));
    }

    @Test
    void shouldThrowWhenRestoringNonIgnoredRecord() {
        // Given
        when(mongoTemplate.updateFirst(any(Query.class), any(Update.class),
            eq(DocumentImport.class))).thenReturn(UpdateResult.acknowledged(0L, 0L, null));

        // When & Then
        assertThrows(NotFoundException.class,
            () -> commonLoader.restoreIgnoredRecord("507f1f77bcf86cd799439011"));
    }

    @Test
    void shouldThrowWhenRestoringRecordWithInvalidId() {
        // When & Then
        assertThrows(NotFoundException.class,
            () -> commonLoader.restoreIgnoredRecord("not-an-object-id"));
        verify(mongoTemplate, never()).updateFirst(any(Query.class), any(Update.class),
            eq(DocumentImport.class));
    }

    @Test
    void shouldCountRemainingDocumentsForLoadingSuccessfully() {
        // Given
        var userId = 1;
        var expectedCount = 5;

        var countQuery = new Query();
        countQuery.addCriteria(Criteria.where("loaded").is(false));
        countQuery.addCriteria(Criteria.where("import_users_id").in(userId));

        when(mongoTemplate.count(countQuery, DocumentImport.class)).thenReturn(
            (long) expectedCount);

        // When
        var result = commonLoader.countRemainingDocumentsForLoading(userId, null);

        // Then
        assertEquals(expectedCount, result);
    }

    @Test
    void createInstitutionShouldCreateInstitutionWhenNotExists() {
        // Given
        var scopusAfid = "12345";
        var lastLoadedId = "54321";
        var userId = 1;

        var currentlyLoadedEntity = new DocumentImport();
        var institution = new OrganisationUnit();
        institution.setImportId(scopusAfid);
        var contribution = new PersonDocumentContribution();
        contribution.setInstitutions(Set.of(institution));
        currentlyLoadedEntity.setContributions(List.of(contribution));

        var progressReport = new LoadProgressReport();
        progressReport.setLastLoadedIdentifier(lastLoadedId);
        progressReport.setLastLoadedId(new ObjectId(ProgressReportUtility.DEFAULT_HEX_ID));
        when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId, null,
            mongoTemplate)).thenReturn(progressReport);

        var nextRecordQuery = new Query();
        nextRecordQuery.addCriteria(Criteria.where("import_users_id").in(userId));
        nextRecordQuery.addCriteria(Criteria.where("is_loaded").is(false));
        nextRecordQuery.addCriteria(Criteria.where("identifier").is(lastLoadedId));

        when(mongoTemplate.findOne(nextRecordQuery, DocumentImport.class,
            "documentImports")).thenReturn(
            currentlyLoadedEntity);
        when(organisationUnitService.findOrganisationUnitByImportId(scopusAfid)).thenReturn(null);
        when(loadingConfigurationService.getLoadingConfigurationForResearcherUser(
            userId)).thenReturn(new LoadingConfigurationDTO(true, false, true));

        var createdInstitution = new OrganisationUnitDTO();
        when(organisationUnitService.createOrganisationUnit(any(), any())).thenReturn(
            createdInstitution);

        // When
        OrganisationUnitDTO result = commonLoader.createInstitution(scopusAfid, userId, null);

        // Then
        assertEquals(createdInstitution, result);
    }

    @Test
    void createInstitutionShouldThrowNotFoundExceptionWhenNoEntityLoaded() {
        // Given
        var scopusAfid = "12345";
        var lastLoadedId = "54321";
        var userId = 1;

        var progressReport = new LoadProgressReport();
        progressReport.setLastLoadedIdentifier(lastLoadedId);
        when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId, null,
            mongoTemplate)).thenReturn(progressReport);

        var nextRecordQuery = new Query();
        nextRecordQuery.addCriteria(Criteria.where("import_users_id").in(userId));
        nextRecordQuery.addCriteria(Criteria.where("is_loaded").is(false));
        nextRecordQuery.addCriteria(Criteria.where("identifier").gt(lastLoadedId));

        when(loadingConfigurationService.getLoadingConfigurationForResearcherUser(
            userId)).thenReturn(new LoadingConfigurationDTO(true, false, false));
        when(mongoTemplate.findOne(nextRecordQuery, DocumentImport.class)).thenReturn(null);

        // When & Then
        assertThrows(NotFoundException.class,
            () -> commonLoader.createInstitution(scopusAfid, userId, null));
    }

    @Test
    void createInstitutionShouldThrowNotFoundExceptionWhenInstitutionNotLoaded() {
        // Given
        var scopusAfid = "12345";
        var lastLoadedId = "54321";
        var userId = 1;

        var currentlyLoadedEntity = new DocumentImport();
        currentlyLoadedEntity.setContributions(new ArrayList<>());

        var progressReport = new LoadProgressReport();
        progressReport.setLastLoadedIdentifier(lastLoadedId);
        when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId, null,
            mongoTemplate)).thenReturn(progressReport);

        var nextRecordQuery = new Query();
        nextRecordQuery.addCriteria(Criteria.where("import_users_id").in(userId));
        nextRecordQuery.addCriteria(Criteria.where("is_loaded").is(false));
        nextRecordQuery.addCriteria(Criteria.where("identifier").gt(lastLoadedId));

        when(mongoTemplate.findOne(nextRecordQuery, DocumentImport.class)).thenReturn(
            currentlyLoadedEntity);
        when(loadingConfigurationService.getLoadingConfigurationForResearcherUser(
            userId)).thenReturn(new LoadingConfigurationDTO(true, false, false));

        // When & Then
        assertThrows(NotFoundException.class,
            () -> commonLoader.createInstitution(scopusAfid, userId, null));
    }

    @Test
    void createPersonShouldCreatePersonWhenNotExists() {
        // Given
        var scopusAuthorId = "12345";
        var lastLoadedId = "54321";
        var userId = 1;

        var currentlyLoadedEntity = new DocumentImport();
        var person = new Person();
        person.setName(new PersonName());
        person.setImportId(scopusAuthorId);
        var contribution = new PersonDocumentContribution();
        contribution.setPerson(person);
        currentlyLoadedEntity.setContributions(List.of(contribution));

        var progressReport = new LoadProgressReport();
        progressReport.setLastLoadedIdentifier(lastLoadedId);
        when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId, null,
            mongoTemplate)).thenReturn(progressReport);
        when(loadingConfigurationService.getLoadingConfigurationForResearcherUser(
            userId)).thenReturn(new LoadingConfigurationDTO(true, false, true));

        var nextRecordQuery = new Query();
        nextRecordQuery.addCriteria(Criteria.where("import_users_id").in(userId));
        nextRecordQuery.addCriteria(Criteria.where("is_loaded").is(false));
        nextRecordQuery.addCriteria(Criteria.where("identifier").is(lastLoadedId));

        when(mongoTemplate.findOne(nextRecordQuery, DocumentImport.class,
            "documentImports")).thenReturn(
            currentlyLoadedEntity);
        when(personService.readPersonByScopusId(scopusAuthorId)).thenReturn(null);

        var createdPerson = new rs.teslaris.core.model.person.Person();
        createdPerson.setName(new rs.teslaris.core.model.person.PersonName());
        var personalInfo = new PersonalInfo();
        personalInfo.setProfessionalPostalAddress(new PostalAddress());
        personalInfo.setProfessionalContact(new Contact());
        createdPerson.setPersonalInfo(personalInfo);
        when(personService.importPersonWithBasicInfo(any(), any())).thenReturn(
            createdPerson);

        // When
        PersonResponseDTO result = commonLoader.createPerson(scopusAuthorId, userId, null);

        // Then
        assertNotNull(result);
    }

    @Test
    void createPersonShouldThrowNotFoundExceptionWhenNoEntityLoaded() {
        // Given
        var scopusAuthorId = "12345";
        var lastLoadedId = "54321";
        var userId = 1;

        var progressReport = new LoadProgressReport();
        progressReport.setLastLoadedIdentifier(lastLoadedId);
        when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId, null,
            mongoTemplate)).thenReturn(progressReport);
        when(loadingConfigurationService.getLoadingConfigurationForResearcherUser(
            userId)).thenReturn(new LoadingConfigurationDTO(true, false, false));

        var nextRecordQuery = new Query();
        nextRecordQuery.addCriteria(Criteria.where("import_users_id").in(userId));
        nextRecordQuery.addCriteria(Criteria.where("is_loaded").is(false));
        nextRecordQuery.addCriteria(Criteria.where("identifier").gt(lastLoadedId));

        when(mongoTemplate.findOne(nextRecordQuery, DocumentImport.class)).thenReturn(null);

        // When & Then
        assertThrows(NotFoundException.class,
            () -> commonLoader.createPerson(scopusAuthorId, userId, null));
    }

    @Test
    void createPersonShouldThrowNotFoundExceptionWhenPersonNotLoaded() {
        // Given
        var scopusAuthorId = "12345";
        var lastLoadedId = "54321";
        var userId = 1;

        var currentlyLoadedEntity = new DocumentImport();
        currentlyLoadedEntity.setContributions(new ArrayList<>());

        var progressReport = new LoadProgressReport();
        progressReport.setLastLoadedIdentifier(lastLoadedId);
        when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId, null,
            mongoTemplate)).thenReturn(progressReport);
        when(loadingConfigurationService.getLoadingConfigurationForResearcherUser(
            userId)).thenReturn(new LoadingConfigurationDTO(true, false, false));

        var nextRecordQuery = new Query();
        nextRecordQuery.addCriteria(Criteria.where("import_users_id").in(userId));
        nextRecordQuery.addCriteria(Criteria.where("is_loaded").is(false));
        nextRecordQuery.addCriteria(Criteria.where("identifier").gt(lastLoadedId));

        when(mongoTemplate.findOne(nextRecordQuery, DocumentImport.class)).thenReturn(
            currentlyLoadedEntity);

        // When & Then
        assertThrows(NotFoundException.class,
            () -> commonLoader.createPerson(scopusAuthorId, userId, null));
    }

    @Test
    void createJournalShouldCreateJournalWhenExists() {
        // Given
        var eIssn = "1234-5678";
        var printIssn = "8765-4321";
        var lastLoadedId = "54321";
        var userId = 1;

        var currentlyLoadedEntity = new DocumentImport();
        currentlyLoadedEntity.setEIssn(eIssn);

        var progressReport = new LoadProgressReport();
        progressReport.setLastLoadedIdentifier(lastLoadedId);
        when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId, null,
            mongoTemplate)).thenReturn(progressReport);

        var nextRecordQuery = new Query();
        nextRecordQuery.addCriteria(Criteria.where("import_users_id").in(userId));
        nextRecordQuery.addCriteria(Criteria.where("is_loaded").is(false));
        nextRecordQuery.addCriteria(Criteria.where("identifier").is(lastLoadedId));

        var createdJournal = new Journal();
        createdJournal.setId(1);
        when(journalService.createJournal(any(), any())).thenReturn(createdJournal);
        when(mongoTemplate.findOne(nextRecordQuery, DocumentImport.class,
            "documentImports")).thenReturn(
            currentlyLoadedEntity);

        // When
        var result = commonLoader.createJournal(eIssn, printIssn, userId, null);

        // Then
        assertEquals(createdJournal.getId(), result.getId());
    }

    @Test
    void createJournalShouldThrowNotFoundExceptionWhenNoEntityLoaded() {
        // Given
        var eIssn = "1234-5678";
        var printIssn = "8765-4321";
        var lastLoadedId = "54321";
        var userId = 1;

        var progressReport = new LoadProgressReport();
        progressReport.setLastLoadedIdentifier(lastLoadedId);
        when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId, null,
            mongoTemplate)).thenReturn(progressReport);

        var nextRecordQuery = new Query();
        nextRecordQuery.addCriteria(Criteria.where("import_users_id").in(userId));
        nextRecordQuery.addCriteria(Criteria.where("is_loaded").is(false));
        nextRecordQuery.addCriteria(Criteria.where("identifier").gt(lastLoadedId));

        when(mongoTemplate.findOne(nextRecordQuery, DocumentImport.class)).thenReturn(null);

        // When & Then
        assertThrows(NotFoundException.class,
            () -> commonLoader.createJournal(eIssn, printIssn, userId, null));
    }

    @Test
    void createJournalShouldThrowNotFoundExceptionWhenJournalNotLoaded() {
        // Given
        var eIssn = "1234-5678";
        var printIssn = "8765-4321";
        var lastLoadedId = "54321";
        var userId = 1;

        var currentlyLoadedEntity = new DocumentImport();

        var progressReport = new LoadProgressReport();
        progressReport.setLastLoadedIdentifier(lastLoadedId);
        when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId, null,
            mongoTemplate)).thenReturn(progressReport);

        var nextRecordQuery = new Query();
        nextRecordQuery.addCriteria(Criteria.where("import_users_id").in(userId));
        nextRecordQuery.addCriteria(Criteria.where("is_loaded").is(false));
        nextRecordQuery.addCriteria(Criteria.where("identifier").gt(lastLoadedId));

        when(mongoTemplate.findOne(nextRecordQuery, DocumentImport.class)).thenReturn(
            currentlyLoadedEntity);

        // When & Then
        assertThrows(
            NotFoundException.class,
            () -> commonLoader.createJournal(eIssn, printIssn, userId, null));
    }

    @Test
    void createProceedingsShouldCreateProceedingsWhenExistsWithPublicationSeries() {
        // Given
        var lastLoadedId = "54321";
        var userId = 1;

        var currentlyLoadedEntity = new DocumentImport();
        currentlyLoadedEntity.setEvent(new Event());

        var progressReport = new LoadProgressReport();
        progressReport.setLastLoadedIdentifier(lastLoadedId);
        when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId, null,
            mongoTemplate)).thenReturn(progressReport);

        var nextRecordQuery = new Query();
        nextRecordQuery.addCriteria(Criteria.where("import_users_id").in(userId));
        nextRecordQuery.addCriteria(Criteria.where("is_loaded").is(false));
        nextRecordQuery.addCriteria(Criteria.where("identifier").is(lastLoadedId));

        var createdProceedings = new Proceedings();
        createdProceedings.setId(1);
        var event = new Conference();
        event.setId(1);
        event.setDateFrom(FlexibleDate.of(LocalDate.of(2005, 3, 12)));
        when(conferenceService.createConference(any(), any())).thenReturn(event);
        when(proceedingsService.createProceedings(any(), anyBoolean())).thenReturn(
            createdProceedings);
        when(mongoTemplate.findOne(nextRecordQuery, DocumentImport.class,
            "documentImports")).thenReturn(
            currentlyLoadedEntity);
        when(publicationSeriesService.findPublicationSeriesByIssn(anyString(),
            anyString())).thenReturn(new Journal());

        // When
        var result = commonLoader.createProceedings(userId, null);

        // Then
        assertEquals(createdProceedings.getId(), result.getId());
    }

    @Test
    void createProceedingsShouldCreateProceedingsWhenExistsWithoutPublicationSeries() {
        // Given
        var lastLoadedId = "54321";
        var userId = 1;

        var currentlyLoadedEntity = new DocumentImport();
        currentlyLoadedEntity.setEvent(new Event());

        var progressReport = new LoadProgressReport();
        progressReport.setLastLoadedIdentifier(lastLoadedId);
        when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId, null,
            mongoTemplate)).thenReturn(progressReport);

        var nextRecordQuery = new Query();
        nextRecordQuery.addCriteria(Criteria.where("import_users_id").in(userId));
        nextRecordQuery.addCriteria(Criteria.where("is_loaded").is(false));
        nextRecordQuery.addCriteria(Criteria.where("identifier").is(lastLoadedId));

        var createdProceedings = new Proceedings();
        createdProceedings.setId(1);
        var event = new Conference();
        event.setId(1);
        event.setDateFrom(FlexibleDate.of(LocalDate.of(2000, 9, 12)));
        when(conferenceService.createConference(any(), any())).thenReturn(event);
        when(proceedingsService.createProceedings(any(), anyBoolean())).thenReturn(
            createdProceedings);
        when(mongoTemplate.findOne(nextRecordQuery, DocumentImport.class,
            "documentImports")).thenReturn(
            currentlyLoadedEntity);

        // When
        var result = commonLoader.createProceedings(userId, null);

        // Then
        assertEquals(createdProceedings.getId(), result.getId());
    }

    @Test
    void createProceedingsShouldThrowNotFoundExceptionWhenNoEntityLoaded() {
        // Given
        var lastLoadedId = "54321";
        var userId = 1;

        var progressReport = new LoadProgressReport();
        progressReport.setLastLoadedIdentifier(lastLoadedId);
        when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId, null,
            mongoTemplate)).thenReturn(progressReport);

        var nextRecordQuery = new Query();
        nextRecordQuery.addCriteria(Criteria.where("import_users_id").in(userId));
        nextRecordQuery.addCriteria(Criteria.where("is_loaded").is(false));
        nextRecordQuery.addCriteria(Criteria.where("identifier").gt(lastLoadedId));

        when(mongoTemplate.findOne(nextRecordQuery, DocumentImport.class)).thenReturn(null);

        // When & Then
        assertThrows(NotFoundException.class,
            () -> commonLoader.createProceedings(userId, null));
    }

    @Test
    void shouldReturnPersonResponseDTOWhenUnmanagedAndPersonMatchesScopusId() {
        // Given
        var scopusAuthorId = "12345";
        var lastLoadedId = "54321";
        var userId = 1;

        var currentlyLoadedEntity = new DocumentImport();
        var person = new Person();
        person.setName(new PersonName());
        person.setImportId(scopusAuthorId);
        var contribution = new PersonDocumentContribution();
        contribution.setPerson(person);
        currentlyLoadedEntity.setContributions(List.of(contribution));

        var progressReport = new LoadProgressReport();
        progressReport.setLastLoadedIdentifier(lastLoadedId);
        progressReport.setLastLoadedId(new ObjectId(ProgressReportUtility.DEFAULT_HEX_ID));
        when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId, null,
            mongoTemplate)).thenReturn(progressReport);

        var nextRecordQuery = new Query();
        nextRecordQuery.addCriteria(Criteria.where("import_users_id").in(userId));
        nextRecordQuery.addCriteria(Criteria.where("is_loaded").is(false));
        nextRecordQuery.addCriteria(Criteria.where("identifier").is(lastLoadedId));

        when(mongoTemplate.findOne(nextRecordQuery, DocumentImport.class,
            "documentImports")).thenReturn(
            currentlyLoadedEntity);
        when(loadingConfigurationService.getLoadingConfigurationForResearcherUser(userId))
            .thenReturn(new LoadingConfigurationDTO(true, true, false));

        when(personService.findPersonByImportIdentifier(scopusAuthorId)).thenReturn(null);

        // When
        var response = commonLoader.createPerson(scopusAuthorId, userId, null);

        // Then
        assertNotNull(response);
        assertNotNull(response.getPersonName());

        verify(personService, never()).save(any());
        verify(personService, never()).indexPerson(any());
    }

    @Test
    void createInstitutionShouldCreateUnmanagedInstitutionWhenNotExists() {
        // Given
        var scopusAfid = "12345";
        var lastLoadedId = "54321";
        var userId = 1;

        var currentlyLoadedEntity = new DocumentImport();
        var institution = new OrganisationUnit();
        institution.setImportId(scopusAfid);
        var contribution = new PersonDocumentContribution();
        contribution.setInstitutions(Set.of(institution));
        currentlyLoadedEntity.setContributions(List.of(contribution));

        var progressReport = new LoadProgressReport();
        progressReport.setLastLoadedIdentifier(lastLoadedId);
        progressReport.setLastLoadedId(new ObjectId(ProgressReportUtility.DEFAULT_HEX_ID));
        when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId, null,
            mongoTemplate)).thenReturn(progressReport);

        var nextRecordQuery = new Query();
        nextRecordQuery.addCriteria(Criteria.where("import_users_id").in(userId));
        nextRecordQuery.addCriteria(Criteria.where("is_loaded").is(false));
        nextRecordQuery.addCriteria(Criteria.where("identifier").is(lastLoadedId));

        when(mongoTemplate.findOne(nextRecordQuery, DocumentImport.class,
            "documentImports")).thenReturn(
            currentlyLoadedEntity);
        when(organisationUnitService.findOrganisationUnitByImportId(scopusAfid)).thenReturn(null);
        when(loadingConfigurationService.getLoadingConfigurationForResearcherUser(
            userId)).thenReturn(new LoadingConfigurationDTO(true, true, false));

        // When
        var result = commonLoader.createInstitution(scopusAfid, userId, null);

        // Then
        assertNull(result.getId());
        verify(organisationUnitService, never()).createOrganisationUnit(any(), anyBoolean());
    }

    @Test
    void updateManuallySelectedPersonIdentifiersShouldThrowWhenNoEntityLoaded() {
        // Given
        var userId = 1;
        var institutionId = 2;
        var lastLoadedId = "1234";

        var progressReport = new LoadProgressReport();
        progressReport.setLastLoadedIdentifier(lastLoadedId);
        progressReport.setLastLoadedId(new ObjectId(ProgressReportUtility.DEFAULT_HEX_ID));
        when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId, null,
            mongoTemplate)).thenReturn(progressReport);

        var nextRecordQuery = new Query();
        nextRecordQuery.addCriteria(Criteria.where("import_users_id").in(userId));
        nextRecordQuery.addCriteria(Criteria.where("is_loaded").is(false));
        nextRecordQuery.addCriteria(Criteria.where("identifier").is(lastLoadedId));

        when(mongoTemplate.findOne(nextRecordQuery, DocumentImport.class,
            "documentImports")).thenReturn(
            null);

        // When & Then
        assertThrows(NotFoundException.class,
            () -> commonLoader.updateManuallySelectedPersonIdentifiers("imp1", 1, userId,
                institutionId));
    }

    @Test
    void updateManuallySelectedInstitutionIdentifiersShouldThrowWhenNoEntityLoaded() {
        // Given
        var userId = 1;
        var institutionId = 2;
        var lastLoadedId = "1234";

        var progressReport = new LoadProgressReport();
        progressReport.setLastLoadedIdentifier(lastLoadedId);
        progressReport.setLastLoadedId(new ObjectId(ProgressReportUtility.DEFAULT_HEX_ID));
        when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId, null,
            mongoTemplate)).thenReturn(progressReport);

        var nextRecordQuery = new Query();
        nextRecordQuery.addCriteria(Criteria.where("import_users_id").in(userId));
        nextRecordQuery.addCriteria(Criteria.where("is_loaded").is(false));
        nextRecordQuery.addCriteria(Criteria.where("identifier").is(lastLoadedId));

        when(mongoTemplate.findOne(nextRecordQuery, DocumentImport.class,
            "documentImports")).thenReturn(
            null);

        // When & Then
        assertThrows(NotFoundException.class,
            () -> commonLoader.updateManuallySelectedInstitutionIdentifiers("imp1", 1, userId,
                institutionId));
    }

    @Test
    void updateManuallySelectedPublicationSeriesIdentifiersShouldThrowWhenNoEntityLoaded() {
        // Given
        var userId = 1;
        var institutionId = 2;
        var lastLoadedId = "1234";

        var progressReport = new LoadProgressReport();
        progressReport.setLastLoadedIdentifier(lastLoadedId);
        progressReport.setLastLoadedId(new ObjectId(ProgressReportUtility.DEFAULT_HEX_ID));

        when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId, null,
            mongoTemplate))
            .thenReturn(progressReport);

        var nextRecordQuery = new Query();
        nextRecordQuery.addCriteria(Criteria.where("import_users_id").in(userId));
        nextRecordQuery.addCriteria(Criteria.where("is_loaded").is(false));
        nextRecordQuery.addCriteria(Criteria.where("identifier").is(lastLoadedId));

        when(mongoTemplate.findOne(nextRecordQuery, DocumentImport.class, "documentImports"))
            .thenReturn(null);

        // When & Then
        assertThrows(NotFoundException.class, () -> commonLoader
            .updateManuallySelectedPublicationSeriesIdentifiers("1234-5678", null, 1, userId,
                institutionId));
    }

    @Test
    void updateManuallySelectedConferenceIdentifiersShouldThrowWhenNoEntityLoaded() {
        // Given
        var userId = 1;
        var institutionId = 2;
        var lastLoadedId = "1234";

        var progressReport = new LoadProgressReport();
        progressReport.setLastLoadedIdentifier(lastLoadedId);
        progressReport.setLastLoadedId(new ObjectId(ProgressReportUtility.DEFAULT_HEX_ID));

        when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId, null,
            mongoTemplate))
            .thenReturn(progressReport);

        var nextRecordQuery = new Query();
        nextRecordQuery.addCriteria(Criteria.where("import_users_id").in(userId));
        nextRecordQuery.addCriteria(Criteria.where("is_loaded").is(false));
        nextRecordQuery.addCriteria(Criteria.where("identifier").is(lastLoadedId));

        when(mongoTemplate.findOne(nextRecordQuery, DocumentImport.class, "documentImports"))
            .thenReturn(null);

        // When & Then
        assertThrows(NotFoundException.class, () -> commonLoader
            .updateManuallySelectedConferenceIdentifiers(1, userId, institutionId));
    }

    @Test
    void prepareOldDocumentForOverwritingShouldClearIdentifiersWhenOldDocumentIsInDuplicates() {
        // Given
        var userId = 1;
        var institutionId = 2;
        var oldDocumentId = 1;
        var lastLoadedId = "54321";

        var currentlyLoadedEntity = new DocumentImport();
        currentlyLoadedEntity.setSource("SCOPUS");

        var progressReport = new LoadProgressReport();
        progressReport.setLastLoadedIdentifier(lastLoadedId);
        progressReport.setLastLoadedId(new ObjectId(ProgressReportUtility.DEFAULT_HEX_ID));
        when(
            ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId, institutionId,
                mongoTemplate)).thenReturn(progressReport);

        var nextRecordQuery = new Query();
        nextRecordQuery.addCriteria(Criteria.where("import_institutions_id").in(institutionId));
        nextRecordQuery.addCriteria(Criteria.where("is_loaded").is(false));
        nextRecordQuery.addCriteria(Criteria.where("identifier").is(lastLoadedId));

        when(mongoTemplate.findOne(nextRecordQuery, DocumentImport.class,
            "documentImports")).thenReturn(
            currentlyLoadedEntity);

        var mockDoc = new JournalPublication();
        mockDoc.setId(oldDocumentId);
        mockDoc.setDoi("some-doi");
        mockDoc.setScopusId("some-scopus");
        mockDoc.setOpenAlexId("some-openalex");
        when(documentPublicationService.findDocumentDuplicates(any(), any(), any(),
            any(), any(), any())).thenReturn(
            new PageImpl<>(List.of(new DocumentPublicationIndex() {{
                setDatabaseId(1);
            }})));

        when(documentPublicationService.findOne(oldDocumentId)).thenReturn(mockDoc);

        // When
        commonLoader.prepareOldDocumentForOverwriting(userId, institutionId, oldDocumentId);

        // Then
        assertEquals("", mockDoc.getScopusId());
        verify(documentPublicationService).save(mockDoc);
    }

    @Test
    void prepareOldDocumentForOverwritingShouldThrowWhenNoEntityLoaded() {
        // Given
        when(ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, 1, 2,
            mongoTemplate)).thenReturn(null);

        // Then
        assertThrows(NotFoundException.class, () ->
            commonLoader.prepareOldDocumentForOverwriting(1, 2, 100));
    }

    @Test
    void shouldReturnEmptyJournalPublicationWhenIndexNotFound() {
        // Given
        var documentId = 1;
        when(
            documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(documentId))
            .thenReturn(Optional.empty());

        // When
        var result = commonLoader.readEnrichmentMetadata(documentId);

        // Then
        assertNotNull(result);
        assertInstanceOf(JournalPublicationResponseDTO.class, result);
        verify(documentPublicationIndexRepository).findDocumentPublicationIndexByDatabaseId(
            documentId);
        verifyNoInteractions(journalPublicationRepository);
        verifyNoInteractions(proceedingsPublicationRepository);
    }

    @Test
    void shouldReturnJournalPublicationWhenJournalPublicationType() {
        // Given
        var documentId = 1;
        var index = mock(DocumentPublicationIndex.class);
        when(index.getType()).thenReturn(DocumentPublicationType.JOURNAL_PUBLICATION.name());

        var journalPublication = mock(JournalPublication.class);
        when(journalPublication.getJournal()).thenReturn(new Journal());

        when(
            documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(documentId))
            .thenReturn(Optional.of(index));
        when(journalPublicationRepository.findById(documentId))
            .thenReturn(Optional.of(journalPublication));

        // When
        var result = commonLoader.readEnrichmentMetadata(documentId);

        // Then
        assertNotNull(result);
        verify(documentPublicationIndexRepository).findDocumentPublicationIndexByDatabaseId(
            documentId);
        verify(journalPublicationRepository).findById(documentId);
        verifyNoInteractions(proceedingsPublicationRepository);
    }

    @Test
    void shouldReturnProceedingsPublicationWhenProceedingsPublicationType() {
        // Given
        var documentId = 2;
        var index = mock(DocumentPublicationIndex.class);
        when(index.getType()).thenReturn(DocumentPublicationType.PROCEEDINGS_PUBLICATION.name());

        var proceedingsPublication = mock(ProceedingsPublication.class);

        when(
            documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(documentId))
            .thenReturn(Optional.of(index));
        when(proceedingsPublicationRepository.findById(documentId))
            .thenReturn(Optional.of(proceedingsPublication));
        when(proceedingsPublication.getProceedings()).thenReturn(new Proceedings() {{
            setEvent(new Conference());
        }});
        when(proceedingsPublication.getEvent()).thenReturn(new Conference());

        // When
        var result = commonLoader.readEnrichmentMetadata(documentId);

        // Then
        assertNotNull(result);
        verify(documentPublicationIndexRepository).findDocumentPublicationIndexByDatabaseId(
            documentId);
        verify(proceedingsPublicationRepository).findById(documentId);
        verifyNoInteractions(journalPublicationRepository);
    }

    @Test
    void shouldReturnDefaultProceedingsPublicationWhenUnknownPublicationType() {
        // Given
        var documentId = 3;
        var index = mock(DocumentPublicationIndex.class);
        when(index.getType()).thenReturn("UNKNOWN_TYPE");

        when(
            documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(documentId))
            .thenReturn(Optional.of(index));

        // When
        var result = commonLoader.readEnrichmentMetadata(documentId);

        // Then
        assertNotNull(result);
        assertInstanceOf(ProceedingsPublicationDTO.class, result);
        verify(documentPublicationIndexRepository).findDocumentPublicationIndexByDatabaseId(
            documentId);
        verifyNoInteractions(journalPublicationRepository);
        verifyNoInteractions(proceedingsPublicationRepository);
    }

    @Test
    void shouldReturnEmptyJournalPublicationWhenJournalPublicationNotFound() {
        // Given
        var documentId = 4;
        var index = mock(DocumentPublicationIndex.class);
        when(index.getType()).thenReturn(DocumentPublicationType.JOURNAL_PUBLICATION.name());

        when(
            documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(documentId))
            .thenReturn(Optional.of(index));
        when(journalPublicationRepository.findById(documentId))
            .thenReturn(Optional.empty());

        // When & Then
        assertThrows(RuntimeException.class, () -> {
            commonLoader.readEnrichmentMetadata(documentId);
        });
        verify(documentPublicationIndexRepository).findDocumentPublicationIndexByDatabaseId(
            documentId);
        verify(journalPublicationRepository).findById(documentId);
    }
}
