package rs.teslaris.assessment.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;
import rs.teslaris.assessment.model.indicator.EntityIndicatorSource;
import rs.teslaris.assessment.model.indicator.Indicator;
import rs.teslaris.assessment.model.indicator.IndicatorContentType;
import rs.teslaris.assessment.model.indicator.PublicationSeriesIndicator;
import rs.teslaris.assessment.repository.indicator.PublicationSeriesIndicatorRepository;
import rs.teslaris.assessment.service.impl.indicator.PublicationSeriesIndicatorServiceImpl;
import rs.teslaris.assessment.service.interfaces.indicator.IndicatorService;
import rs.teslaris.assessment.util.IndicatorBatchWriter;
import rs.teslaris.assessment.util.IndicatorMappingConfigurationLoader;
import rs.teslaris.core.indexrepository.JournalIndexRepository;
import rs.teslaris.core.model.commontypes.AccessLevel;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.document.Journal;
import rs.teslaris.core.service.interfaces.document.JournalService;
import rs.teslaris.core.util.session.SessionUtil;

@SpringBootTest
public class PublicationSeriesIndicatorServiceTest {

    @Mock
    private PublicationSeriesIndicatorRepository publicationSeriesIndicatorRepository;

    @Mock
    private IndicatorService indicatorService;

    @Mock
    private JournalService journalService;

    @Mock
    private IndicatorBatchWriter indicatorBatchWriter;

    @Mock
    private JournalIndexRepository journalIndexRepository;

    @InjectMocks
    private PublicationSeriesIndicatorServiceImpl publicationSeriesIndicatorService;


    @ParameterizedTest
    @EnumSource(value = AccessLevel.class, names = {"OPEN", "CLOSED", "ADMIN_ONLY"})
    void shouldReadAllPublicationSeriesIndicatorsForPublicationSeries(
        AccessLevel accessLevel) {
        // Given
        var publicationSeriesId = 1;

        var indicator = new Indicator();
        indicator.setAccessLevel(AccessLevel.OPEN);

        var publicationSeriesIndicator1 = new PublicationSeriesIndicator();
        publicationSeriesIndicator1.setNumericValue(12d);
        publicationSeriesIndicator1.setIndicator(indicator);

        var publicationSeriesIndicator2 = new PublicationSeriesIndicator();
        publicationSeriesIndicator2.setNumericValue(11d);
        publicationSeriesIndicator2.setIndicator(indicator);

        when(
            publicationSeriesIndicatorRepository.findIndicatorsForPublicationSeriesAndIndicatorAccessLevel(
                publicationSeriesId,
                accessLevel)).thenReturn(
            List.of(publicationSeriesIndicator1, publicationSeriesIndicator2));

        // When
        var response =
            publicationSeriesIndicatorService.getIndicatorsForPublicationSeries(publicationSeriesId,
                accessLevel);

        // Then
        assertNotNull(response);
        assertEquals(2, response.size());
    }

    @Test
    void shouldReturnIFTableContentForPublicationSeries() {
        // Given
        var publicationSeriesId = 1;

        var indicator1 = new Indicator();
        indicator1.setCode("IF2");

        var indicator2 = new Indicator();
        indicator2.setCode("IF2_RANK");

        var indicator3 = new Indicator();
        indicator3.setCode("IF5");

        var indicator4 = new Indicator();
        indicator4.setCode("IF5_RANK");

        var publicationSeriesIndicator1 =
            createPublicationSeriesIndicator("MATERIALS SCIENCE", indicator1, 2021, 5.2, null);
        var publicationSeriesIndicator2 =
            createPublicationSeriesIndicator("MATERIALS SCIENCE", indicator2, 2021, null, "10/100");
        var publicationSeriesIndicator3 =
            createPublicationSeriesIndicator("METALLURGY", indicator3, 2022, 4.8, null);
        var publicationSeriesIndicator4 =
            createPublicationSeriesIndicator("METALLURGY", indicator4, 2022, null, "5/50");

        when(publicationSeriesIndicatorRepository.findIndicatorsForPublicationSeriesAndCodeInPeriod(
            eq(publicationSeriesId), anyString(), eq(2020), eq(2023)))
            .thenReturn(List.of(publicationSeriesIndicator1, publicationSeriesIndicator2,
                publicationSeriesIndicator3, publicationSeriesIndicator4));

        // When
        try (MockedStatic<SessionUtil> sessionUtilMock = mockStatic(SessionUtil.class)) {
            sessionUtilMock.when(SessionUtil::isUserLoggedIn)
                .thenReturn(true);

            var result = publicationSeriesIndicatorService.getIFTableContent(
                publicationSeriesId, 2020, 2023
            );

            assertNotNull(result);
            assertEquals(2, result.getIfTableContent().size());
        }
    }

    @Test
    void shouldKeepEarliestErihPlusStartAndReplaceExistingRow() {
        var journal = new Journal();
        journal.setId(7);

        var erihPlus = createIndicator("erihPlus", IndicatorContentType.BOOL);

        var existingIndicator = new PublicationSeriesIndicator();
        existingIndicator.setDateFrom(new FlexibleDate(2023, 8, 17));

        when(publicationSeriesIndicatorRepository.findByPublicationSeriesIdAndSourceAndCategory(7,
            EntityIndicatorSource.ERIH_PLUS, null, "erihPlus"))
            .thenReturn(List.of(existingIndicator));

        ReflectionTestUtils.invokeMethod(publicationSeriesIndicatorService, "saveIndicator",
            journal, erihPlus, "505659", null, EntityIndicatorSource.ERIH_PLUS, "",
            new FlexibleDate(2024, 8, 6), null);

        verify(
            publicationSeriesIndicatorRepository).deleteByPublicationSeriesIdAndSourceAndCategory(
            7, EntityIndicatorSource.ERIH_PLUS, null, "erihPlus");
        verify(publicationSeriesIndicatorRepository, never())
            .deleteByPublicationSeriesIdAndSourceAndYearAndCategory(any(), any(), any(), any(),
                any());

        var saved = captureBufferedIndicator();
        assertEquals(new FlexibleDate(2023, 8, 17), saved.getDateFrom());
        assertNull(saved.getDateTo());
        assertTrue(saved.getBooleanValue());
    }

    @Test
    void shouldReplaceYearlyIndicatorByYear() {
        var journal = new Journal();
        journal.setId(7);

        var currentJif = createIndicator("currentJIF", IndicatorContentType.NUMBER);
        var startDate = new FlexibleDate(2020);
        var endDate = new FlexibleDate(2020);

        ReflectionTestUtils.invokeMethod(publicationSeriesIndicatorService, "saveIndicator",
            journal, currentJif, "2.5", "CATEGORY", EntityIndicatorSource.WEB_OF_SCIENCE, "SCIE",
            startDate, endDate);

        verify(publicationSeriesIndicatorRepository)
            .deleteByPublicationSeriesIdAndSourceAndYearAndCategory(7,
                EntityIndicatorSource.WEB_OF_SCIENCE, 2020, "CATEGORY", "currentJIF");

        var saved = captureBufferedIndicator();
        assertEquals(new FlexibleDate(2020), saved.getDateFrom());
        assertEquals(new FlexibleDate(2020), saved.getDateTo());
        assertNotSame(startDate, saved.getDateFrom());
        assertNotSame(endDate, saved.getDateTo());
        assertEquals(2.5, saved.getNumericValue());
    }

    @Test
    void shouldStoreYearOnlyOpenEndedStartForSlavistJournals() {
        var mapping =
            IndicatorMappingConfigurationLoader.fetchPublicationSeriesCSVIndicatorMapping(
                "mksSlavists");
        var journal = new Journal();
        journal.setId(7);

        when(journalService.findOrCreatePublicationSeries(any(), any(), any(), any(), any(),
            anyBoolean())).thenReturn(journal);
        when(indicatorService.getIndicatorByCode("slavistiCategory"))
            .thenReturn(createIndicator("slavistiCategory", IndicatorContentType.TEXT));

        ReflectionTestUtils.invokeMethod(publicationSeriesIndicatorService,
            "processIndicatorsLine",
            new String[] {"I kategorija", "Austria", "Anzeiger fur Slavische Philologie",
                "Language and literature", "1966."}, mapping, null);

        var saved = captureBufferedIndicator();
        assertEquals(new FlexibleDate(1966), saved.getDateFrom());
        assertNull(saved.getDateTo());
        verify(publicationSeriesIndicatorRepository)
            .deleteByPublicationSeriesIdAndSourceAndYearAndCategory(eq(7),
                eq(EntityIndicatorSource.MKS_SLAVISTS), eq(1966), any(), eq("slavistiCategory"));
    }

    @Test
    void shouldStoreFullOpenEndedStartForErihPlusJournals() {
        var mapping =
            IndicatorMappingConfigurationLoader.fetchPublicationSeriesCSVIndicatorMapping(
                "erihPlus");
        var journal = new Journal();
        journal.setId(7);

        when(journalService.findOrCreatePublicationSeries(any(), any(), any(), any(), any(),
            anyBoolean())).thenReturn(journal);
        when(indicatorService.getIndicatorByCode("erihPlus"))
            .thenReturn(createIndicator("erihPlus", IndicatorContentType.BOOL));

        ReflectionTestUtils.invokeMethod(publicationSeriesIndicatorService,
            "processIndicatorsLine",
            new String[] {"505659", "", "2763-518X", "Original title", "International title",
                "Brazil", "Philosophy", "Philosophy, Ethics and Religion",
                "2023-08-17 11:38:08"}, mapping, null);

        var saved = captureBufferedIndicator();
        assertEquals(new FlexibleDate(2023, 8, 17), saved.getDateFrom());
        assertNull(saved.getDateTo());
    }

    @Test
    void shouldStoreYearOnlyPeriodForComputedIf5Rank() {
        var journal = new Journal();
        journal.setId(1);
        var otherJournal = new Journal();
        otherJournal.setId(2);

        var if5Value = new PublicationSeriesIndicator();
        if5Value.setPublicationSeries(journal);
        if5Value.setNumericValue(3.0);
        var otherIf5Value = new PublicationSeriesIndicator();
        otherIf5Value.setPublicationSeries(otherJournal);
        otherIf5Value.setNumericValue(2.0);

        var existingRank = new PublicationSeriesIndicator();

        when(
            publicationSeriesIndicatorRepository.findJournalIndicatorsForIdsAndCodeAndYearAndSource(
                List.of(1, 2), "fiveYearJIF", 2020, EntityIndicatorSource.WEB_OF_SCIENCE))
            .thenReturn(List.of(if5Value, otherIf5Value));
        when(indicatorService.getIndicatorByCode("fiveYearJIFRank"))
            .thenReturn(createIndicator("fiveYearJIFRank", IndicatorContentType.TEXT));
        when(
            publicationSeriesIndicatorRepository.existsByPublicationSeriesIdAndSourceAndYearAndCategory(
                1, EntityIndicatorSource.WEB_OF_SCIENCE, 2020, "CATEGORY", "fiveYearJIFRank"))
            .thenReturn(Optional.of(existingRank));

        ReflectionTestUtils.invokeMethod(publicationSeriesIndicatorService,
            "performIF5RankComputation", 2020, journal, "CATEGORY", "SCIE", List.of(1, 2));

        verify(publicationSeriesIndicatorRepository).delete(existingRank);
        var saved = captureBufferedIndicator();
        assertEquals(new FlexibleDate(2020), saved.getDateFrom());
        assertEquals(new FlexibleDate(2020), saved.getDateTo());
        assertEquals("1/2", saved.getTextualValue());
    }

    @Test
    void shouldFlushComputedRanksAfterIf5AndJciComputation() {
        when(journalIndexRepository.findAll(any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of()));

        publicationSeriesIndicatorService.computeFiveYearIFAndJciRank(List.of(2022), true, true);

        verify(indicatorBatchWriter).flushBatch();
    }

    @Test
    void shouldKeepOnlyEarliestErihPlusRowPerJournalAfterLoad(@TempDir Path directory) {
        ReflectionTestUtils.setField(publicationSeriesIndicatorService, "ERIH_PLUS_DIRECTORY",
            directory.toString());

        publicationSeriesIndicatorService.loadPublicationSeriesIndicatorsFromErihPlusCSVFiles();

        verify(publicationSeriesIndicatorRepository)
            .deleteAllButEarliestIndicatorPerPublicationSeries(EntityIndicatorSource.ERIH_PLUS);
    }

    private PublicationSeriesIndicator captureBufferedIndicator() {
        var captor = ArgumentCaptor.forClass(PublicationSeriesIndicator.class);
        verify(indicatorBatchWriter).bufferIndicator(captor.capture());
        return captor.getValue();
    }

    private Indicator createIndicator(String code, IndicatorContentType contentType) {
        var indicator = new Indicator();
        indicator.setCode(code);
        indicator.setContentType(contentType);
        return indicator;
    }

    private PublicationSeriesIndicator createPublicationSeriesIndicator(String category,
                                                                        Indicator indicator,
                                                                        int year,
                                                                        Double numericValue,
                                                                        String textualValue) {
        var psi = new PublicationSeriesIndicator();
        psi.setCategoryIdentifier(category);
        psi.setIndicator(indicator);
        psi.setDateFrom(new FlexibleDate(year));
        psi.setNumericValue(numericValue);
        psi.setTextualValue(textualValue);
        return psi;
    }
}
