package rs.teslaris.core.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;
import rs.teslaris.core.dto.document.PrepopulatedMetadataDTO;
import rs.teslaris.core.indexmodel.DocumentPublicationType;
import rs.teslaris.core.model.commontypes.LanguageTag;
import rs.teslaris.core.service.impl.document.MetadataPrepopulationServiceImpl;
import rs.teslaris.core.service.interfaces.commontypes.LanguageTagService;
import rs.teslaris.core.service.interfaces.document.ConferenceService;
import rs.teslaris.core.service.interfaces.document.JournalService;
import rs.teslaris.core.service.interfaces.person.PersonService;
import rs.teslaris.core.util.session.RestTemplateProvider;

@ExtendWith(MockitoExtension.class)
class MetadataPrepopulationServiceTest {

    private static final String DOI = "10.1234/test";

    @Mock
    private RestTemplateProvider restTemplateProvider;

    @Mock
    private RestTemplate restTemplate;

    @Mock
    private PersonService personService;

    @Mock
    private JournalService journalService;

    @Mock
    private ConferenceService conferenceService;

    @Mock
    private LanguageTagService languageTagService;

    @InjectMocks
    private MetadataPrepopulationServiceImpl metadataPrepopulationService;

    @BeforeEach
    void setUp() {
        lenient().when(restTemplateProvider.provideRestTemplate()).thenReturn(restTemplate);

        var english = new LanguageTag();
        english.setId(1);
        english.setLanguageTag("EN");
        lenient().when(languageTagService.findLanguageTagByValue("EN")).thenReturn(english);

        lenient().when(personService.findPeopleByNameAndEmployment(anyList(), any(Pageable.class),
                anyBoolean(), isNull(), anyBoolean(), anyBoolean(), anyBoolean()))
            .thenReturn(Page.empty());
    }

    private void mockBibTexResponse(String bibtex) {
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class),
            eq(String.class))).thenReturn(ResponseEntity.ok(bibtex));
    }

    private PrepopulatedMetadataDTO fetch(String bibtex) {
        mockBibTexResponse(bibtex);
        return metadataPrepopulationService.fetchBibTexDataForDoi(DOI, null);
    }

    @Test
    void shouldParseEntryWhenCitationKeyContainsWhitespace() {
        // Given (shortened real response for DOI 10.2779/521877)
        var bibtex =
            " @book{european commission. directorate-general for environment_michez_" +
                "boustani_et al._2026, address={LU}, title={European red list of bees}, " +
                "DOI={10.2779/521877}, publisher={Publications Office of the European Union}, " +
                "author={European Commission. Directorate-General for Environment and " +
                "Michez, Denis and Boustani, Mira}, year={2026} }";

        // When
        var result = fetch(bibtex);

        // Then
        assertEquals(DocumentPublicationType.MONOGRAPH, result.getDocumentPublicationType());
        assertEquals(1, result.getTitle().size());
        assertEquals("European red list of bees", result.getTitle().getFirst().getContent());
        assertEquals(2026, result.getYear());
        assertEquals("10.2779/521877", result.getDoi());
        assertEquals(2, result.getContributions().size());
    }

    @Test
    void shouldSkipUnbracedOrganisationAuthorWhenOthersUseCommaFormat() {
        // Given
        var bibtex = "@book{key, title={T}, author={European Commission. Directorate-General " +
            "for Environment and Michez, Denis and Wood, Thomas J.}, year={2026}}";

        // When
        var result = fetch(bibtex);

        // Then
        assertEquals(2, result.getContributions().size());
        var first = result.getContributions().getFirst();
        assertEquals("Michez", first.getPersonName().getLastname());
        assertEquals(1, first.getOrderNumber());
        assertEquals("Wood", result.getContributions().get(1).getPersonName().getLastname());
    }

    @Test
    void shouldKeepAuthorsWithoutCommaWhenNoAuthorUsesCommaFormat() {
        // Given
        var bibtex = "@book{key, title={T}, author={John Smith and Jane Doe}, year={2026}}";

        // When
        var result = fetch(bibtex);

        // Then
        assertEquals(2, result.getContributions().size());
    }

    @Test
    void shouldParseEntryWithRegularCitationKey() {
        // Given
        var bibtex = "@book{Smith2020, title={A Regular Book}, author={Smith, John}, year={2020}}";

        // When
        var result = fetch(bibtex);

        // Then
        assertEquals("A Regular Book", result.getTitle().getFirst().getContent());
        assertEquals(2020, result.getYear());
        assertEquals(1, result.getContributions().size());
    }

    @Test
    void shouldSkipBracedOrganisationAuthor() {
        // Given
        var bibtex = "@book{key, title={T}, " +
            "author={{European Commission} and Michez, Denis}, year={2026}}";

        // When
        var result = fetch(bibtex);

        // Then
        assertEquals(1, result.getContributions().size());
        var contribution = result.getContributions().getFirst();
        assertEquals("Michez", contribution.getPersonName().getLastname());
        assertEquals(1, contribution.getOrderNumber());
    }

    @Test
    void shouldNotSplitOnAndInsideBracedName() {
        // Given
        var bibtex = "@book{key, title={T}, " +
            "author={{Ministry of Education and Science} and Smith, John}, year={2026}}";

        // When
        var result = fetch(bibtex);

        // Then
        assertEquals(1, result.getContributions().size());
        assertEquals("Smith", result.getContributions().getFirst().getPersonName().getLastname());
    }

    @Test
    void shouldKeepPartiallyBracedPersonName() {
        // Given
        var bibtex = "@book{key, title={T}, author={{\\'E}mile Zola}, year={1880}}";

        // When
        var result = fetch(bibtex);

        // Then
        assertEquals(1, result.getContributions().size());
        assertEquals("Zola", result.getContributions().getFirst().getPersonName().getFirstname());
    }

    @Test
    void shouldSplitAuthorsOnUppercaseAnd() {
        // Given
        var bibtex = "@book{key, title={T}, author={Doe, Jane AND Roe, Richard}, year={2026}}";

        // When
        var result = fetch(bibtex);

        // Then
        assertEquals(2, result.getContributions().size());
        assertEquals("Doe", result.getContributions().get(0).getPersonName().getLastname());
        assertEquals("Roe", result.getContributions().get(1).getPersonName().getLastname());
        assertEquals(2, result.getContributions().get(1).getOrderNumber());
    }

    @Test
    void shouldReturnEmptyMetadataWhenBibTexIsUnparseable() {
        // Given
        var bibtex = "@book{key title={T}}";

        // When
        var result = fetch(bibtex);

        // Then
        assertNotNull(result);
        assertTrue(result.getTitle().isEmpty());
        assertTrue(result.getContributions().isEmpty());
        assertNull(result.getDocumentPublicationType());
    }

    @Test
    void shouldReturnEmptyMetadataWhenResponseBodyIsNull() {
        // Given
        mockBibTexResponse(null);

        // When
        var result = metadataPrepopulationService.fetchBibTexDataForDoi(DOI, null);

        // Then
        assertNotNull(result);
        assertTrue(result.getTitle().isEmpty());
        assertTrue(result.getContributions().isEmpty());
    }
}
