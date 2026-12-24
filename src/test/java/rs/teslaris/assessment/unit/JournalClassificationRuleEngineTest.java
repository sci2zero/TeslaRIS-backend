package rs.teslaris.assessment.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import rs.teslaris.assessment.model.classification.AssessmentClassification;
import rs.teslaris.assessment.model.classification.PublicationSeriesAssessmentClassification;
import rs.teslaris.assessment.model.indicator.EntityIndicatorSource;
import rs.teslaris.assessment.model.indicator.Indicator;
import rs.teslaris.assessment.model.indicator.PublicationSeriesIndicator;
import rs.teslaris.assessment.repository.classification.PublicationSeriesAssessmentClassificationRepository;
import rs.teslaris.assessment.repository.indicator.PublicationSeriesIndicatorRepository;
import rs.teslaris.assessment.ruleengine.ErihPlusJournalClassificationRuleEngine;
import rs.teslaris.assessment.service.interfaces.classification.AssessmentClassificationService;
import rs.teslaris.assessment.util.AssessmentRulesConfigurationLoader;
import rs.teslaris.core.indexmodel.JournalIndex;
import rs.teslaris.core.indexrepository.JournalIndexRepository;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.document.Journal;
import rs.teslaris.core.model.institution.Commission;
import rs.teslaris.core.repository.document.JournalRepository;

@SpringBootTest
public class JournalClassificationRuleEngineTest {

    private final List<PublicationSeriesAssessmentClassification> savedClassifications =
        new ArrayList<>();
    @Mock
    private PublicationSeriesIndicatorRepository publicationSeriesIndicatorRepository;
    @Mock
    private JournalRepository journalRepository;
    @Mock
    private JournalIndexRepository journalIndexRepository;
    @Mock
    private PublicationSeriesAssessmentClassificationRepository assessmentClassificationRepository;
    @Mock
    private AssessmentClassificationService assessmentClassificationService;
    private ErihPlusJournalClassificationRuleEngine ruleEngine;
    private Journal journal;

    @BeforeEach
    void setUp() {
        ruleEngine = new ErihPlusJournalClassificationRuleEngine();
        ruleEngine.initialize(publicationSeriesIndicatorRepository, journalRepository,
            journalIndexRepository, assessmentClassificationRepository,
            assessmentClassificationService);

        journal = new Journal();
        journal.setId(1);

        var journalIndex = new JournalIndex();
        journalIndex.setDatabaseId(1);

        when(journalIndexRepository.findAll(any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of(journalIndex)));
        when(journalRepository.getReferenceById(1)).thenReturn(journal);
        when(assessmentClassificationService.readAssessmentClassificationByCode("journalM23e"))
            .thenReturn(new AssessmentClassification());
        when(assessmentClassificationRepository.saveAll(anyList())).thenAnswer(invocation -> {
            savedClassifications.addAll(invocation.getArgument(0));
            return List.of();
        });
    }

    @Test
    void shouldApplyOpenEndedIndicatorFromItsStartYearOnwards() {
        var erihPlus = createErihPlusIndicator(new FlexibleDate(2023, 8, 17), null);
        when(publicationSeriesIndicatorRepository
            .findCombinedIndicatorsForPublicationSeriesAndIndicatorSourceAndYear(anyList(), any(),
                eq(EntityIndicatorSource.ERIH_PLUS)))
            .thenReturn(List.of(erihPlus));

        classify(List.of(2022, 2023, 2024));

        assertEquals(List.of(2023, 2024), classifiedYears());
    }

    @Test
    void shouldApplyClosedIndicatorOnlyInItsOwnYear() {
        var erihPlus = createErihPlusIndicator(new FlexibleDate(2023), new FlexibleDate(2023));
        when(publicationSeriesIndicatorRepository
            .findCombinedIndicatorsForPublicationSeriesAndIndicatorSourceAndYear(anyList(), any(),
                eq(EntityIndicatorSource.ERIH_PLUS)))
            .thenReturn(List.of(erihPlus));

        classify(List.of(2022, 2023, 2024));

        assertEquals(List.of(2023), classifiedYears());
    }

    private void classify(List<Integer> years) {
        try (MockedStatic<AssessmentRulesConfigurationLoader> rules =
                 mockStatic(AssessmentRulesConfigurationLoader.class)) {
            rules.when(() -> AssessmentRulesConfigurationLoader.getRuleDescription(anyString(),
                anyString(), any())).thenAnswer(invocation -> new HashSet<>());

            ruleEngine.startClassification(years, new Commission());
        }
    }

    private List<Integer> classifiedYears() {
        return savedClassifications.stream()
            .map(PublicationSeriesAssessmentClassification::getClassificationYear)
            .sorted()
            .toList();
    }

    private PublicationSeriesIndicator createErihPlusIndicator(FlexibleDate dateFrom,
                                                               FlexibleDate dateTo) {
        var indicator = new Indicator();
        indicator.setCode("erihPlus");

        var erihPlus = new PublicationSeriesIndicator();
        erihPlus.setIndicator(indicator);
        erihPlus.setPublicationSeries(journal);
        erihPlus.setSource(EntityIndicatorSource.ERIH_PLUS);
        erihPlus.setBooleanValue(true);
        erihPlus.setDateFrom(dateFrom);
        erihPlus.setDateTo(dateTo);
        return erihPlus;
    }
}
