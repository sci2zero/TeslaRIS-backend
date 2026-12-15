package rs.teslaris.revisioner.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.util.ReflectionTestUtils;
import rs.teslaris.core.util.exceptionhandling.exception.FixatorPipelineAlreadyExistsException;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.core.util.exceptionhandling.exception.TypeNotAllowedException;
import rs.teslaris.core.util.migration.MigrationEntityTypeCatalog;
import rs.teslaris.revisioner.dto.DataQualityFixatorPipelineDTO;
import rs.teslaris.revisioner.model.fixator.DataQualityFixatorPipeline;
import rs.teslaris.revisioner.repository.DataQualityFixatorPipelineRepository;
import rs.teslaris.revisioner.service.impl.DataQualityFixatorServiceImpl;
import rs.teslaris.revisioner.util.dataquality.DataQualityAssessmentConfigurationLoader;
import rs.teslaris.revisioner.util.fixators.DataQualityFixatorConfigurationLoader;
import rs.teslaris.revisioner.util.fixators.DataQualityFixatorConfigurationLoader.FixatorPipeline;
import rs.teslaris.revisioner.util.fixators.DataQualityFixatorRegistry;

@SpringBootTest
public class DataQualityFixatorServiceTest {

    private static final String PROFILE = "ptcris";

    @Mock
    private DataQualityFixatorPipelineRepository dataQualityFixatorPipelineRepository;

    @Mock
    private DataQualityFixatorRegistry dataQualityFixatorRegistry;

    @Mock
    private MigrationEntityTypeCatalog migrationEntityTypeCatalog;

    @InjectMocks
    private DataQualityFixatorServiceImpl dataQualityFixatorService;

    private DataQualityFixatorPipeline pipeline(String name, int version) {
        var pipeline = new DataQualityFixatorPipeline();
        pipeline.setPipelineName(name);
        pipeline.setProfileName(PROFILE);
        pipeline.setVersion(version);
        pipeline.setMatchedRemarkKeys(List.of("titleTooLong"));
        pipeline.setExplicitlySkippedRemarkKeys(List.of("noIdentifierPresent"));
        pipeline.setAppliedFixators(List.of());
        pipeline.setCreateVersionOnEveryStep(false);

        return pipeline;
    }

    private FixatorPipeline configured(String name, int version) {
        return new FixatorPipeline(name, PROFILE, version, List.of("titleTooLong"),
            List.of("noIdentifierPresent"), List.of(), true, false, null, List.of());
    }

    private DataQualityFixatorPipelineDTO dto(String name, Integer version, String profileName,
                                              List<String> remarkKeys,
                                              List<String> appliedFixators) {
        return new DataQualityFixatorPipelineDTO(name, profileName, version, remarkKeys,
            List.of("noIdentifierPresent"), appliedFixators, false, false, null, List.of());
    }

    @Test
    public void shouldLeaveOutPipelineWhoseProfileLeftTheConfiguration() {
        var configured = pipeline("titles", 1);
        var floating = pipeline("orphans", 1);
        floating.setProfileName("goneProfile");

        when(dataQualityFixatorPipelineRepository.findAllByOrderByPipelineNameAsc()).thenReturn(
            List.of(floating, configured));

        List<DataQualityFixatorPipelineDTO> result;

        try (var profiles = mockStatic(DataQualityAssessmentConfigurationLoader.class)) {
            profiles.when(DataQualityAssessmentConfigurationLoader::listAvailableProfiles)
                .thenReturn(Set.of(PROFILE));

            result = dataQualityFixatorService.listPipelines();
        }

        assertEquals(1, result.size());
        assertEquals("titles", result.getFirst().pipelineName());
    }

    @Test
    public void shouldSeedPipelineThatIsNotPersistedYet() {
        var configuredPipeline = configured("titles", 3);

        when(dataQualityFixatorPipelineRepository.findByPipelineName("titles")).thenReturn(
            Optional.empty());

        try (var loader = mockStatic(DataQualityFixatorConfigurationLoader.class)) {
            loader.when(DataQualityFixatorConfigurationLoader::listPipelines)
                .thenReturn(List.of(configuredPipeline));

            dataQualityFixatorService.synchroniseWithConfiguration();
        }

        var captor = ArgumentCaptor.forClass(DataQualityFixatorPipeline.class);
        verify(dataQualityFixatorPipelineRepository).save(captor.capture());

        assertEquals("titles", captor.getValue().getPipelineName());
        assertEquals(3, captor.getValue().getVersion());
        assertEquals(PROFILE, captor.getValue().getProfileName());
        assertEquals(List.of("titleTooLong"), captor.getValue().getMatchedRemarkKeys());
        assertEquals(List.of("noIdentifierPresent"),
            captor.getValue().getExplicitlySkippedRemarkKeys());
    }

    @Test
    public void shouldSeedPipelineWithoutSkippedRemarkKeysAsEmptyList() {
        var configuredPipeline =
            new FixatorPipeline("titles", PROFILE, 1, List.of("titleTooLong"), null, List.of(),
                false, false, null, List.of());

        when(dataQualityFixatorPipelineRepository.findByPipelineName("titles")).thenReturn(
            Optional.empty());

        try (var loader = mockStatic(DataQualityFixatorConfigurationLoader.class)) {
            loader.when(DataQualityFixatorConfigurationLoader::listPipelines)
                .thenReturn(List.of(configuredPipeline));

            dataQualityFixatorService.synchroniseWithConfiguration();
        }

        var captor = ArgumentCaptor.forClass(DataQualityFixatorPipeline.class);
        verify(dataQualityFixatorPipelineRepository).save(captor.capture());

        assertEquals(List.of(), captor.getValue().getExplicitlySkippedRemarkKeys());
    }

    @Test
    public void shouldOverwritePersistedPipelineOnlyWithGreaterConfiguredVersion() {
        var persistedPipeline = pipeline("titles", 4);

        when(dataQualityFixatorPipelineRepository.findByPipelineName("titles")).thenReturn(
            Optional.of(persistedPipeline));

        try (var loader = mockStatic(DataQualityFixatorConfigurationLoader.class)) {
            loader.when(DataQualityFixatorConfigurationLoader::listPipelines)
                .thenReturn(List.of(configured("titles", 5)));

            dataQualityFixatorService.synchroniseWithConfiguration();
        }

        verify(dataQualityFixatorPipelineRepository).save(persistedPipeline);
        assertEquals(5, persistedPipeline.getVersion());
    }

    @Test
    public void shouldFillInMissingProfileEvenWhenConfiguredVersionIsNotGreater() {
        var persistedPipeline = pipeline("titles", 9);
        persistedPipeline.setProfileName(null);

        when(dataQualityFixatorPipelineRepository.findByPipelineName("titles")).thenReturn(
            Optional.of(persistedPipeline));

        try (var loader = mockStatic(DataQualityFixatorConfigurationLoader.class)) {
            loader.when(DataQualityFixatorConfigurationLoader::listPipelines)
                .thenReturn(List.of(configured("titles", 5)));

            dataQualityFixatorService.synchroniseWithConfiguration();
        }

        verify(dataQualityFixatorPipelineRepository).save(persistedPipeline);

        assertEquals(PROFILE, persistedPipeline.getProfileName());
        assertEquals(9, persistedPipeline.getVersion());
    }

    @Test
    public void shouldNotTouchPersistedPipelineWhenConfiguredVersionIsNotGreater() {
        var persistedPipeline = pipeline("titles", 5);

        when(dataQualityFixatorPipelineRepository.findByPipelineName("titles")).thenReturn(
            Optional.of(persistedPipeline));

        try (var loader = mockStatic(DataQualityFixatorConfigurationLoader.class)) {
            loader.when(DataQualityFixatorConfigurationLoader::listPipelines)
                .thenReturn(List.of(configured("titles", 5)));

            dataQualityFixatorService.synchroniseWithConfiguration();
        }

        verify(dataQualityFixatorPipelineRepository, never()).save(any());
        assertEquals(5, persistedPipeline.getVersion());
    }

    @Test
    public void shouldSkipConfiguredPipelineWithoutName() {
        try (var loader = mockStatic(DataQualityFixatorConfigurationLoader.class)) {
            loader.when(DataQualityFixatorConfigurationLoader::listPipelines)
                .thenReturn(List.of(configured("", 1)));

            dataQualityFixatorService.synchroniseWithConfiguration();
        }

        verify(dataQualityFixatorPipelineRepository, never()).save(any());
    }

    @Test
    public void shouldBumpVersionOnUpdateAndRewriteConfigurationFile() {
        var persistedPipeline = pipeline("titles", 7);

        when(dataQualityFixatorPipelineRepository.findByPipelineName("titles")).thenReturn(
            Optional.of(persistedPipeline));
        when(dataQualityFixatorPipelineRepository.save(any())).thenAnswer(
            invocation -> invocation.getArgument(0));
        when(dataQualityFixatorPipelineRepository.findAllByOrderByPipelineNameAsc()).thenReturn(
            List.of(persistedPipeline));

        DataQualityFixatorPipelineDTO result;

        try (var loader = mockStatic(DataQualityFixatorConfigurationLoader.class);
             var profiles = mockStatic(DataQualityAssessmentConfigurationLoader.class)) {
            profiles.when(DataQualityAssessmentConfigurationLoader::listAvailableProfiles)
                .thenReturn(Set.of(PROFILE));

            result = dataQualityFixatorService.updatePipeline("titles",
                dto("titles", 1, PROFILE, List.of("titleTooShort"), List.of()));

            loader.verify(() -> DataQualityFixatorConfigurationLoader.persistConfiguration(any()));
        }

        assertEquals(8, result.version());
        assertEquals(List.of("titleTooShort"), result.matchedRemarkKeys());
        assertEquals(List.of("noIdentifierPresent"), result.explicitlySkippedRemarkKeys());
    }

    @Test
    public void shouldAcceptPipelineWithoutSkippedRemarkKeys() {
        when(dataQualityFixatorPipelineRepository.findByPipelineName("titles")).thenReturn(
            Optional.empty());
        when(dataQualityFixatorPipelineRepository.save(any())).thenAnswer(
            invocation -> invocation.getArgument(0));
        when(dataQualityFixatorPipelineRepository.findAllByOrderByPipelineNameAsc()).thenReturn(
            List.of());

        DataQualityFixatorPipelineDTO result;

        try (var loader = mockStatic(DataQualityFixatorConfigurationLoader.class);
             var profiles = mockStatic(DataQualityAssessmentConfigurationLoader.class)) {
            profiles.when(DataQualityAssessmentConfigurationLoader::listAvailableProfiles)
                .thenReturn(Set.of(PROFILE));

            result = dataQualityFixatorService.createPipeline(
                new DataQualityFixatorPipelineDTO("titles", PROFILE, null,
                    List.of("titleTooLong"), null, List.of(), false, false, null, List.of()));
        }

        assertEquals(List.of(), result.explicitlySkippedRemarkKeys());
    }

    @Test
    public void shouldStartNewPipelineAtVersionOne() {
        when(dataQualityFixatorPipelineRepository.findByPipelineName("titles")).thenReturn(
            Optional.empty());
        when(dataQualityFixatorPipelineRepository.save(any())).thenAnswer(
            invocation -> invocation.getArgument(0));
        when(dataQualityFixatorPipelineRepository.findAllByOrderByPipelineNameAsc()).thenReturn(
            List.of());

        DataQualityFixatorPipelineDTO result;

        try (var loader = mockStatic(DataQualityFixatorConfigurationLoader.class);
             var profiles = mockStatic(DataQualityAssessmentConfigurationLoader.class)) {
            profiles.when(DataQualityAssessmentConfigurationLoader::listAvailableProfiles)
                .thenReturn(Set.of(PROFILE));

            result = dataQualityFixatorService.createPipeline(
                dto("titles", 99, PROFILE, List.of(), List.of()));

            loader.verify(() -> DataQualityFixatorConfigurationLoader.persistConfiguration(any()));
        }

        assertEquals(1, result.version());
    }

    @Test
    public void shouldThrowWhenCreatingPipelineWithTakenMigrationOrder() {
        when(dataQualityFixatorPipelineRepository.findByPipelineName("titles")).thenReturn(
            Optional.empty());
        when(dataQualityFixatorPipelineRepository.existsByMigrationOrderAndPipelineNameNot(2,
            "titles")).thenReturn(true);

        try (var profiles = mockStatic(DataQualityAssessmentConfigurationLoader.class)) {
            profiles.when(DataQualityAssessmentConfigurationLoader::listAvailableProfiles)
                .thenReturn(Set.of(PROFILE));

            assertThrows(FixatorPipelineAlreadyExistsException.class,
                () -> dataQualityFixatorService.createPipeline(
                    new DataQualityFixatorPipelineDTO("titles", PROFILE, null,
                        List.of("titleTooLong"), null, List.of(), false, true, 2, List.of())));
        }

        verify(dataQualityFixatorPipelineRepository, never()).save(any());
    }

    @Test
    public void shouldKeepTheMigrationOrderOfThePipelineBeingUpdated() {
        var existing = pipeline("titles", 1);
        existing.setMigrationOrder(2);

        when(dataQualityFixatorPipelineRepository.findByPipelineName("titles")).thenReturn(
            Optional.of(existing));
        when(dataQualityFixatorPipelineRepository.existsByMigrationOrderAndPipelineNameNot(2,
            "titles")).thenReturn(false);
        when(dataQualityFixatorPipelineRepository.save(any())).thenAnswer(
            invocation -> invocation.getArgument(0));

        DataQualityFixatorPipelineDTO result;

        try (var loader = mockStatic(DataQualityFixatorConfigurationLoader.class);
             var profiles = mockStatic(DataQualityAssessmentConfigurationLoader.class)) {
            profiles.when(DataQualityAssessmentConfigurationLoader::listAvailableProfiles)
                .thenReturn(Set.of(PROFILE));

            result = dataQualityFixatorService.updatePipeline("titles",
                new DataQualityFixatorPipelineDTO("titles", PROFILE, null,
                    List.of("titleTooLong"), null, List.of(), false, true, 2, List.of()));
        }

        assertEquals(2, result.migrationOrder());
    }

    @Test
    public void shouldGiveAMandatoryPipelineWithoutOrderTheNextOrder() {
        var highest = pipeline("cleanup", 1);
        highest.setMigrationOrder(4);

        when(dataQualityFixatorPipelineRepository.findByPipelineName("titles")).thenReturn(
            Optional.empty());
        when(dataQualityFixatorPipelineRepository
            .findTopByMigrationOrderNotNullOrderByMigrationOrderDesc())
            .thenReturn(Optional.of(highest));
        when(dataQualityFixatorPipelineRepository.save(any())).thenAnswer(
            invocation -> invocation.getArgument(0));

        DataQualityFixatorPipelineDTO result;

        try (var loader = mockStatic(DataQualityFixatorConfigurationLoader.class);
             var profiles = mockStatic(DataQualityAssessmentConfigurationLoader.class)) {
            profiles.when(DataQualityAssessmentConfigurationLoader::listAvailableProfiles)
                .thenReturn(Set.of(PROFILE));

            result = dataQualityFixatorService.createPipeline(
                new DataQualityFixatorPipelineDTO("titles", PROFILE, null,
                    List.of("titleTooLong"), null, List.of(), false, true, null, List.of()));
        }

        assertEquals(true, result.isMandatoryAfterMigration());
        assertEquals(5, result.migrationOrder());
    }

    @Test
    public void shouldKeepTheOrderOfAPipelineTurnedOffAfterMigration() {
        var existing = pipeline("titles", 1);
        existing.setIsMandatoryAfterMigration(true);
        existing.setMigrationOrder(3);

        when(dataQualityFixatorPipelineRepository.findByPipelineName("titles")).thenReturn(
            Optional.of(existing));
        when(dataQualityFixatorPipelineRepository.save(any())).thenAnswer(
            invocation -> invocation.getArgument(0));

        DataQualityFixatorPipelineDTO result;

        try (var loader = mockStatic(DataQualityFixatorConfigurationLoader.class);
             var profiles = mockStatic(DataQualityAssessmentConfigurationLoader.class)) {
            profiles.when(DataQualityAssessmentConfigurationLoader::listAvailableProfiles)
                .thenReturn(Set.of(PROFILE));

            result = dataQualityFixatorService.updatePipeline("titles",
                new DataQualityFixatorPipelineDTO("titles", PROFILE, null,
                    List.of("titleTooLong"), null, List.of(), false, false, 3, List.of()));
        }

        assertEquals(false, result.isMandatoryAfterMigration());
        assertEquals(3, result.migrationOrder());
    }

    @Test
    public void shouldThrowWhenCreatingPipelineWithTakenName() {
        when(dataQualityFixatorPipelineRepository.findByPipelineName("titles")).thenReturn(
            Optional.of(pipeline("titles", 1)));

        assertThrows(FixatorPipelineAlreadyExistsException.class,
            () -> dataQualityFixatorService.createPipeline(
                dto("titles", null, PROFILE, List.of(), List.of())));
    }

    @Test
    public void shouldRejectPipelineReferencingUnknownFixator() {
        when(dataQualityFixatorPipelineRepository.findByPipelineName("titles")).thenReturn(
            Optional.empty());
        when(dataQualityFixatorRegistry.exists("ghostFixator")).thenReturn(false);

        assertThrows(NotFoundException.class,
            () -> dataQualityFixatorService.createPipeline(
                dto("titles", null, PROFILE, List.of(), List.of("ghostFixator"))));
    }

    @Test
    public void shouldRejectPipelineReferencingUnknownProfile() {
        when(dataQualityFixatorPipelineRepository.findByPipelineName("titles")).thenReturn(
            Optional.empty());

        try (var profiles = mockStatic(DataQualityAssessmentConfigurationLoader.class)) {
            profiles.when(DataQualityAssessmentConfigurationLoader::listAvailableProfiles)
                .thenReturn(Set.of(PROFILE));

            assertThrows(NotFoundException.class,
                () -> dataQualityFixatorService.createPipeline(
                    dto("titles", null, "ghostProfile", List.of(), List.of())));
        }
    }

    @Test
    public void shouldThrowWhenAssertingUnknownPipelineExists() {
        when(dataQualityFixatorPipelineRepository.findByPipelineName("titles")).thenReturn(
            Optional.empty());

        assertThrows(NotFoundException.class,
            () -> dataQualityFixatorService.assertPipelineExists("titles"));
    }

    @Test
    public void shouldThrowWhenDeletingUnknownPipeline() {
        when(dataQualityFixatorPipelineRepository.findByPipelineName("titles")).thenReturn(
            Optional.empty());

        assertThrows(NotFoundException.class,
            () -> dataQualityFixatorService.deletePipeline("titles"));
    }

    @Test
    public void shouldThrowWhenCreatingPipelineWithUnknownMigratedType() {
        when(migrationEntityTypeCatalog.typeNames()).thenReturn(Set.of("DOCUMENT", "PERSON"));
        when(dataQualityFixatorPipelineRepository.findByPipelineName("titles")).thenReturn(
            Optional.empty());

        try (var profiles = mockStatic(DataQualityAssessmentConfigurationLoader.class)) {
            profiles.when(DataQualityAssessmentConfigurationLoader::listAvailableProfiles)
                .thenReturn(Set.of(PROFILE));

            assertThrows(TypeNotAllowedException.class,
                () -> dataQualityFixatorService.createPipeline(
                    new DataQualityFixatorPipelineDTO("titles", PROFILE, null,
                        List.of("titleTooLong"), null, List.of(), false, true, 2,
                        List.of("DOCUMENT", "NOT_A_TYPE"))));
        }

        verify(dataQualityFixatorPipelineRepository, never()).save(any());
    }

    @Test
    public void shouldStoreTheMigratedTypeFilter() {
        when(migrationEntityTypeCatalog.typeNames()).thenReturn(Set.of("DOCUMENT", "PERSON"));
        when(dataQualityFixatorPipelineRepository.findByPipelineName("titles")).thenReturn(
            Optional.empty());
        when(dataQualityFixatorPipelineRepository.save(any())).thenAnswer(
            invocation -> invocation.getArgument(0));

        DataQualityFixatorPipelineDTO result;

        try (var loader = mockStatic(DataQualityFixatorConfigurationLoader.class);
             var profiles = mockStatic(DataQualityAssessmentConfigurationLoader.class)) {
            profiles.when(DataQualityAssessmentConfigurationLoader::listAvailableProfiles)
                .thenReturn(Set.of(PROFILE));

            result = dataQualityFixatorService.createPipeline(
                new DataQualityFixatorPipelineDTO("titles", PROFILE, null,
                    List.of("titleTooLong"), null, List.of(), false, true, 2,
                    List.of("DOCUMENT", "PERSON")));
        }

        assertEquals(List.of("DOCUMENT", "PERSON"), result.migratedTypeFilter());
    }

    @Test
    public void shouldCopyTheMigratedTypeFilterFromTheConfiguration() {
        var configured =
            new FixatorPipeline("titles", PROFILE, 1, List.of("titleTooLong"), null, List.of(),
                false, true, 1, List.of("THESIS"));
        var pipeline = new DataQualityFixatorPipeline();

        ReflectionTestUtils.invokeMethod(dataQualityFixatorService,
            "copyInto", pipeline, configured);

        assertEquals(List.of("THESIS"), pipeline.getMigratedTypeFilter());
    }
}
