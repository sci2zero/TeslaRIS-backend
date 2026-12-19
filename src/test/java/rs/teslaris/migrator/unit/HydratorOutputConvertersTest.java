package rs.teslaris.migrator.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.document.JournalPublicationDTO;
import rs.teslaris.core.dto.person.PersonNameDTO;
import rs.teslaris.core.model.document.DocumentContributionType;
import rs.teslaris.core.model.document.EventContributionType;
import rs.teslaris.core.service.interfaces.commontypes.CountryService;
import rs.teslaris.core.service.interfaces.commontypes.LanguageService;
import rs.teslaris.core.service.interfaces.commontypes.LanguageTagService;
import rs.teslaris.core.service.interfaces.commontypes.ResearchAreaService;
import rs.teslaris.core.util.functional.Pair;
import rs.teslaris.migrator.converter.hydrator.HydratorConversionUtil;
import rs.teslaris.migrator.converter.hydrator.HydratorInstitutionResolver;
import rs.teslaris.migrator.converter.hydrator.HydratorJournalResolver;
import rs.teslaris.migrator.converter.hydrator.HydratorOutputConverters;
import rs.teslaris.migrator.converter.hydrator.HydratorPersonResolver;
import rs.teslaris.migrator.model.hydrator.HydratorCVModel;
import rs.teslaris.migrator.util.MigrationLog;

@ExtendWith(MockitoExtension.class)
public class HydratorOutputConvertersTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final String CLASSIFICATIONS = """
        {"total": 3, "researchClassification": [
          {"code": "501", "value": "Social Sciences - Psychology"},
          {"code": "502", "value": "Social Sciences - Unknown Field"},
          {"code": "999", "value": "Imaginary Sciences"}]}
        """;

    @Mock
    private LanguageTagService languageTagService;

    @Mock
    private LanguageService languageService;

    @Mock
    private ResearchAreaService researchAreaService;

    @Mock
    private HydratorJournalResolver journalResolver;

    @Mock
    private HydratorPersonResolver personResolver;

    @Mock
    private HydratorInstitutionResolver institutionResolver;

    @Mock
    private CountryService countryService;

    @Mock
    private MigrationLog migrationLog;

    private HydratorOutputConverters converters;

    private HydratorConversionUtil conversionUtil;


    @BeforeEach
    void setUp() {
        conversionUtil =
            new HydratorConversionUtil(languageTagService, languageService, researchAreaService);
        converters = new HydratorOutputConverters(conversionUtil, journalResolver, personResolver,
            institutionResolver, countryService, migrationLog);
    }

    private void withResearchAreaVocabulary() {
        when(researchAreaService.getResearchAreaNames("EN")).thenReturn(List.of(
            new Pair<>(10, "social sciences"),
            new Pair<>(11, "psychology")));
    }

    private HydratorCVModel.Curriculum curriculum(String output) throws Exception {
        return MAPPER.readValue("""
            {"id": "cv-1", "fullName": "John Doe",
             "curriculum": {"language": "en",
              "outputs": {"total": 1, "output": %s}}}
            """.formatted(output), HydratorCVModel.Curriculum.class);
    }

    private HydratorCVModel.Output firstOutput(HydratorCVModel.Curriculum record) {
        return record.curriculum().outputs().output().getFirst();
    }

    @Test
    void shouldMapResearchClassificationsToJournalPublicationResearchAreas() throws Exception {
        withResearchAreaVocabulary();

        var record = curriculum("""
            [{"id": "5", "journalArticle": {"articleTitle": "Test Article",
              "researchClassifications": %s}}]
            """.formatted(CLASSIFICATIONS));

        var dto = converters.toJournalPublication(record, firstOutput(record));

        assertEquals(Set.of(11, 10), dto.getResearchAreasId());
        verify(migrationLog).valueDropped(anyString(), eq("JOURNAL_PUBLICATION"),
            eq("cv-1#output#5"), eq("CW-001-MAP-000069"),
            eq("research classification 'Social Sciences - Unknown Field' mapped to " +
                "broader area 'Social Sciences'"));
        verify(migrationLog).valueDropped(anyString(), eq("JOURNAL_PUBLICATION"),
            eq("cv-1#output#5"), eq("CW-001-MAP-000069"),
            eq("research classification '999' (Imaginary Sciences) has no research area"));
    }

    @Test
    void shouldMapResearchClassificationsToProceedingsPublicationResearchAreas() throws Exception {
        withResearchAreaVocabulary();

        var record = curriculum("""
            [{"id": "6", "conferencePaper": {"paperTitle": "Test Paper",
              "researchClassifications": %s}}]
            """.formatted(CLASSIFICATIONS));

        var dto = converters.toProceedingsPublication(record, firstOutput(record));

        assertEquals(Set.of(11, 10), dto.getResearchAreasId());
        verify(migrationLog).valueDropped(anyString(), eq("PROCEEDINGS_PUBLICATION"),
            eq("cv-1#output#6"), eq("CW-001-MAP-000088"),
            eq("research classification '999' (Imaginary Sciences) has no research area"));
    }

    @Test
    void shouldMapResearchClassificationsToThesisResearchAreas() throws Exception {
        withResearchAreaVocabulary();

        var record = curriculum("""
            [{"id": "7", "dissertation": {"title": "Test Thesis",
              "researchClassifications": %s}}]
            """.formatted(CLASSIFICATIONS));

        var dto = converters.toThesis(record, firstOutput(record));

        assertEquals(Set.of(11, 10), dto.getResearchAreasId());
        verify(migrationLog).valueDropped(anyString(), eq("THESIS"),
            eq("cv-1#output#7"), eq("CW-001-MAP-000217"),
            eq("research classification '999' (Imaginary Sciences) has no research area"));
    }

    @Test
    void shouldLeaveResearchAreasEmptyWhenOutputHasNoClassifications() throws Exception {
        var record = curriculum("""
            [{"id": "8", "journalArticle": {"articleTitle": "Test Article"}}]
            """);

        var dto = converters.toJournalPublication(record, firstOutput(record));

        assertTrue(dto.getResearchAreasId().isEmpty());
        verify(migrationLog, never()).valueDropped(anyString(), anyString(), anyString(),
            eq("CW-001-MAP-000069"), anyString());
    }

    @Test
    void shouldLeaveSlidesWithoutResearchAreas() throws Exception {
        var record = curriculum("""
            [{"id": "9", "conferencePaper": {"paperTitle": "Test Paper",
              "presentationDate": {"year": "2024"},
              "researchClassifications": %s}}]
            """.formatted(CLASSIFICATIONS));

        var dto = converters.toPresentation(record, firstOutput(record));

        assertTrue(dto.getResearchAreasId().isEmpty());
    }

    private void withOwner() {
        var ownerName = new PersonNameDTO();
        ownerName.setFirstname("John");
        ownerName.setLastname("Doe");
        when(personResolver.ownerName(any())).thenReturn(ownerName);
        when(personResolver.resolveOwner(any())).thenReturn(7);
    }

    @Test
    void shouldAddOwnerAsPresenterWhenSlidesHaveNoPresenters() throws Exception {
        // given
        withOwner();
        var record = curriculum("""
            [{"id": "9", "conferencePaper": {"paperTitle": "Test Paper",
              "presentationDate": {"year": "2024"}}}]
            """);

        // when
        var dto = converters.toPresentation(record, firstOutput(record));

        // then
        assertEquals(1, dto.getContributions().size());
        assertEquals(DocumentContributionType.PRESENTER,
            dto.getContributions().getFirst().getContributionType());
        assertEquals(7, dto.getContributions().getFirst().getPersonId());
        verify(migrationLog).valueDefaulted(anyString(), eq("CONFERENCE_PRESENTATION"),
            anyString(), eq("CW-001-MAP-000091"), anyString());
    }

    @Test
    void shouldAddOwnerAsPresenterAndSpeakerWhenPosterIsMapped() throws Exception {
        // given
        withOwner();
        var record = curriculum("""
            [{"id": "9", "conferencePoster": {"title": "Test Poster",
              "conferenceName": "Test Conference",
              "conferenceDate": {"year": "2024", "month": "6", "day": "3"},
              "authors": {"total": 2, "author": [{"self": true, "name": "Doe, John"},
                {"name": "Smith, Jane"}]}}}]
            """);
        var output = firstOutput(record);

        // when
        var dto = converters.toConferencePoster(record, output);
        var speakers = converters.speakerContributions(dto,
            output.conferencePoster().conferenceDate(), null);

        // then
        var presenter = dto.getContributions().getLast();
        assertEquals(DocumentContributionType.PRESENTER, presenter.getContributionType());
        assertEquals(7, presenter.getPersonId());
        assertEquals(1, speakers.size());
        assertEquals(EventContributionType.SPEAKER,
            speakers.getFirst().getEventContributionType());
        assertEquals(new FlexibleDateDTO(2024, 6, 3, null), speakers.getFirst().getDateFrom());
        assertEquals(new FlexibleDateDTO(2024, 6, 3, null), speakers.getFirst().getDateTo());
    }

    private void withOwnerNames(String... forms) {
        when(personResolver.ownerNames(any())).thenReturn(
            Arrays.stream(forms).map(form -> conversionUtil.splitName(form, null)).toList());
        lenient().when(personResolver.resolveOwner(any())).thenReturn(7);
    }

    private JournalPublicationDTO articleByAuthors(String... authors) throws Exception {
        var authorList = Arrays.stream(authors)
            .map(author -> "{\"name\": \"" + author + "\"}")
            .collect(Collectors.joining(", "));
        var record = curriculum("""
            [{"id": "10", "journalArticle": {"articleTitle": "Test Article",
              "authors": {"total": %d, "author": [%s]}}}]
            """.formatted(authors.length, authorList));

        return converters.toJournalPublication(record, firstOutput(record));
    }

    private String linkedOwnerLastname(JournalPublicationDTO dto) {
        return dto.getContributions().stream()
            .filter(contribution -> Integer.valueOf(7).equals(contribution.getPersonId()))
            .map(contribution -> contribution.getPersonName().getLastname())
            .findFirst()
            .orElse(null);
    }

    @Test
    void shouldLinkOwnerWhenAuthorCarriesTheFullCompoundSurname() throws Exception {
        // given
        withOwnerNames("César Rina Simón", "Simón, César");

        // when
        var dto = articleByAuthors("Smith, Jane", "Rina Simón, César");

        // then
        assertEquals("Rina Simón", linkedOwnerLastname(dto));
        verify(migrationLog).valueDefaulted(anyString(), eq("JOURNAL_PUBLICATION"),
            eq("cv-1#output#10"), eq("CW-001-MAP-000068"),
            eq("owner matched by surname word: 'Rina Simón, César'"));
    }

    @Test
    void shouldLinkOwnerWhenAuthorCarriesPartOfTheCompoundSurname() throws Exception {
        // given
        withOwnerNames("Gabriel Cepeda Carrion", "Cepeda-Carrion, Gabriel");

        // when
        var dto = articleByAuthors("Cepeda, Gabriel", "Roldán, José L.");

        // then
        assertEquals("Cepeda", linkedOwnerLastname(dto));
    }

    @Test
    void shouldLinkOwnerWhenAuthorCarriesOnlyTheFirstSurname() throws Exception {
        // given
        withOwnerNames("Paula Machin Alvarez", "Machin Alvarez, Paula", "Alvarez, Paula");

        // when
        var dto = articleByAuthors("Machín, Paula", "Fernández-Elipe, Juan");

        // then
        assertEquals("Machín", linkedOwnerLastname(dto));
    }

    @Test
    void shouldNotLinkOwnerWhenWrittenOutFirstNameDiffers() throws Exception {
        // given
        withOwnerNames("Adriana Lima de Oliveira", "Oliveira, Adriana");

        // when
        var dto = articleByAuthors("REIS COMINATO DE LIMA, ADRIANO", "Silva, Jane");

        // then
        assertNull(linkedOwnerLastname(dto));
    }

    @Test
    void shouldLinkOwnerWhenWrittenOutFirstNameIsOneOfTheOwners() throws Exception {
        // given
        withOwnerNames("José Maximiano Fernandes Pinheiro Junior", "Pinheiro Jr, Max");

        // when
        var dto = articleByAuthors("Max Pinheiro", "Silva, Jane");

        // then
        assertEquals("Pinheiro", linkedOwnerLastname(dto));
    }

    @Test
    void shouldNotLinkOwnerWhenAuthorInitialsDoNotFitTheOwner() throws Exception {
        // given
        withOwnerNames("Maria Agostinha Ribeiro de Matos", "Ribeiro de Matos, Maria Agostinha",
            "Matos, M. A. R.");

        // when
        var dto = articleByAuthors("Ribeiro da Silva, Maria D.M.C.", "Morais, Victor M. F.");

        // then
        assertNull(linkedOwnerLastname(dto));
    }

    @Test
    void shouldNotLinkOwnerByMiddleSurnameWhenAuthorHasOnlyInitials() throws Exception {
        // given
        withOwnerNames("Maria Agostinha Ribeiro de Matos", "Ribeiro de Matos, Maria Agostinha",
            "Matos, M. A. R.");

        // when
        var dto = articleByAuthors("Ribeiro da Silva, M", "Morais, Victor M. F.");

        // then
        assertNull(linkedOwnerLastname(dto));
    }

    @Test
    void shouldNotLinkOwnerWhenSeveralAuthorsShareTheSurnameWord() throws Exception {
        // given
        withOwnerNames("César Rina Simón", "Simón, César");

        // when
        var dto = articleByAuthors("Rina Simón, César", "Simón Pérez, César");

        // then
        assertNull(linkedOwnerLastname(dto));
    }

    @Test
    void shouldTakeDoiFromLinkWhenOutputHasNoDoiIdentifier() throws Exception {
        // given
        var record = curriculum("""
            [{"id": "11", "journalArticle": {"articleTitle": "Test Article",
              "url": " http://dx.doi.org/10.3390/NU9060638 ",
              "identifiers": {"total": 0, "identifier": []}}}]
            """);

        // when
        var dto = converters.toJournalPublication(record, firstOutput(record));

        // then
        assertEquals("10.3390/nu9060638", dto.getDoi());
    }

    @Test
    void shouldRemoveInlineMarkupFromTitle() throws Exception {
        // given
        var record = curriculum("""
            [{"id": "12", "journalArticle": {"articleTitle":
              "Fluxes of CO<inf>2</inf> in <i>Zostera</i> meadows"}}]
            """);

        // when
        var dto = converters.toJournalPublication(record, firstOutput(record));

        // then
        assertEquals("Fluxes of CO2 in Zostera meadows", dto.getTitle().getFirst().getContent());
    }

    @Test
    void shouldAddOwnerLastWhenAuthorListIsCutAtEtAl() throws Exception {
        // given
        withOwner();

        // when
        var dto = articleByAuthors("Smith, Jane", "Brown, Tom", "et al");

        // then
        assertEquals(3, dto.getContributions().size());
        var owner = dto.getContributions().getLast();
        assertEquals(7, owner.getPersonId());
        assertEquals("Doe", owner.getPersonName().getLastname());
        assertEquals(3, owner.getOrderNumber());
        verify(migrationLog).valueDefaulted(anyString(), eq("JOURNAL_PUBLICATION"),
            eq("cv-1#output#10"), eq("CW-001-MAP-000068"),
            eq("owner not in the author list cut at 'et al', added last as AUTHOR"));
    }

    @Test
    void shouldNotAddOwnerWhenAuthorListIsComplete() throws Exception {
        // when
        var dto = articleByAuthors("Smith, Jane", "Brown, Tom");

        // then
        assertEquals(2, dto.getContributions().size());
        assertNull(linkedOwnerLastname(dto));
    }
}
