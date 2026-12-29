package rs.teslaris.exporter.service.impl;

import java.time.Instant;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.indexrepository.DocumentPublicationIndexRepository;
import rs.teslaris.core.indexrepository.EventIndexRepository;
import rs.teslaris.core.indexrepository.OrganisationUnitIndexRepository;
import rs.teslaris.core.indexrepository.PersonIndexRepository;
import rs.teslaris.core.repository.commontypes.ResearchAreaRepository;
import rs.teslaris.core.revision.QualityScopeResolver;
import rs.teslaris.core.service.interfaces.document.PublicationSeriesLookupService;
import rs.teslaris.core.util.language.LanguageAbbreviations;
import rs.teslaris.core.util.search.StringUtil;
import rs.teslaris.exporter.dto.CommonExportFailureDTO;
import rs.teslaris.exporter.dto.CommonExportStateDTO;
import rs.teslaris.exporter.model.common.CommonExportFailure;
import rs.teslaris.exporter.model.common.CommonExportState;
import rs.teslaris.exporter.model.common.CommonExportStatus;
import rs.teslaris.exporter.model.common.ExportPublicationType;
import rs.teslaris.exporter.repository.CommonExportStateRepository;
import rs.teslaris.exporter.service.interfaces.CommonExportStateService;

@Service
@RequiredArgsConstructor
@Traceable
@Slf4j
public class CommonExportStateServiceImpl implements CommonExportStateService {

    private static final List<String> ENTITY_TYPES = Stream.concat(
        Stream.of("PERSON", "ORGANISATION_UNIT", "PROJECT", "FUNDING", "RESEARCH_AREA",
            "CONFERENCE", "EXHIBITION", "COURSE", "OTHER_EVENT"),
        Arrays.stream(ExportPublicationType.values()).map(Enum::name)
    ).toList();

    private final CommonExportStateRepository commonExportStateRepository;

    private final PersonIndexRepository personIndexRepository;

    private final OrganisationUnitIndexRepository organisationUnitIndexRepository;

    private final EventIndexRepository eventIndexRepository;

    private final DocumentPublicationIndexRepository documentPublicationIndexRepository;

    private final PublicationSeriesLookupService publicationSeriesLookupService;

    private final ResearchAreaRepository researchAreaRepository;

    private final List<QualityScopeResolver> qualityScopeResolvers;


    @Override
    public List<CommonExportStateDTO> getExportStates() {
        var states = commonExportStateRepository.findAllWithoutFailures().stream()
            .collect(Collectors.toMap(CommonExportState::getEntityType, Function.identity()));

        return ENTITY_TYPES.stream()
            .map(entityType -> toDTO(entityType,
                states.getOrDefault(entityType, new CommonExportState())))
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CommonExportFailureDTO> getExportFailures(String entityType, Pageable pageable) {
        var failures = commonExportStateRepository.findByEntityType(entityType)
            .map(CommonExportState::getFailures)
            .orElseGet(List::of);

        var content = failures.stream()
            .skip(pageable.getOffset())
            .limit(pageable.getPageSize())
            .map(failure -> toDTO(entityType, failure))
            .toList();

        return new PageImpl<>(content, pageable, failures.size());
    }

    private CommonExportStateDTO toDTO(String entityType, CommonExportState state) {
        return new CommonExportStateDTO(
            entityType,
            Objects.requireNonNullElse(state.getStatus(), CommonExportStatus.NEVER_RUN),
            toInstant(state.getStartedAt()),
            toInstant(state.getFinishedAt()),
            toInstant(state.getLastSuccessfulRun()),
            state.isFullExport(),
            state.getExportedCount(),
            state.getFailedCount(),
            state.getRunError()
        );
    }

    private CommonExportFailureDTO toDTO(String entityType, CommonExportFailure failure) {
        var name = findName(entityType, failure.getDatabaseId());

        return new CommonExportFailureDTO(
            failure.getDatabaseId(),
            name.map(EntityName::sr).orElse(null),
            name.map(EntityName::other).orElse(null),
            failure.getReason(),
            toInstant(failure.getFailingSince())
        );
    }

    private Instant toInstant(Date date) {
        return Objects.nonNull(date) ? date.toInstant() : null;
    }

    private Optional<EntityName> findName(String entityType, Integer databaseId) {
        try {
            return switch (entityType) {
                case "PERSON" -> personIndexRepository.findByDatabaseId(databaseId)
                    .map(index -> new EntityName(index.getName(), index.getName()));
                case "ORGANISATION_UNIT" ->
                    organisationUnitIndexRepository.findOrganisationUnitIndexByDatabaseId(
                            databaseId)
                        .map(index -> new EntityName(index.getNameSr(), index.getNameOther()));
                case "CONFERENCE", "EXHIBITION", "COURSE", "OTHER_EVENT" ->
                    eventIndexRepository.findByDatabaseId(databaseId)
                        .map(index -> new EntityName(index.getNameSr(), index.getNameOther()));
                case "PROJECT", "FUNDING" -> qualityScopeResolvers.stream()
                    .filter(resolver -> entityType.equals(resolver.entityType()))
                    .findFirst()
                    .flatMap(resolver -> resolver.resolve(databaseId))
                    .map(scope -> new EntityName(scope.entityNameSr(), scope.entityNameOther()));
                case "RESEARCH_AREA" -> researchAreaRepository.findById(databaseId)
                    .map(area -> new EntityName(
                        StringUtil.getStringContent(area.getName(), LanguageAbbreviations.SERBIAN),
                        StringUtil.getStringContent(area.getName(),
                            LanguageAbbreviations.ENGLISH)));
                case "JOURNAL", "BOOK_SERIES" -> Optional.ofNullable(
                        publicationSeriesLookupService.getPublicationSeriesIndex(databaseId))
                    .map(index -> new EntityName(index.getTitleSr(), index.getTitleOther()));
                default -> documentPublicationIndexRepository
                    .findDocumentPublicationIndexByDatabaseId(databaseId)
                    .map(index -> new EntityName(index.getTitleSr(), index.getTitleOther()));
            };
        } catch (Exception e) {
            log.warn("Unable to read the name of {} with ID {}. Reason: {}", entityType,
                databaseId, e.getMessage());
            return Optional.empty();
        }
    }

    private record EntityName(String sr, String other) {
    }
}
