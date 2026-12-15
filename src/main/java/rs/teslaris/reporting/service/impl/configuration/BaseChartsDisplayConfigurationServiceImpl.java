package rs.teslaris.reporting.service.impl.configuration;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Primary;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.service.impl.JPAServiceImpl;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.reporting.ChartsDisplayConfigurationRepository;
import rs.teslaris.reporting.dto.configuration.BaseChartDisplaySettingsDTO;
import rs.teslaris.reporting.dto.configuration.DigitalLibraryChartDisplaySettingsDTO;
import rs.teslaris.reporting.dto.configuration.DocumentChartDisplaySettingsDTO;
import rs.teslaris.reporting.dto.configuration.FullChartDisplaySettingsDTO;
import rs.teslaris.reporting.dto.configuration.OUChartDisplaySettingsDTO;
import rs.teslaris.reporting.dto.configuration.PersonChartDisplaySettingsDTO;
import rs.teslaris.reporting.model.ChartDisplaySettings;
import rs.teslaris.reporting.model.ChartsDisplayConfiguration;
import rs.teslaris.reporting.service.interfaces.configuration.BaseChartsDisplayConfigurationService;

@Service
@Primary
@RequiredArgsConstructor
@Transactional
public class BaseChartsDisplayConfigurationServiceImpl
    extends JPAServiceImpl<ChartsDisplayConfiguration> implements
    BaseChartsDisplayConfigurationService {

    protected static final String PROJECT_COUNT_TOTAL = "projectCountTotal";

    protected static final String PROJECT_COUNT_BY_YEAR = "projectCountByYear";

    protected static final String FUNDING_TOTAL = "fundingTotal";

    protected static final String FUNDING_BY_YEAR = "fundingByYear";

    protected static final String PROJECT_COUNT_PERSON_LEADERBOARD =
        "projectCountPersonLeaderboard";

    protected static final String PROJECT_COUNT_SUB_UNIT_LEADERBOARD =
        "projectCountSubUnitLeaderboard";

    protected static final String FUNDING_PERSON_LEADERBOARD = "fundingPersonLeaderboard";

    protected static final String FUNDING_SUB_UNIT_LEADERBOARD = "fundingSubUnitLeaderboard";

    protected final ChartsDisplayConfigurationRepository
        chartsDisplayConfigurationRepository;

    protected final OrganisationUnitService organisationUnitService;


    @Override
    protected JpaRepository<ChartsDisplayConfiguration, Integer> getEntityRepository() {
        return chartsDisplayConfigurationRepository;
    }

    protected void setBaseConfigurationFields(Map<String, ChartDisplaySettings> configuration,
                                              BaseChartDisplaySettingsDTO settings) {
        configuration
            .put("publicationCountTotal", settings.getPublicationCountTotal());
        configuration
            .put("publicationCountByYear", settings.getPublicationCountByYear());
        configuration
            .put("publicationTypeByYear", settings.getPublicationTypeByYear());
        configuration
            .put("publicationCategoryByYear", settings.getPublicationCategoryByYear());
        configuration
            .put("publicationTypeRatio", settings.getPublicationTypeRatio());
        configuration
            .put("publicationCategoryRatio", settings.getPublicationCategoryRatio());
        configuration
            .put("citationCountTotal", settings.getCitationCountTotal());
        configuration
            .put("citationCountByYear", settings.getCitationCountByYear());
        configuration
            .put("viewCountTotal", settings.getViewCountTotal());
        configuration
            .put("viewCountByMonth", settings.getViewCountByMonth());
        configuration
            .put("viewCountByCountry", settings.getViewCountByCountry());
    }

    protected void setDefaultConfigurationValues(Map<String, ChartDisplaySettings> configuration) {
        configuration
            .put("publicationCountTotal", new ChartDisplaySettings(true, false));
        configuration
            .put("publicationCountByYear", new ChartDisplaySettings(true, false));
        configuration
            .put("publicationTypeByYear", new ChartDisplaySettings(true, false));
        configuration
            .put("publicationCategoryByYear", new ChartDisplaySettings(true, true));
        configuration
            .put("publicationTypeRatio", new ChartDisplaySettings(true, false));
        configuration
            .put("publicationCategoryRatio", new ChartDisplaySettings(true, true));
        configuration
            .put("citationCountTotal", new ChartDisplaySettings(true, false));
        configuration
            .put("citationCountByYear", new ChartDisplaySettings(true, false));
        configuration
            .put("viewCountTotal", new ChartDisplaySettings(true, false));
        configuration
            .put("viewCountByMonth", new ChartDisplaySettings(true, false));
        configuration
            .put("viewCountByCountry", new ChartDisplaySettings(true, true));
    }

    protected void setOUConfigurationSpecificDefaultFields(
        Map<String, ChartDisplaySettings> configuration) {
        configuration
            .put("publicationCountPersonLeaderboard", new ChartDisplaySettings(true, false));
        configuration
            .put("publicationCountSubUnitLeaderboard", new ChartDisplaySettings(true, false));
        configuration
            .put("citationCountPersonLeaderboard", new ChartDisplaySettings(true, false));
        configuration
            .put("citationCountSubUnitLeaderboard", new ChartDisplaySettings(true, false));
        configuration
            .put("assessmentPointCountPersonLeaderboard", new ChartDisplaySettings(true, false));
        configuration
            .put("assessmentPointCountSubUnitLeaderboard", new ChartDisplaySettings(true, false));
        configuration
            .put("viewCountPersonLeaderboard", new ChartDisplaySettings(true, true));
        configuration
            .put("viewCountDocumentLeaderboard", new ChartDisplaySettings(true, false));
        configuration
            .put("downloadCountDocumentLeaderboard", new ChartDisplaySettings(true, false));
        configuration
            .put("citationCountDocumentLeaderboard", new ChartDisplaySettings(true, false));

        setProjectConfigurationDefaultFields(configuration);
        configuration
            .put(PROJECT_COUNT_PERSON_LEADERBOARD, new ChartDisplaySettings(true, false));
        configuration
            .put(PROJECT_COUNT_SUB_UNIT_LEADERBOARD, new ChartDisplaySettings(true, false));
        configuration
            .put(FUNDING_PERSON_LEADERBOARD, new ChartDisplaySettings(true, false));
        configuration
            .put(FUNDING_SUB_UNIT_LEADERBOARD, new ChartDisplaySettings(true, false));
    }

    protected void setDigitalLibraryConfigurationSpecificDefaultFields(
        Map<String, ChartDisplaySettings> configuration) {
        configuration
            .put("thesisCountTotal", new ChartDisplaySettings(true, false));
        configuration
            .put("thesisCountByYear", new ChartDisplaySettings(true, false));
        configuration
            .put("thesisTypeByYear", new ChartDisplaySettings(true, false));
        configuration
            .put("thesisTypeRatio", new ChartDisplaySettings(true, false));
        configuration
            .put("thesisViewCountTotal", new ChartDisplaySettings(true, false));
        configuration
            .put("thesisViewCountByMonth", new ChartDisplaySettings(true, false));
        configuration
            .put("thesisViewCountByCountry", new ChartDisplaySettings(true, true));
        configuration
            .put("thesisDownloadCountTotal", new ChartDisplaySettings(true, false));
        configuration
            .put("thesisDownloadCountByMonth", new ChartDisplaySettings(true, false));
        configuration
            .put("thesisDownloadCountByCountry", new ChartDisplaySettings(true, true));
        configuration
            .put("viewCountThesisLeaderboard", new ChartDisplaySettings(true, false));
        configuration
            .put("downloadCountThesisLeaderboard", new ChartDisplaySettings(true, false));
    }

    protected void setPersonConfigurationSpecificDefaultFields(
        Map<String, ChartDisplaySettings> configuration) {
        setProjectConfigurationDefaultFields(configuration);
    }

    protected void setProjectConfigurationDefaultFields(
        Map<String, ChartDisplaySettings> configuration) {
        configuration
            .put(PROJECT_COUNT_TOTAL, new ChartDisplaySettings(true, false));
        configuration
            .put(PROJECT_COUNT_BY_YEAR, new ChartDisplaySettings(true, false));
        configuration
            .put(FUNDING_TOTAL, new ChartDisplaySettings(true, false));
        configuration
            .put(FUNDING_BY_YEAR, new ChartDisplaySettings(true, false));
    }

    protected void setProjectConfigurationFields(Map<String, ChartDisplaySettings> configuration,
                                                 ChartDisplaySettings projectCountTotal,
                                                 ChartDisplaySettings projectCountByYear) {
        // Clients that predate the projects charts send no value; keep what is stored instead.
        if (Objects.nonNull(projectCountTotal)) {
            configuration.put(PROJECT_COUNT_TOTAL, projectCountTotal);
        }
        if (Objects.nonNull(projectCountByYear)) {
            configuration.put(PROJECT_COUNT_BY_YEAR, projectCountByYear);
        }
    }

    protected void setFundingConfigurationFields(Map<String, ChartDisplaySettings> configuration,
                                                 ChartDisplaySettings fundingTotal,
                                                 ChartDisplaySettings fundingByYear) {
        if (Objects.nonNull(fundingTotal)) {
            configuration.put(FUNDING_TOTAL, fundingTotal);
        }
        if (Objects.nonNull(fundingByYear)) {
            configuration.put(FUNDING_BY_YEAR, fundingByYear);
        }
    }

    protected void setProjectLeaderboardConfigurationFields(
        Map<String, ChartDisplaySettings> configuration,
        ChartDisplaySettings personLeaderboard,
        ChartDisplaySettings subUnitLeaderboard) {
        if (Objects.nonNull(personLeaderboard)) {
            configuration.put(PROJECT_COUNT_PERSON_LEADERBOARD, personLeaderboard);
        }
        if (Objects.nonNull(subUnitLeaderboard)) {
            configuration.put(PROJECT_COUNT_SUB_UNIT_LEADERBOARD, subUnitLeaderboard);
        }
    }

    protected void setFundingLeaderboardConfigurationFields(
        Map<String, ChartDisplaySettings> configuration,
        ChartDisplaySettings personLeaderboard,
        ChartDisplaySettings subUnitLeaderboard) {
        if (Objects.nonNull(personLeaderboard)) {
            configuration.put(FUNDING_PERSON_LEADERBOARD, personLeaderboard);
        }
        if (Objects.nonNull(subUnitLeaderboard)) {
            configuration.put(FUNDING_SUB_UNIT_LEADERBOARD, subUnitLeaderboard);
        }
    }

    /**
     * Configurations saved before a chart existed have no entry for it, so it falls back to
     * being displayed.
     */
    protected ChartDisplaySettings getSavedChartSetting(
        Map<String, ChartDisplaySettings> configuration, String chartKey) {
        var setting = configuration.get(chartKey);
        return Objects.nonNull(setting) ? setting : new ChartDisplaySettings(true, false);
    }

    protected void setDocumentConfigurationSpecificDefaultFields(
        Map<String, ChartDisplaySettings> configuration) {
        configuration
            .put("viewCountTotal", new ChartDisplaySettings(true, false));
        configuration
            .put("viewCountByMonth", new ChartDisplaySettings(true, false));
        configuration
            .put("downloadCountTotal", new ChartDisplaySettings(true, false));
        configuration
            .put("downloadCountByMonth", new ChartDisplaySettings(true, false));
        configuration
            .put("viewCountByCountry", new ChartDisplaySettings(true, true));
        configuration
            .put("downloadCountByCountry", new ChartDisplaySettings(true, true));
    }

    protected ChartDisplaySettings createChartSetting(
        List<ChartsDisplayConfiguration> configurations,
        String chartKey,
        Function<ChartsDisplayConfiguration, Map<String, ChartDisplaySettings>> settingsExtractor) {

        // A key can be missing (saved before the chart existed) or hold null (saved by a client
        // that did not send it); both fall back to displayed.
        var settings = configurations.stream()
            .map(conf -> settingsExtractor.apply(conf).get(chartKey))
            .map(setting -> Objects.nonNull(setting) ? setting :
                new ChartDisplaySettings(true, true))
            .toList();

        boolean display = settings.stream()
            .anyMatch(setting -> Boolean.TRUE.equals(setting.getDisplay()));

        boolean spanWholeRow = settings.stream()
            .anyMatch(setting -> Boolean.TRUE.equals(setting.getSpanWholeRow()));

        return new ChartDisplaySettings(display, spanWholeRow);
    }

    protected BaseChartDisplaySettingsDTO deduceBaseConfigurationFormMultipleSources(
        List<ChartsDisplayConfiguration> configurations,
        Function<ChartsDisplayConfiguration, Map<String, ChartDisplaySettings>> settingsExtractor) {
        return new BaseChartDisplaySettingsDTO(
            createChartSetting(configurations, "publicationCountTotal", settingsExtractor),
            createChartSetting(configurations, "publicationCountByYear", settingsExtractor),
            createChartSetting(configurations, "publicationTypeByYear", settingsExtractor),
            createChartSetting(configurations, "publicationCategoryByYear", settingsExtractor),
            createChartSetting(configurations, "publicationTypeRatio", settingsExtractor),
            createChartSetting(configurations, "publicationCategoryRatio", settingsExtractor),
            createChartSetting(configurations, "citationCountTotal", settingsExtractor),
            createChartSetting(configurations, "citationCountByYear", settingsExtractor),
            createChartSetting(configurations, "viewCountTotal", settingsExtractor),
            createChartSetting(configurations, "viewCountByMonth", settingsExtractor),
            createChartSetting(configurations, "viewCountByCountry", settingsExtractor)
        );
    }

    @Override
    public FullChartDisplaySettingsDTO getSavedConfigurationForOU(Integer organisationUnitId) {
        var savedConfiguration =
            chartsDisplayConfigurationRepository.getConfigurationForInstitution(organisationUnitId);

        ChartsDisplayConfiguration configuration;
        if (savedConfiguration.isPresent()) {
            configuration = savedConfiguration.get();
        } else {
            configuration = new ChartsDisplayConfiguration();
            setDefaultConfigurationValues(configuration.getPersonChartDisplaySettings());
            setPersonConfigurationSpecificDefaultFields(
                configuration.getPersonChartDisplaySettings());

            setDefaultConfigurationValues(configuration.getOuChartDisplaySettings());
            setOUConfigurationSpecificDefaultFields(configuration.getOuChartDisplaySettings());

            setDocumentConfigurationSpecificDefaultFields(
                configuration.getDocumentChartDisplaySettings());
        }

        var response = new FullChartDisplaySettingsDTO();
        var personSettings = configuration.getPersonChartDisplaySettings();
        response.setPersonChartDisplaySettings(new PersonChartDisplaySettingsDTO(
            personSettings.get("publicationCountTotal"),
            personSettings.get("publicationCountByYear"),
            personSettings.get("publicationTypeByYear"),
            personSettings.get("publicationCategoryByYear"),
            personSettings.get("publicationTypeRatio"),
            personSettings.get("publicationCategoryRatio"),
            personSettings.get("citationCountTotal"),
            personSettings.get("citationCountByYear"),
            personSettings.get("viewCountTotal"),
            personSettings.get("viewCountByMonth"),
            personSettings.get("viewCountByCountry")
        ));
        response.getPersonChartDisplaySettings()
            .setProjectCountTotal(getSavedChartSetting(personSettings, PROJECT_COUNT_TOTAL));
        response.getPersonChartDisplaySettings()
            .setProjectCountByYear(getSavedChartSetting(personSettings, PROJECT_COUNT_BY_YEAR));
        response.getPersonChartDisplaySettings()
            .setFundingTotal(getSavedChartSetting(personSettings, FUNDING_TOTAL));
        response.getPersonChartDisplaySettings()
            .setFundingByYear(getSavedChartSetting(personSettings, FUNDING_BY_YEAR));

        var ouSettings = configuration.getOuChartDisplaySettings();
        response.setOuChartDisplaySettings(new OUChartDisplaySettingsDTO(
            ouSettings.get("publicationCountTotal"),
            ouSettings.get("publicationCountByYear"),
            ouSettings.get("publicationTypeByYear"),
            ouSettings.get("publicationCategoryByYear"),
            ouSettings.get("publicationTypeRatio"),
            ouSettings.get("publicationCategoryRatio"),
            ouSettings.get("citationCountTotal"),
            ouSettings.get("citationCountByYear"),
            ouSettings.get("viewCountTotal"),
            ouSettings.get("viewCountByMonth"),
            ouSettings.get("viewCountByCountry"),
            ouSettings.get("publicationCountPersonLeaderboard"),
            ouSettings.get("publicationCountSubUnitLeaderboard"),
            ouSettings.get("citationCountPersonLeaderboard"),
            ouSettings.get("citationCountSubUnitLeaderboard"),
            ouSettings.get("assessmentPointCountPersonLeaderboard"),
            ouSettings.get("assessmentPointCountSubUnitLeaderboard"),
            ouSettings.get("viewCountPersonLeaderboard"),
            ouSettings.get("viewCountDocumentLeaderboard"),
            ouSettings.get("downloadCountDocumentLeaderboard"),
            ouSettings.get("citationCountDocumentLeaderboard")
        ));
        response.getOuChartDisplaySettings()
            .setProjectCountTotal(getSavedChartSetting(ouSettings, PROJECT_COUNT_TOTAL));
        response.getOuChartDisplaySettings()
            .setProjectCountByYear(getSavedChartSetting(ouSettings, PROJECT_COUNT_BY_YEAR));
        response.getOuChartDisplaySettings()
            .setFundingTotal(getSavedChartSetting(ouSettings, FUNDING_TOTAL));
        response.getOuChartDisplaySettings()
            .setFundingByYear(getSavedChartSetting(ouSettings, FUNDING_BY_YEAR));
        response.getOuChartDisplaySettings().setProjectCountPersonLeaderboard(
            getSavedChartSetting(ouSettings, PROJECT_COUNT_PERSON_LEADERBOARD));
        response.getOuChartDisplaySettings().setProjectCountSubUnitLeaderboard(
            getSavedChartSetting(ouSettings, PROJECT_COUNT_SUB_UNIT_LEADERBOARD));
        response.getOuChartDisplaySettings().setFundingPersonLeaderboard(
            getSavedChartSetting(ouSettings, FUNDING_PERSON_LEADERBOARD));
        response.getOuChartDisplaySettings().setFundingSubUnitLeaderboard(
            getSavedChartSetting(ouSettings, FUNDING_SUB_UNIT_LEADERBOARD));

        var documentSettings = configuration.getDocumentChartDisplaySettings();
        response.setDocumentChartDisplaySettings(new DocumentChartDisplaySettingsDTO(
            documentSettings.get("viewCountTotal"),
            documentSettings.get("viewCountByMonth"),
            documentSettings.get("downloadCountTotal"),
            documentSettings.get("downloadCountByMonth"),
            documentSettings.get("viewCountByCountry"),
            documentSettings.get("downloadCountByCountry")
        ));

        var digitalLibrarySettings = configuration.getDigitalLibraryChartDisplaySettings();
        response.setDigitalLibraryChartDisplaySettings(new DigitalLibraryChartDisplaySettingsDTO(
            digitalLibrarySettings.get("thesisCountTotal"),
            digitalLibrarySettings.get("thesisCountByYear"),
            digitalLibrarySettings.get("thesisTypeByYear"),
            digitalLibrarySettings.get("thesisTypeRatio"),
            digitalLibrarySettings.get("thesisViewCountTotal"),
            digitalLibrarySettings.get("thesisViewCountByMonth"),
            digitalLibrarySettings.get("thesisViewCountByCountry"),
            digitalLibrarySettings.get("thesisDownloadCountTotal"),
            digitalLibrarySettings.get("thesisDownloadCountByMonth"),
            digitalLibrarySettings.get("thesisDownloadCountByCountry"),
            digitalLibrarySettings.get("viewCountThesisLeaderboard"),
            digitalLibrarySettings.get("downloadCountThesisLeaderboard")
        ));

        return response;
    }

    protected ChartsDisplayConfiguration createNewConfiguration(Integer institutionId) {
        var configuration = new ChartsDisplayConfiguration();
        configuration.setOrganisationUnit(
            organisationUnitService.findOrganisationUnitById(institutionId));

        return configuration;
    }
}
