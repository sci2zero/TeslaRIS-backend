package rs.teslaris.revisioner.util;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.Nullable;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.person.InvolvementConverter;
import rs.teslaris.core.dto.commontypes.CountryDTO;
import rs.teslaris.core.dto.commontypes.GeoLocationDTO;
import rs.teslaris.core.dto.commontypes.LanguageResponseDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.commontypes.ResearchAreaHierarchyDTO;
import rs.teslaris.core.dto.document.DocumentDTO;
import rs.teslaris.core.dto.document.EventDTO;
import rs.teslaris.core.dto.document.GeneticMaterialDTO;
import rs.teslaris.core.dto.document.IntangibleProductDTO;
import rs.teslaris.core.dto.document.IntellectualPropertyDTO;
import rs.teslaris.core.dto.document.JournalPublicationResponseDTO;
import rs.teslaris.core.dto.document.MaterialProductDTO;
import rs.teslaris.core.dto.document.MonographDTO;
import rs.teslaris.core.dto.document.MonographPublicationDTO;
import rs.teslaris.core.dto.document.OrganisationUnitContributionDTO;
import rs.teslaris.core.dto.document.OtherEventDTO;
import rs.teslaris.core.dto.document.PerformanceRelatedOutputDTO;
import rs.teslaris.core.dto.document.PersonContributionDTO;
import rs.teslaris.core.dto.document.PersonDocumentContributionDTO;
import rs.teslaris.core.dto.document.PersonEventContributionDTO;
import rs.teslaris.core.dto.document.PersonPublicationSeriesContributionDTO;
import rs.teslaris.core.dto.document.ProceedingsPublicationDTO;
import rs.teslaris.core.dto.document.ProceedingsResponseDTO;
import rs.teslaris.core.dto.document.PublicationSeriesDTO;
import rs.teslaris.core.dto.document.PublisherDTO;
import rs.teslaris.core.dto.document.ThesisResponseDTO;
import rs.teslaris.core.dto.identifier.IdentifierResponseDTO;
import rs.teslaris.core.dto.institution.OrganisationUnitDTO;
import rs.teslaris.core.dto.institution.ResearchAreaDTO;
import rs.teslaris.core.dto.person.ContactDTO;
import rs.teslaris.core.dto.person.PersonNameDTO;
import rs.teslaris.core.dto.person.PersonSnapshotDTO;
import rs.teslaris.core.dto.person.involvement.EducationDTO;
import rs.teslaris.core.dto.person.involvement.EmploymentDTO;
import rs.teslaris.core.dto.person.involvement.InvolvementDTO;
import rs.teslaris.core.dto.person.involvement.MembershipDTO;
import rs.teslaris.core.dto.project.FundingQualityViewDTO;
import rs.teslaris.core.dto.project.ProjectQualityViewDTO;
import rs.teslaris.core.indexmodel.EventType;
import rs.teslaris.core.indexrepository.OrganisationUnitIndexRepository;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.document.DocumentContributionType;
import rs.teslaris.core.model.document.EventContributionType;
import rs.teslaris.core.model.document.MonographType;
import rs.teslaris.core.model.document.OtherEventType;
import rs.teslaris.core.model.person.Involvement;
import rs.teslaris.core.model.person.PersonalInfo;
import rs.teslaris.core.repository.commontypes.CountryRepository;
import rs.teslaris.core.repository.commontypes.LanguageRepository;
import rs.teslaris.core.repository.document.DocumentRepository;
import rs.teslaris.core.repository.document.PublisherRepository;
import rs.teslaris.core.repository.institution.OrganisationUnitRepository;
import rs.teslaris.core.repository.person.InvolvementRepository;
import rs.teslaris.core.repository.person.PersonRepository;
import rs.teslaris.core.revision.QualityActivityProvider;
import rs.teslaris.core.revision.QualityIdentifierField;
import rs.teslaris.core.revision.QualityUniquenessChecker;
import rs.teslaris.core.util.language.LanguageAbbreviations;
import rs.teslaris.core.util.persistence.IdentifierUtil;
import rs.teslaris.core.util.search.CollectionOperations;
import rs.teslaris.core.util.search.StringUtil;
import rs.teslaris.core.util.session.RestTemplateProvider;
import rs.teslaris.revisioner.model.qualityassessment.ConstraintEvaluationResult;
import rs.teslaris.revisioner.model.qualityassessment.DataQualityAssessment;
import rs.teslaris.revisioner.model.qualityassessment.DimensionScore;
import rs.teslaris.revisioner.model.qualityassessment.IssueSeverity;
import rs.teslaris.revisioner.model.qualityassessment.QualityDimension;
import rs.teslaris.revisioner.repository.DataQualityAssessmentRepository;
import rs.teslaris.revisioner.util.dataquality.DataQualityAssessmentConfigurationLoader;
import rs.teslaris.revisioner.util.dataquality.DataQualityAssessmentIndexer;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataQualityCalculator {

    /**
     * Targets whose issues are reported but never scored - their rules do not add to the total and
     * their failures do not deduct. Remove an entry to start scoring that target again.
     */
    private static final Set<String> NON_SCORING_TARGETS = Set.of();

    private static final String ACTIVITY_TARGET = "Activity";

    private static final List<String> ACTIVITY_TARGETS = List.of(ACTIVITY_TARGET);

    private static final String NOT_INFORMED_PLACEHOLDER = "Not Informed";

    private final Map<String, Pattern> compiledPatternCache = new ConcurrentHashMap<>();

    private final RevisionHydratorRegistry revisionHydratorRegistry;

    private final DocumentRepository documentRepository;

    private final PersonRepository personRepository;

    private final OrganisationUnitRepository organisationUnitRepository;

    private final OrganisationUnitIndexRepository organisationUnitIndexRepository;

    private final CountryRepository countryRepository;

    private final LanguageRepository languageRepository;

    private final PublisherRepository publisherRepository;

    private final RestTemplateProvider restTemplateProvider;

    private final DataQualityAssessmentIndexer dataQualityAssessmentIndexer;

    /**
     * Uniqueness checks for entity types whose repository this class may not reach.
     * A list rather than a map keeps the constructor Lombok-generated; there are two
     * beans and at most three lookups per assessment.
     */
    private final List<QualityUniquenessChecker> uniquenessCheckers;

    private final List<QualityActivityProvider> activityProviders;

    private final InvolvementRepository involvementRepository;

    private final Map<Class<?>, BiConsumer<Object, DataQualityAssessment>> assessors =
        Map.ofEntries(
            Map.entry(ThesisResponseDTO.class,
                (dto, assessment) -> assessEntity((ThesisResponseDTO) dto, assessment)),
            Map.entry(IntellectualPropertyDTO.class,
                (dto, assessment) -> assessEntity((IntellectualPropertyDTO) dto, assessment)),
            Map.entry(JournalPublicationResponseDTO.class,
                (dto, assessment) -> assessEntity((JournalPublicationResponseDTO) dto, assessment)),
            Map.entry(MonographDTO.class,
                (dto, assessment) -> assessEntity((MonographDTO) dto, assessment)),
            Map.entry(MonographPublicationDTO.class,
                (dto, assessment) -> assessEntity((MonographPublicationDTO) dto, assessment)),
            Map.entry(ProceedingsResponseDTO.class,
                (dto, assessment) -> assessEntity((ProceedingsResponseDTO) dto, assessment)),
            Map.entry(ProceedingsPublicationDTO.class,
                (dto, assessment) -> assessEntity((ProceedingsPublicationDTO) dto, assessment)),
            Map.entry(GeneticMaterialDTO.class,
                (dto, assessment) -> assessEntity((GeneticMaterialDTO) dto, assessment)),
            Map.entry(MaterialProductDTO.class,
                (dto, assessment) -> assessEntity((MaterialProductDTO) dto, assessment)),
            Map.entry(IntangibleProductDTO.class,
                (dto, assessment) -> assessEntity((IntangibleProductDTO) dto, assessment)),
            Map.entry(PerformanceRelatedOutputDTO.class,
                (dto, assessment) -> assessEntity((PerformanceRelatedOutputDTO) dto, assessment)),
            Map.entry(PersonSnapshotDTO.class,
                (dto, assessment) -> assessEntity((PersonSnapshotDTO) dto, assessment)),
            Map.entry(EventDTO.class,
                (dto, assessment) -> assessEntity((EventDTO) dto, assessment)),
            Map.entry(PublicationSeriesDTO.class,
                (dto, assessment) -> assessEntity((PublicationSeriesDTO) dto, assessment)),
            Map.entry(OrganisationUnitDTO.class,
                (dto, assessment) -> assessEntity((OrganisationUnitDTO) dto, assessment)),
            Map.entry(CountryDTO.class,
                (dto, assessment) -> assessEntity((CountryDTO) dto, assessment)),
            Map.entry(ContactDTO.class,
                (dto, assessment) -> assessEntity((ContactDTO) dto, assessment)),
            Map.entry(LanguageResponseDTO.class,
                (dto, assessment) -> assessEntity((LanguageResponseDTO) dto, assessment)),
            Map.entry(ResearchAreaDTO.class,
                (dto, assessment) -> assessEntity((ResearchAreaDTO) dto, assessment)),
            Map.entry(IdentifierResponseDTO.class,
                (dto, assessment) -> assessEntity((IdentifierResponseDTO) dto, assessment)),
            Map.entry(InvolvementDTO.class,
                (dto, assessment) -> assessEntity((InvolvementDTO) dto, assessment)),
            Map.entry(PublisherDTO.class,
                (dto, assessment) -> assessEntity((PublisherDTO) dto, assessment)),
            // Projects and fundings are assessed as core-owned projections of their snapshots -
            // their own DTOs live in a module this one may not depend on.
            Map.entry(ProjectQualityViewDTO.class,
                (dto, assessment) -> assessEntity((ProjectQualityViewDTO) dto, assessment)),
            Map.entry(FundingQualityViewDTO.class,
                (dto, assessment) -> assessEntity((FundingQualityViewDTO) dto, assessment))
        );

    /**
     * A multilingual title/name counts as present only if at least one locale entry carries a
     * real value: entries that are blank or hold the "Not Informed" placeholder (case
     * insensitive) do not count.
     */
    private static boolean hasMultilingualValue(Collection<MultilingualContentDTO> content) {
        if (!CollectionOperations.containsValues(content)) {
            return false;
        }

        return content.stream()
            .filter(Objects::nonNull)
            .map(MultilingualContentDTO::getContent)
            .anyMatch(value -> StringUtil.valueExists(value) &&
                !NOT_INFORMED_PLACEHOLDER.equalsIgnoreCase(value.trim()));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean assessDataQuality(DataQualityAssessment assessment, String json,
                                     ObjectMapper objectMapper,
                                     DataQualityAssessmentRepository repository,
                                     List<String> targetTypes) {
        Class<?> dtoClass =
            revisionHydratorRegistry.getAssessmentDtoClass(
                assessment.getRevision().getEntityType());

        try {
            Object dto = objectMapper.treeToValue(objectMapper.readTree(json), dtoClass);

            // An entity type with no assessor has nothing to score yet, and a half-built
            // assessment would be persisted with no finishedAt and then fail to index.
            if (!assessEntity(dto, assessment, targetTypes)) {
                return false;
            }

            repository.save(assessment);

            dataQualityAssessmentIndexer.index(assessment, targetTypes, dto);

            log.info(
                "Successfully completed data quality assessment that lasted {}s. revisionId={}, entityType={}, score={}, remarks={}",
                Duration.between(assessment.getStartedAt(), assessment.getFinishedAt())
                    .getSeconds(),
                assessment.getId(),
                assessment.getRevision().getEntityType(),
                assessment.getQualityScore(),
                assessment.getIssues().size()
            );

            return true;
        } catch (JsonProcessingException e) {
            log.error(
                "Failed to deserialize revision {} of type {} into DTO {}.",
                assessment.getId(),
                assessment.getRevision().getEntityType(),
                dtoClass.getName(),
                e
            );
        } catch (Exception e) {
            log.error(
                "Unexpected error while assessing data quality. revisionId={}, entityType={}, dtoClass={}",
                assessment.getId(),
                assessment.getRevision().getEntityType(),
                dtoClass.getName(),
                e
            );
        }

        return false;
    }

    private boolean assessEntity(Object dto, DataQualityAssessment assessment,
                                 List<String> targetTypes) {
        BiConsumer<Object, DataQualityAssessment> assessor = resolveAssessor(dto.getClass());

        if (Objects.isNull(assessor)) {
            log.debug(
                "No data quality assessor for DTO class {} (entityType={}, revisionId={}).",
                dto.getClass().getName(),
                assessment.getRevision().getEntityType(),
                assessment.getRevision().getId()
            );
            return false;
        }

        assessor.accept(dto, assessment);
        finishUpAssessment(assessment, targetTypes);

        return true;
    }

    @Nullable
    private BiConsumer<Object, DataQualityAssessment> resolveAssessor(Class<?> dtoClass) {
        for (var type = dtoClass; Objects.nonNull(type) && !Object.class.equals(type);
             type = type.getSuperclass()) {
            var assessor = assessors.get(type);

            if (Objects.nonNull(assessor)) {
                if (!type.equals(dtoClass)) {
                    log.debug("Assessing {} with the assessor registered for {}.",
                        dtoClass.getSimpleName(), type.getSimpleName()
                    );
                }

                return assessor;
            }
        }

        return null;
    }

    private void assessEntity(DocumentDTO dto, DataQualityAssessment assessment) {
        assessment.setQualityScore(0.0); // TODO: Update score

        if (!hasMultilingualValue(dto.getTitle())) {
            reportIssue(assessment, "titleMissing");
        } else {
            dto.getTitle().forEach(title -> {
                var value = title.getContent();

                if (!StringUtil.valueExists(value)) {
                    reportIssue(assessment, "invalidTitleFormat", value);
                    return;
                }

                var titleMaxLength = getIntConstraint(assessment, "titleTooLong", "maxLength");
                if (Objects.nonNull(titleMaxLength) && value.length() > titleMaxLength) {
                    reportIssue(assessment, "titleTooLong", value, titleMaxLength);
                }

                var titlePattern = getPatternConstraint(assessment, "invalidTitleFormat");
                if (Objects.nonNull(titlePattern) && !titlePattern.matcher(value).matches()) {
                    reportIssue(assessment, "invalidTitleFormat", value);
                }
            });
        }

        checkMultilingualMinLength(assessment, "documentDescriptionTooShort",
            dto.getDescription());

        if (!CollectionOperations.containsValues(dto.getDescription())) {
            reportIssue(assessment, "descriptionMissing");
        }

        var documentDate = FlexibleDateConverter.fromDTO(dto.getDocumentDate());
        // Parsed once for the whole record: it is the same reference date for every contributor,
        // and a date the record cannot express must not abort the assessment - the malformed
        // value is reported as an issue of its own below.
        var publicationDate = FlexibleDate.toLocalDate(documentDate);

        var containerOutput = isContainerOutput(dto);

        if (!CollectionOperations.containsValues(dto.getContributions())) {
            if (!containerOutput) {
                reportIssue(assessment, "contributorsMissing");
            }
        } else {
            boolean hasManagedPerson =
                dto.getContributions()
                    .stream()
                    .anyMatch(c -> Objects.nonNull(c.getPersonId()));

            if (!hasManagedPerson && !containerOutput) {
                reportIssue(assessment, "noManagedContributor");
            }

            dto.getContributions().forEach(
                contribution ->
                    assessEntity(contribution, assessment, null, null, publicationDate)
            );
        }

        if (!FlexibleDate.isDatePresentAndValid(documentDate)) {
            reportIssue(assessment, "documentDateMissing");
        } else if (Objects.isNull(publicationDate)) {
            reportIssue(assessment, "invalidDocumentDateFormat",
                FlexibleDate.toISOString(documentDate));
        } else {
            var documentDateMinYear =
                getIntConstraint(assessment, "documentDateBefore", "minYear");
            if (Objects.nonNull(documentDateMinYear) &&
                publicationDate.isBefore(LocalDate.of(documentDateMinYear, 1, 1))) {
                reportIssue(assessment, "documentDateBefore",
                    FlexibleDate.toISOString(documentDate), documentDateMinYear);
            }

            var documentDateMaxFutureYears =
                getIntConstraint(assessment, "documentDateTooFarInFuture", "maxFutureYears");
            if (Objects.nonNull(documentDateMaxFutureYears) &&
                publicationDate.isAfter(LocalDate.now().plusYears(documentDateMaxFutureYears))) {
                reportIssue(assessment, "documentDateTooFarInFuture",
                    FlexibleDate.toISOString(documentDate), documentDateMaxFutureYears);
            }
        }

        if (!StringUtil.valueExists(dto.getDoi())) {
            reportIssue(assessment, "noDoiPresent");
        } else {
            var doi = dto.getDoi();

            var doiMinLength = getIntConstraint(assessment, "doiTooShort", "minLength");
            if (Objects.nonNull(doiMinLength) && doi.length() < doiMinLength) {
                reportIssue(assessment, "doiTooShort", doi, doiMinLength);
            }

            var doiMaxLength = getIntConstraint(assessment, "doiTooLong", "maxLength");
            if (Objects.nonNull(doiMaxLength) && doi.length() > doiMaxLength) {
                reportIssue(assessment, "doiTooLong", doi, doiMaxLength);
            }

            var doiPattern = getPatternConstraint(assessment, "invalidDoiFormat");
            if (Objects.nonNull(doiPattern) && !doiPattern.matcher(doi).matches()) {
                reportIssue(assessment, "invalidDoiFormat", doi);
            }

            if (noneReported(assessment, "doiTooShort", "doiTooLong", "invalidDoiFormat") &&
                documentRepository.existsByDoi(doi, dto.getId())) {
                reportIssue(assessment, "duplicateDoi", doi);
            }

            if (!isResolvableDoi(doi)) {
                reportIssue(assessment, "doiNotResolvable", doi);
            }
        }

        if (!StringUtil.valueExists(dto.getHandleId())) {
            reportIssue(assessment, "noHandlePresent");
        } else {
            var handle = dto.getHandleId();

            var handleMinLength = getIntConstraint(assessment, "handleTooShort", "minLength");
            if (Objects.nonNull(handleMinLength) && handle.length() < handleMinLength) {
                reportIssue(assessment, "handleTooShort", handle, handleMinLength);
            }

            var handleMaxLength = getIntConstraint(assessment, "handleTooLong", "maxLength");
            if (Objects.nonNull(handleMaxLength) && handle.length() > handleMaxLength) {
                reportIssue(assessment, "handleTooLong", handle, handleMaxLength);
            }

            var handlePattern = getPatternConstraint(assessment, "invalidHandleFormat");
            if (Objects.nonNull(handlePattern) && !handlePattern.matcher(handle).matches()) {
                reportIssue(assessment, "invalidHandleFormat", handle);
            }

            if (noneReported(assessment, "handleTooShort", "handleTooLong",
                "invalidHandleFormat") &&
                documentRepository.existsByHandleId(handle, dto.getId())) {
                reportIssue(assessment, "duplicateHandle", handle);
            }

            if (!isResolvableHandle(handle)) {
                reportIssue(assessment, "handleNotResolvable", handle);
            }
        }

        boolean hasIdentifier =
            StringUtil.valueExists(dto.getDoi()) ||
                StringUtil.valueExists(dto.getHandleId()) ||
                StringUtil.valueExists(dto.getScopusId()) ||
                StringUtil.valueExists(dto.getOpenAlexId()) ||
                StringUtil.valueExists(dto.getWebOfScienceId()) ||
                StringUtil.valueExists(dto.getArxivId()) ||
                StringUtil.valueExists(dto.getPubmedId()) ||
                StringUtil.valueExists(dto.getSsrnId());

        if (!hasIdentifier) {
            reportIssue(assessment, "noIdentifierPresent");
        }

        if (Objects.isNull(dto.getOpenAccess())) {
            reportIssue(assessment, "openAccessMissing");
        }

        // Only the product types report this, to keep the scores of other types stable.
        if ((dto instanceof IntangibleProductDTO || dto instanceof MaterialProductDTO) &&
            !CollectionOperations.containsValues(dto.getResearchAreasId())) {
            reportIssue(assessment, "researchAreasMissing");
        }

        assessResearchAreas(dto.getResearchAreas(), assessment);

        if (dto instanceof ThesisResponseDTO thesis) {
            validateRange(thesis.getNumberOfPages(), "numberOfPages", assessment);

            validateRange(thesis.getNumberOfChapters(), "numberOfChapters", assessment);

            validateRange(thesis.getNumberOfReferences(), "numberOfReferences", assessment);

            validateRange(thesis.getNumberOfTables(), "numberOfTables", assessment);

            validateRange(thesis.getNumberOfIllustrations(), "numberOfIllustrations", assessment);

            validateRange(thesis.getNumberOfGraphs(), "numberOfGraphs", assessment);

            validateRange(thesis.getNumberOfAppendices(), "numberOfAppendices", assessment);

            if (Objects.isNull(thesis.getTopicAcceptanceDate())) {
                reportIssue(assessment, "topicAcceptanceDateMissing");
            } else {
                var topicAcceptanceDateMinYear =
                    getIntConstraint(assessment, "topicAcceptanceDateBefore", "minYear");
                if (Objects.nonNull(topicAcceptanceDateMinYear) &&
                    thesis.getTopicAcceptanceDate()
                        .isBefore(LocalDate.of(topicAcceptanceDateMinYear, 1, 1))) {
                    reportIssue(
                        assessment,
                        "topicAcceptanceDateBefore",
                        thesis.getTopicAcceptanceDate(),
                        topicAcceptanceDateMinYear);
                }

                if (thesis.getTopicAcceptanceDate().isAfter(LocalDate.now())) {
                    reportIssue(
                        assessment,
                        "topicAcceptanceDateFuture",
                        thesis.getTopicAcceptanceDate());
                }
            }

            if (Objects.isNull(thesis.getThesisDefenceDate())) {
                reportIssue(assessment, "thesisDefenceDateMissing");
            } else {
                if (Objects.nonNull(thesis.getTopicAcceptanceDate()) &&
                    thesis.getThesisDefenceDate().isBefore(thesis.getTopicAcceptanceDate())) {
                    reportIssue(
                        assessment,
                        "defenceBeforeAcceptance",
                        thesis.getThesisDefenceDate(),
                        thesis.getTopicAcceptanceDate());
                }

                var defenceMaxFutureYears =
                    getIntConstraint(assessment, "defenceTooFarInFuture", "maxFutureYears");
                if (Objects.nonNull(defenceMaxFutureYears) &&
                    thesis.getThesisDefenceDate()
                        .isAfter(LocalDate.now().plusYears(defenceMaxFutureYears))) {
                    reportIssue(
                        assessment,
                        "defenceTooFarInFuture",
                        thesis.getThesisDefenceDate(),
                        defenceMaxFutureYears);
                }
            }
        }

        if (dto instanceof IntellectualPropertyDTO intellectualProperty) {
            var dateRequested =
                FlexibleDateConverter.fromDTO(intellectualProperty.getDateRequested());

            if (!FlexibleDate.isDatePresentAndValid(dateRequested)) {
                reportIssue(assessment, "dateRequestedMissing");
            } else {
                var localDate = FlexibleDate.toLocalDate(dateRequested);

                if (Objects.isNull(localDate)) {
                    reportIssue(assessment, "dateRequestedInvalid");
                }

                var dateRequestedMinYear =
                    getIntConstraint(assessment, "dateRequestedBefore", "minYear");
                if (Objects.nonNull(dateRequestedMinYear) && Objects.nonNull(localDate) &&
                    localDate.isBefore(LocalDate.of(dateRequestedMinYear, 1, 1))) {
                    reportIssue(
                        assessment,
                        "dateRequestedBefore",
                        FlexibleDate.toISOString(dateRequested),
                        dateRequestedMinYear);
                }

                if (Objects.nonNull(localDate) && localDate.isAfter(LocalDate.now())) {
                    reportIssue(
                        assessment,
                        "dateRequestedAfterCurrentDate",
                        FlexibleDate.toISOString(dateRequested));
                }
            }

            var dateFilingPriority =
                FlexibleDateConverter.fromDTO(intellectualProperty.getDateFilingPriority());

            if (!FlexibleDate.isDatePresentAndValid(dateFilingPriority)) {
                reportIssue(assessment, "dateFilingPriorityMissing");
            } else {
                var localDate = FlexibleDate.toLocalDate(dateFilingPriority);

                if (Objects.isNull(localDate)) {
                    reportIssue(assessment, "dateFilingPriorityInvalid");
                }

                var dateFilingPriorityMinYear =
                    getIntConstraint(assessment, "dateFilingPriorityBefore", "minYear");
                if (Objects.nonNull(dateFilingPriorityMinYear) && Objects.nonNull(localDate) &&
                    localDate.isBefore(LocalDate.of(dateFilingPriorityMinYear, 1, 1))) {
                    reportIssue(
                        assessment,
                        "dateFilingPriorityBefore",
                        FlexibleDate.toISOString(dateFilingPriority),
                        dateFilingPriorityMinYear);
                }

                if (Objects.nonNull(localDate)) {
                    var dateRequestedLocalDate = FlexibleDate.toLocalDate(dateRequested);
                    if (Objects.nonNull(dateRequestedLocalDate) &&
                        localDate.isAfter(dateRequestedLocalDate)) {
                        reportIssue(
                            assessment,
                            "dateFilingPriorityAfterRequestDate",
                            FlexibleDate.toISOString(dateFilingPriority),
                            FlexibleDate.toISOString(dateRequested));
                    }
                }
            }

            var dateEndTerm = FlexibleDateConverter.fromDTO(intellectualProperty.getDateTo());

            if (!FlexibleDate.isDatePresentAndValid(dateEndTerm)) {
                reportIssue(assessment, "dateEndTermMissing");
            } else {
                var localDate = FlexibleDate.toLocalDate(dateEndTerm);

                if (Objects.isNull(localDate)) {
                    reportIssue(assessment, "dateEndTermInvalid");
                }

                var dateEndTermMinYear =
                    getIntConstraint(assessment, "dateEndTermBefore", "minYear");
                if (Objects.nonNull(dateEndTermMinYear) && Objects.nonNull(localDate) &&
                    localDate.isBefore(LocalDate.of(dateEndTermMinYear, 1, 1))) {
                    reportIssue(
                        assessment,
                        "dateEndTermBefore",
                        FlexibleDate.toISOString(dateEndTerm),
                        dateEndTermMinYear);
                }
            }
        }
    }

    // Only proceedings and edited books can contain other records.
    private boolean isContainerOutput(DocumentDTO dto) {
        return dto instanceof ProceedingsResponseDTO ||
            (dto instanceof MonographDTO monograph &&
                MonographType.EDITED_BOOK.equals(monograph.getMonographType()));
    }

    private void assessEntity(EventDTO dto, DataQualityAssessment assessment) {
        dto.getContributions().forEach(
            contribution ->
                assessEntity(contribution, assessment,
                    dto.getEventType(), dto.getEventType().equals(EventType.OTHER_EVENT) ?
                        ((OtherEventDTO) dto).getType() : null,
                    null)
        );

        assessResearchAreas(dto.getResearchAreas(), assessment);
    }

    private void assessEntity(PublicationSeriesDTO dto, DataQualityAssessment assessment) {
        dto.getContributions().forEach(
            contribution ->
                assessEntity(
                    contribution, assessment,
                    null, null,
                    null
                )
        );
    }

    private void assessEntity(PublisherDTO dto, DataQualityAssessment assessment) {
        // TODO: To be implemented
    }

    private void assessEntity(PersonSnapshotDTO dto, DataQualityAssessment assessment) {
        var personalInfoDTO = dto.getPersonalInfo();

        var birthDate = FlexibleDateConverter.fromDTONullable(personalInfoDTO.getBirthDate());
        var earliestBirthDate = FlexibleDate.toLocalDate(birthDate);

        if (Objects.isNull(birthDate)) {
            reportIssue(assessment, "birthDateMissing");
        } else if (Objects.nonNull(earliestBirthDate)) {
            var formattedBirthDate = FlexibleDate.toISOString(birthDate);

            var birthDateMinYear = getIntConstraint(assessment, "birthDateBefore", "minYear");
            if (Objects.nonNull(birthDateMinYear) && birthDate.getYear() < birthDateMinYear) {
                reportIssue(assessment, "birthDateBefore", formattedBirthDate, birthDateMinYear);
            }

            if (earliestBirthDate.isAfter(LocalDate.now())) {
                reportIssue(assessment, "birthDateInFuture", formattedBirthDate);
            }

            var minAgeYears = getIntConstraint(assessment, "birthDateBelowMinAge", "minAgeYears");
            if (Objects.nonNull(minAgeYears) &&
                earliestBirthDate.isAfter(LocalDate.now().minusYears(minAgeYears))) {
                reportIssue(assessment, "birthDateBelowMinAge", formattedBirthDate, minAgeYears);
            }
        }

        if (!StringUtil.valueExists(personalInfoDTO.getOrcid())) {
            reportIssue(assessment, "noOrcidPresent");
        } else {
            checkMinLength(assessment, "orcidTooShort", personalInfoDTO.getOrcid());
            checkMaxLength(assessment, "orcidTooLong", personalInfoDTO.getOrcid());

            var orcidPattern = getPatternConstraint(assessment, "invalidOrcidFormat");
            if (Objects.nonNull(orcidPattern) &&
                !orcidPattern.matcher(personalInfoDTO.getOrcid()).matches()) {
                reportIssue(assessment, "invalidOrcidFormat", personalInfoDTO.getOrcid());
            }

            if (noneReported(assessment, "orcidTooShort", "orcidTooLong", "invalidOrcidFormat") &&
                personRepository.existsByOrcid(personalInfoDTO.getOrcid(), dto.getId())) {
                reportIssue(assessment, "duplicateOrcid", personalInfoDTO.getOrcid());
            }
        }

        if (StringUtil.valueExists(personalInfoDTO.getWebOfScienceResearcherId())) {
            var rid = personalInfoDTO.getWebOfScienceResearcherId();

            var wosMinLength =
                getIntConstraint(assessment, "webOfScienceResearcherIdTooShort", "minLength");
            if (Objects.nonNull(wosMinLength) && rid.length() < wosMinLength) {
                reportIssue(assessment, "webOfScienceResearcherIdTooShort", rid, wosMinLength);
            }

            var wosMaxLength =
                getIntConstraint(assessment, "webOfScienceResearcherIdTooLong", "maxLength");
            if (Objects.nonNull(wosMaxLength) && rid.length() > wosMaxLength) {
                reportIssue(assessment, "webOfScienceResearcherIdTooLong", rid, wosMaxLength);
            }

            var wosPattern =
                getPatternConstraint(assessment, "invalidWebOfScienceResearcherIdFormat");
            if (Objects.nonNull(wosPattern) && !wosPattern.matcher(rid).matches()) {
                reportIssue(assessment, "invalidWebOfScienceResearcherIdFormat", rid);
            }

            if (noneReported(assessment, "webOfScienceResearcherIdTooShort",
                "webOfScienceResearcherIdTooLong", "invalidWebOfScienceResearcherIdFormat") &&
                personRepository.existsByWebOfScienceId(rid, dto.getId())) {
                reportIssue(assessment, "duplicateWebOfScienceResearcherId", rid);
            }
        }

        if (StringUtil.valueExists(personalInfoDTO.getScopusAuthorId())) {
            var id = personalInfoDTO.getScopusAuthorId();

            checkMaxLength(assessment, "scopusAuthorIdTooLong", id);

            var scopusAuthorIdPattern =
                getPatternConstraint(assessment, "invalidScopusAuthorIdFormat");
            if (Objects.nonNull(scopusAuthorIdPattern) &&
                !scopusAuthorIdPattern.matcher(id).matches()) {
                reportIssue(assessment, "invalidScopusAuthorIdFormat", id);
            }

            if (noneReported(assessment, "scopusAuthorIdTooLong", "invalidScopusAuthorIdFormat") &&
                personRepository.existsByScopusAuthorId(id, dto.getId())) {
                reportIssue(assessment, "duplicateScopusAuthorId", id);
            }
        }

        if (StringUtil.valueExists(personalInfoDTO.getOpenAlexId())) {
            checkMinLength(assessment, "personOpenAlexIdTooShort", personalInfoDTO.getOpenAlexId());
            checkMaxLength(assessment, "personOpenAlexIdTooLong", personalInfoDTO.getOpenAlexId());

            var openAlexPattern = getPatternConstraint(assessment, "invalidOpenAlexIdFormat");
            if (Objects.nonNull(openAlexPattern) &&
                !openAlexPattern.matcher(personalInfoDTO.getOpenAlexId()).matches()) {
                reportIssue(assessment, "invalidOpenAlexIdFormat",
                    personalInfoDTO.getOpenAlexId());
            }

            if (noneReported(assessment, "personOpenAlexIdTooShort", "personOpenAlexIdTooLong",
                "invalidOpenAlexIdFormat") &&
                personRepository.existsByOpenAlexId(personalInfoDTO.getOpenAlexId(), dto.getId())) {
                reportIssue(assessment, "duplicateOpenAlexId", personalInfoDTO.getOpenAlexId());
            }
        }

        if (StringUtil.valueExists(personalInfoDTO.getScholarId())) {
            checkMinLength(assessment, "googleScholarIdTooShort", personalInfoDTO.getScholarId());
            checkMaxLength(assessment, "googleScholarIdTooLong", personalInfoDTO.getScholarId());

            var scholarPattern = getPatternConstraint(assessment, "invalidGoogleScholarIdFormat");
            if (Objects.nonNull(scholarPattern) &&
                !scholarPattern.matcher(personalInfoDTO.getScholarId()).matches()) {
                reportIssue(assessment, "invalidGoogleScholarIdFormat",
                    personalInfoDTO.getScholarId());
            }

            if (noneReported(assessment, "googleScholarIdTooShort", "googleScholarIdTooLong",
                "invalidGoogleScholarIdFormat") &&
                personRepository.existsByScholarId(personalInfoDTO.getScholarId(), dto.getId())) {
                reportIssue(assessment, "duplicateGoogleScholarId",
                    personalInfoDTO.getScholarId());
            }
        }

        if (StringUtil.valueExists(personalInfoDTO.getLattesId())) {
            checkMinLength(assessment, "lattesIdTooShort", personalInfoDTO.getLattesId());
            checkMaxLength(assessment, "lattesIdTooLong", personalInfoDTO.getLattesId());

            var lattesPattern = getPatternConstraint(assessment, "invalidLattesIdFormat");
            if (Objects.nonNull(lattesPattern) &&
                !lattesPattern.matcher(personalInfoDTO.getLattesId()).matches()) {
                reportIssue(assessment, "invalidLattesIdFormat", personalInfoDTO.getLattesId());
            }
        }

        if (!StringUtil.valueExists(personalInfoDTO.getNationalScienceId())) {
            reportIssue(assessment, "cienciaIdMissing");
        }

        if (StringUtil.valueExists(personalInfoDTO.getNationalScienceId())) {
            checkMinLength(assessment, "cienciaIdTooShort",
                personalInfoDTO.getNationalScienceId());
            checkMaxLength(assessment, "cienciaIdTooLong",
                personalInfoDTO.getNationalScienceId());

            var cienciaPattern = getPatternConstraint(assessment, "invalidCienciaIdFormat");
            if (Objects.nonNull(cienciaPattern) &&
                !cienciaPattern.matcher(personalInfoDTO.getNationalScienceId()).matches()) {
                reportIssue(assessment, "invalidCienciaIdFormat",
                    personalInfoDTO.getNationalScienceId());
            }
        }

        if (StringUtil.valueExists(personalInfoDTO.getAuthenticusId())) {
            checkMinLength(assessment, "authenticusIdTooShort", personalInfoDTO.getAuthenticusId());
            checkMaxLength(assessment, "authenticusIdTooLong", personalInfoDTO.getAuthenticusId());
            checkPattern(assessment, "invalidAuthenticusIdFormat",
                personalInfoDTO.getAuthenticusId());

            if (noneReported(assessment, "authenticusIdTooShort", "authenticusIdTooLong",
                "invalidAuthenticusIdFormat") &&
                personRepository.existsByAuthenticusId(personalInfoDTO.getAuthenticusId(),
                    dto.getId())) {
                reportIssue(assessment, "duplicateAuthenticusId",
                    personalInfoDTO.getAuthenticusId());
            }
        }

        // List.of refuses a null name.
        var personNames = Stream.concat(
                Stream.ofNullable(dto.getPersonName()),
                Objects.isNull(dto.getPersonOtherNames())
                    ? Stream.<PersonNameDTO>empty()
                    : dto.getPersonOtherNames().stream())
            .filter(Objects::nonNull)
            .toList();

        if (!CollectionOperations.containsValues(personNames)) {
            reportIssue(assessment, "nameMissing");
        } else {
            var firstNameMaxLength = getIntConstraint(assessment, "firstNameTooLong", "maxLength");
            var lastNameMaxLength = getIntConstraint(assessment, "lastNameTooLong", "maxLength");
            var firstNamePattern = getPatternConstraint(assessment, "invalidFirstNameFormat");
            var lastNamePattern = getPatternConstraint(assessment, "invalidLastNameFormat");

            personNames.forEach(name -> {
                if (!StringUtil.valueExists(name.getFirstname())) {
                    reportIssue(assessment, "firstNameMissing");
                }

                if (!StringUtil.valueExists(name.getLastname())) {
                    reportIssue(assessment, "lastNameMissing");
                }

                if (StringUtil.valueExists(name.getFirstname()) &&
                    Objects.nonNull(firstNameMaxLength) &&
                    name.getFirstname().length() > firstNameMaxLength) {
                    reportIssue(assessment, "firstNameTooLong", name.getFirstname(),
                        firstNameMaxLength);
                }

                if (StringUtil.valueExists(name.getLastname()) &&
                    Objects.nonNull(lastNameMaxLength) &&
                    name.getLastname().length() > lastNameMaxLength) {
                    reportIssue(assessment, "lastNameTooLong", name.getLastname(),
                        lastNameMaxLength);
                }

                if (StringUtil.valueExists(name.getFirstname()) &&
                    Objects.nonNull(firstNamePattern) &&
                    !firstNamePattern.matcher(name.getFirstname()).matches()) {
                    reportIssue(assessment, "invalidFirstNameFormat", name.getFirstname());
                }

                if (StringUtil.valueExists(name.getLastname()) &&
                    Objects.nonNull(lastNamePattern) &&
                    !lastNamePattern.matcher(name.getLastname()).matches()) {
                    reportIssue(assessment, "invalidLastNameFormat", name.getLastname());
                }

                checkMinLength(assessment, "lastNameTooShort", name.getLastname());
                checkMaxLength(assessment, "otherNameTooLong", name.getOtherName());
                checkPattern(assessment, "invalidOtherNameFormat", name.getOtherName());
                reportIfMissing(assessment, "personNameTypeMissing", name.getPersonNameType());
            });
        }

        if (!CollectionOperations.containsValues(dto.getBiography())) {
            reportIssue(assessment, "biographyMissing");
        }

        checkMultilingualMinLength(assessment, "biographyTooShort", dto.getBiography());

        assessPrizes(dto, assessment);
        assessExpertisesOrSkills(dto, assessment);
        assessInvolvementCardinality(dto, assessment);

        assessEntity(personalInfoDTO.getContact(), assessment);
        assessEntity(personalInfoDTO.getPrivateContact(), assessment);

        // A person's involvements are activities in their own right, alongside the contributions
        // recorded on outputs. Revisions captured before involvements were part of the snapshot
        // carry null lists and simply contribute nothing.
        assessInvolvements(dto.getEmployments(), assessment);
        assessInvolvements(dto.getEducations(), assessment);
        assessInvolvements(dto.getMemberships(), assessment);

        // TODO metadataLicenseMissing
        // TODO metadataAccessLevelMissing
        // TODO createDateMissing
        // TODO lastModificationDateMissing
    }

    private void assessInvolvementCardinality(PersonSnapshotDTO dto,
                                              DataQualityAssessment assessment) {
        if (Objects.isNull(dto.getEmployments()) && Objects.isNull(dto.getEducations()) &&
            Objects.isNull(dto.getMemberships())) {
            return;
        }

        var involvementCount = involvementCount(dto.getEmployments()) +
            involvementCount(dto.getEducations()) + involvementCount(dto.getMemberships());

        if (involvementCount == 0) {
            reportIssue(assessment, "involvementsMissing");
            return;
        }

        checkMaxCardinality(assessment, "involvementsAboveMaximum", involvementCount);
    }

    private int involvementCount(List<? extends InvolvementDTO> involvements) {
        return Objects.isNull(involvements) ? 0 : involvements.size();
    }

    private void assessPrizes(PersonSnapshotDTO dto, DataQualityAssessment assessment) {
        if (Objects.isNull(dto.getPrizes())) {
            return;
        }

        dto.getPrizes().forEach(prize -> {
            reportIfMissing(assessment, "prizeTypeMissing", prize.getPrizeType());
            var prizeDate = FlexibleDateConverter.fromDTONullable(prize.getDateFrom());
            reportIfMissing(assessment, "prizeDateMissing", prizeDate);

            if (!CollectionOperations.containsValues(prize.getResearchAreas())) {
                reportIssue(assessment, "prizeResearchAreasMissing");
            }

            checkMaxFutureYears(assessment, "prizeDateTooFarInFuture", prizeDate);
        });
    }

    private void assessExpertisesOrSkills(PersonSnapshotDTO dto,
                                          DataQualityAssessment assessment) {
        if (Objects.isNull(dto.getExpertisesOrSkills())) {
            return;
        }

        dto.getExpertisesOrSkills().stream()
            .filter(expertise -> !CollectionOperations.containsValues(
                expertise.getResearchAreas()))
            .forEach(expertise ->
                reportIssue(assessment, "expertiseOrSkillResearchAreasMissing"));
    }

    private void assessInvolvements(List<? extends InvolvementDTO> involvements,
                                    DataQualityAssessment assessment) {
        if (Objects.isNull(involvements)) {
            return;
        }

        involvements.forEach(involvement -> assessEntity(involvement, assessment));
    }

    private void assessEntity(OrganisationUnitDTO dto, DataQualityAssessment assessment) {
        if (!hasMultilingualValue(dto.getName())) {
            reportIssue(assessment, "organisationUnitNameMissing");
        } else {
            var nameMaxLength =
                getIntConstraint(assessment, "organisationUnitNameTooLong", "maxLength");
            var namePattern =
                getPatternConstraint(assessment, "invalidOrganisationUnitNameFormat");

            dto.getName().forEach(name -> {

                String value = name.getContent();

                if (!StringUtil.valueExists(value)) {
                    reportIssue(assessment, "organisationUnitNameMissing");
                    return;
                }

                if (Objects.nonNull(nameMaxLength) && value.length() > nameMaxLength) {
                    reportIssue(assessment, "organisationUnitNameTooLong", value, nameMaxLength);
                }

                if (Objects.nonNull(namePattern) && !namePattern.matcher(value).matches()) {
                    reportIssue(assessment, "invalidOrganisationUnitNameFormat", value);
                }
            });
        }

        if (!CollectionOperations.containsValues(dto.getDescription())) {
            reportIssue(assessment, "organisationUnitDescriptionMissing");
        }

        checkMultilingualMinLength(assessment, "organisationUnitDescriptionTooShort",
            dto.getDescription());

        if (!StringUtil.valueExists(dto.getRor())) {
            reportIssue(assessment, "rorMissing");
        }

        if (StringUtil.valueExists(dto.getRor())) {
            checkMinLength(assessment, "rorTooShort", dto.getRor());
            checkMaxLength(assessment, "rorTooLong", dto.getRor());

            var rorPattern = getPatternConstraint(assessment, "invalidRorFormat");
            if (Objects.nonNull(rorPattern) && !rorPattern.matcher(dto.getRor()).matches()) {
                reportIssue(assessment, "invalidRorFormat", dto.getRor());
            }

            if (noneReported(assessment, "rorTooShort", "rorTooLong", "invalidRorFormat") &&
                organisationUnitRepository.existsByROR(dto.getRor(), dto.getId())) {
                reportIssue(assessment, "duplicateRor", dto.getRor());
            }
        }

        if (StringUtil.valueExists(dto.getIsni())) {
            checkMinLength(assessment, "isniTooShort", dto.getIsni());
            checkMaxLength(assessment, "isniTooLong", dto.getIsni());


            var isniPattern = getPatternConstraint(assessment, "invalidIsniFormat");
            if (Objects.nonNull(isniPattern) && !isniPattern.matcher(dto.getIsni()).matches()) {
                reportIssue(assessment, "invalidIsniFormat", dto.getIsni());
            }

            if (noneReported(assessment, "isniTooShort", "isniTooLong", "invalidIsniFormat") &&
                organisationUnitRepository.existsByIsni(dto.getIsni(), dto.getId())) {
                reportIssue(assessment, "duplicateIsni", dto.getIsni());
            }
        }

        if (StringUtil.valueExists(dto.getScopusAfid())) {
            checkMinLength(assessment, "scopusAfidTooShort", dto.getScopusAfid());
            checkMaxLength(assessment, "scopusAfidTooLong", dto.getScopusAfid());


            var scopusAfidPattern = getPatternConstraint(assessment, "invalidScopusAfidFormat");
            if (Objects.nonNull(scopusAfidPattern) &&
                !scopusAfidPattern.matcher(dto.getScopusAfid()).matches()) {
                reportIssue(assessment, "invalidScopusAfidFormat", dto.getScopusAfid());
            }

            if (noneReported(assessment, "scopusAfidTooShort", "scopusAfidTooLong",
                "invalidScopusAfidFormat") &&
                organisationUnitRepository.existsByScopusAfid(dto.getScopusAfid(), dto.getId())) {
                reportIssue(assessment, "duplicateScopusAfid", dto.getScopusAfid());
            }
        }

        if (StringUtil.valueExists(dto.getGrid())) {
            checkMinLength(assessment, "gridTooShort", dto.getGrid());
            checkMaxLength(assessment, "gridTooLong", dto.getGrid());

            var gridPattern = getPatternConstraint(assessment, "invalidGridFormat");
            if (Objects.nonNull(gridPattern) && !gridPattern.matcher(dto.getGrid()).matches()) {
                reportIssue(assessment, "invalidGridFormat", dto.getGrid());
            }

            if (noneReported(assessment, "gridTooShort", "gridTooLong", "invalidGridFormat") &&
                organisationUnitRepository.existsByGrid(dto.getGrid(), dto.getId())) {
                reportIssue(assessment, "duplicateGrid", dto.getGrid());
            }
        }

        if (StringUtil.valueExists(dto.getRinggold())) {
            checkMaxLength(assessment, "ringgoldTooLong", dto.getRinggold());

            var ringgoldPattern = getPatternConstraint(assessment, "invalidRinggoldFormat");
            if (Objects.nonNull(ringgoldPattern) &&
                !ringgoldPattern.matcher(dto.getRinggold()).matches()) {
                reportIssue(assessment, "invalidRinggoldFormat", dto.getRinggold());
            }

            if (noneReported(assessment, "ringgoldTooLong", "invalidRinggoldFormat") &&
                organisationUnitRepository.existsByRinggold(dto.getRinggold(), dto.getId())) {
                reportIssue(assessment, "duplicateRinggold", dto.getRinggold());
            }
        }

        if (StringUtil.valueExists(dto.getFundref())) {
            checkMinLength(assessment, "fundrefTooShort", dto.getFundref());
            checkMaxLength(assessment, "fundrefTooLong", dto.getFundref());

            var fundrefPattern = getPatternConstraint(assessment, "invalidFundrefFormat");
            if (Objects.nonNull(fundrefPattern) &&
                !fundrefPattern.matcher(dto.getFundref()).matches()) {
                reportIssue(assessment, "invalidFundrefFormat", dto.getFundref());
            }
        }

        if (StringUtil.valueExists(dto.getOpenAlexId())) {
            checkMinLength(assessment, "organisationUnitOpenAlexIdTooShort", dto.getOpenAlexId());
            checkMaxLength(assessment, "organisationUnitOpenAlexIdTooLong", dto.getOpenAlexId());
            checkPattern(assessment, "invalidOrganisationUnitOpenAlexIdFormat",
                dto.getOpenAlexId());
        }

        var dateEstablished = FlexibleDateConverter.fromDTONullable(dto.getDateEstablished());
        var dateDissolved = FlexibleDateConverter.fromDTONullable(dto.getDateDissolved());

        reportIfMissing(assessment, "dateEstablishedMissing", dateEstablished);
        reportIfMissing(assessment, "organisationUnitSectorMissing", dto.getSector());

        checkMaxFutureYears(assessment, "dateEstablishedTooFarInFuture", dateEstablished);
        checkMaxFutureYears(assessment, "dateDissolvedTooFarInFuture", dateDissolved);

        reportIfBefore(assessment, "dateDissolvedBeforeEstablished", dateDissolved,
            dateEstablished);

        assessEntity(dto.getContact(), assessment);
        assessEntity(dto.getLocation(), assessment);
        assessResearchAreas(dto.getResearchAreas(), assessment);

        // TODO metadataLicenseMissing
        // TODO metadataAccessLevelMissing
        // TODO createDateMissing
        // TODO lastModificationDateMissing
    }

    private void assessEntity(CountryDTO dto, DataQualityAssessment assessment) {
        if (!StringUtil.valueExists(dto.getCode())) {
            reportIssue(assessment, "countryCodeMissing");
        } else {
            var codeLength = getIntConstraint(assessment, "countryCodeInvalidLength", "length");
            if (Objects.nonNull(codeLength) && dto.getCode().length() != codeLength) {
                reportIssue(assessment, "countryCodeInvalidLength", dto.getCode(), codeLength);
            }

            var codePattern = getPatternConstraint(assessment, "invalidCountryCodeFormat");
            if (Objects.nonNull(codePattern) && !codePattern.matcher(dto.getCode()).matches()) {
                reportIssue(assessment, "invalidCountryCodeFormat", dto.getCode());
            }

            if (countryRepository.existsByCode(dto.getCode(), dto.getId())) {
                reportIssue(assessment, "duplicateCountryCode", dto.getCode());
            }
        }

        if (!hasMultilingualValue(dto.getName())) {
            reportIssue(assessment, "countryNameMissing");
        } else {
            var nameMaxLength = getIntConstraint(assessment, "countryNameTooLong", "maxLength");
            var namePattern = getPatternConstraint(assessment, "invalidCountryNameFormat");

            dto.getName().forEach(name -> {
                var value = name.getContent();

                if (!StringUtil.valueExists(value)) {
                    reportIssue(assessment, "countryNameMissing");
                    return;
                }

                if (Objects.nonNull(nameMaxLength) && value.length() > nameMaxLength) {
                    reportIssue(assessment, "countryNameTooLong", value, nameMaxLength);
                }

                if (Objects.nonNull(namePattern) && !namePattern.matcher(value).matches()) {
                    reportIssue(assessment, "invalidCountryNameFormat", value);
                }
            });
        }

        // TODO metadataLicenseMissing
        // TODO metadataAccessLevelMissing
        // TODO createDateMissing
        // TODO lastModificationDateMissing
    }

    private void assessEntity(ContactDTO dto, DataQualityAssessment assessment) {
        if (Objects.isNull(dto)) {
            return;
        }

        if (StringUtil.valueExists(dto.getContactEmail())) {
            var emailMaxLength = getIntConstraint(assessment, "contactEmailTooLong", "maxLength");
            if (Objects.nonNull(emailMaxLength) &&
                dto.getContactEmail().length() > emailMaxLength) {
                reportIssue(assessment, "contactEmailTooLong", dto.getContactEmail(),
                    emailMaxLength);
            }

            var emailPattern = getPatternConstraint(assessment, "invalidContactEmailFormat");
            if (Objects.nonNull(emailPattern) &&
                !emailPattern.matcher(dto.getContactEmail()).matches()) {
                reportIssue(assessment, "invalidContactEmailFormat", dto.getContactEmail());
            }
        }

        if (StringUtil.valueExists(dto.getPhoneNumber())) {
            var phoneMaxLength = getIntConstraint(assessment, "phoneNumberTooLong", "maxLength");
            if (Objects.nonNull(phoneMaxLength) && dto.getPhoneNumber().length() > phoneMaxLength) {
                reportIssue(assessment, "phoneNumberTooLong", dto.getPhoneNumber(),
                    phoneMaxLength);
            }

            var phonePattern = getPatternConstraint(assessment, "invalidPhoneNumberFormat");
            if (Objects.nonNull(phonePattern) &&
                !phonePattern.matcher(dto.getPhoneNumber()).matches()) {
                reportIssue(assessment, "invalidPhoneNumberFormat", dto.getPhoneNumber());
            }
        }

        if (StringUtil.valueExists(dto.getMobilePhoneNumber())) {
            var mobileMaxLength =
                getIntConstraint(assessment, "mobilePhoneNumberTooLong", "maxLength");
            if (Objects.nonNull(mobileMaxLength) &&
                dto.getMobilePhoneNumber().length() > mobileMaxLength) {
                reportIssue(assessment, "mobilePhoneNumberTooLong", dto.getMobilePhoneNumber(),
                    mobileMaxLength);
            }

            var mobilePattern = getPatternConstraint(assessment, "invalidMobilePhoneNumberFormat");
            if (Objects.nonNull(mobilePattern) &&
                !mobilePattern.matcher(dto.getMobilePhoneNumber()).matches()) {
                reportIssue(assessment, "invalidMobilePhoneNumberFormat",
                    dto.getMobilePhoneNumber());
            }
        }

        if (StringUtil.valueExists(dto.getFaxNumber())) {
            var faxMaxLength = getIntConstraint(assessment, "faxNumberTooLong", "maxLength");
            if (Objects.nonNull(faxMaxLength) && dto.getFaxNumber().length() > faxMaxLength) {
                reportIssue(assessment, "faxNumberTooLong", dto.getFaxNumber(), faxMaxLength);
            }

            var faxPattern = getPatternConstraint(assessment, "invalidFaxNumberFormat");
            if (Objects.nonNull(faxPattern) &&
                !faxPattern.matcher(dto.getFaxNumber()).matches()) {
                reportIssue(assessment, "invalidFaxNumberFormat", dto.getFaxNumber());
            }
        }

        // TODO: what website?
//    if (StringUtil.valueExists(dto.getWebsite())) {
//        if (dto.getWebsite().length() > 255) {
//            reportIssue(assessment, "contactWebsiteTooLong", dto.getWebsite());
//        }
//
//        if (!URL_PATTERN.matcher(dto.getWebsite()).matches()) {
//            reportIssue(assessment, "invalidContactWebsiteFormat", dto.getWebsite());
//        }
//    }
    }

    private void assessEntity(LanguageResponseDTO dto, DataQualityAssessment assessment) {
        if (!StringUtil.valueExists(dto.getLanguageCode())) {
            reportIssue(assessment, "languageTagMissing");
        } else {
            var tagMaxLength = getIntConstraint(assessment, "languageTagTooLong", "maxLength");
            if (Objects.nonNull(tagMaxLength) && dto.getLanguageCode().length() > tagMaxLength) {
                reportIssue(assessment, "languageTagTooLong", dto.getLanguageCode(), tagMaxLength);
            }

            var tagPattern = getPatternConstraint(assessment, "invalidLanguageTagFormat");
            if (Objects.nonNull(tagPattern) &&
                !tagPattern.matcher(dto.getLanguageCode()).matches()) {
                reportIssue(assessment, "invalidLanguageTagFormat", dto.getLanguageCode());
            }

            if (languageRepository.existsByCode(dto.getLanguageCode(), dto.getId())) {
                reportIssue(assessment, "duplicateLanguageTag", dto.getLanguageCode());
            }
        }

        if (!hasMultilingualValue(dto.getName())) {
            reportIssue(assessment, "languageNameMissing");
        } else {
            var nameMaxLength = getIntConstraint(assessment, "languageNameTooLong", "maxLength");
            var namePattern = getPatternConstraint(assessment, "invalidLanguageNameFormat");

            dto.getName().forEach(name -> {
                var value = name.getContent();

                if (!StringUtil.valueExists(value)) {
                    reportIssue(assessment, "languageNameMissing");
                    return;
                }

                if (Objects.nonNull(nameMaxLength) && value.length() > nameMaxLength) {
                    reportIssue(assessment, "languageNameTooLong", value, nameMaxLength);
                }

                if (Objects.nonNull(namePattern) && !namePattern.matcher(value).matches()) {
                    reportIssue(assessment, "invalidLanguageNameFormat", value);
                }
            });
        }

        // TODO metadataLicenseMissing
        // TODO metadataAccessLevelMissing
        // TODO createDateMissing
        // TODO lastModificationDateMissing
    }

    private void assessEntity(ResearchAreaHierarchyDTO dto, DataQualityAssessment assessment) {
        if (Objects.isNull(dto)) {
            return;
        }

        var researchArea = new ResearchAreaDTO();
        researchArea.setId(dto.getId());
        researchArea.setName(dto.getName());
        researchArea.setDescription(dto.getDescription());

        assessEntity(researchArea, assessment);
    }

    private void assessResearchAreas(Collection<ResearchAreaHierarchyDTO> researchAreas,
                                     DataQualityAssessment assessment) {
        if (Objects.isNull(researchAreas)) {
            return;
        }

        researchAreas.forEach(researchArea -> assessEntity(researchArea, assessment));
    }

    private void assessEntity(ResearchAreaDTO dto, DataQualityAssessment assessment) {
        if (!hasMultilingualValue(dto.getName())) {
            reportIssue(assessment, "researchAreaNameMissing");
        } else {
            var nameMaxLength =
                getIntConstraint(assessment, "researchAreaNameTooLong", "maxLength");
            var namePattern = getPatternConstraint(assessment, "invalidResearchAreaNameFormat");

            dto.getName().forEach(name -> {
                var value = name.getContent();

                if (!StringUtil.valueExists(value)) {
                    reportIssue(assessment, "researchAreaNameMissing");
                    return;
                }

                if (Objects.nonNull(nameMaxLength) && value.length() > nameMaxLength) {
                    reportIssue(assessment, "researchAreaNameTooLong", value, nameMaxLength);
                }

                if (Objects.nonNull(namePattern) && !namePattern.matcher(value).matches()) {
                    reportIssue(assessment, "invalidResearchAreaNameFormat", value);
                }
            });
        }

        // TODO: What URI?
//    if (StringUtil.valueExists(dto.getUri())) {
//        if (dto.getUri().length() > 255) {
//            reportIssue(assessment, "researchAreaUriTooLong", dto.getUri());
//        }
//
//        if (!URI_PATTERN.matcher(dto.getUri()).matches()) {
//            reportIssue(assessment, "invalidResearchAreaUriFormat", dto.getUri());
//        }
//
//        if (researchAreaRepository.existsByUri(dto.getUri(), dto.getId())) {
//            reportIssue(assessment, "duplicateResearchAreaUri", dto.getUri());
//        }
//    }

        // TODO metadataLicenseMissing
        // TODO metadataAccessLevelMissing
        // TODO createDateMissing
        // TODO lastModificationDateMissing
    }

    private void assessEntity(GeoLocationDTO dto, DataQualityAssessment assessment) {
        if ((Objects.nonNull(dto.getLatitude()) && dto.getLatitude() != 0.0) ||
            (Objects.nonNull(dto.getLongitude()) && dto.getLongitude() != 0.0)) {
            if (Objects.isNull(dto.getLatitude()) || dto.getLatitude() == 0.0) {
                reportIssue(assessment, "latitudeMissing");
            } else {
                var latMin = getDoubleConstraint(assessment, "latitudeOutOfRange", "min");
                var latMax = getDoubleConstraint(assessment, "latitudeOutOfRange", "max");
                if (Objects.nonNull(latMin) && Objects.nonNull(latMax) &&
                    (dto.getLatitude() < latMin || dto.getLatitude() > latMax)) {
                    reportIssue(assessment, "latitudeOutOfRange", dto.getLatitude(), latMin,
                        latMax);
                }
            }

            if (Objects.isNull(dto.getLongitude()) || dto.getLongitude() == 0.0) {
                reportIssue(assessment, "longitudeMissing");
            } else {
                var lonMin = getDoubleConstraint(assessment, "longitudeOutOfRange", "min");
                var lonMax = getDoubleConstraint(assessment, "longitudeOutOfRange", "max");
                if (Objects.nonNull(lonMin) && Objects.nonNull(lonMax) &&
                    (dto.getLongitude() < lonMin || dto.getLongitude() > lonMax)) {
                    reportIssue(assessment, "longitudeOutOfRange", dto.getLongitude(), lonMin,
                        lonMax);
                }
            }
        }

        if (StringUtil.valueExists(dto.getAddress())) {
            var addressMaxLength = getIntConstraint(assessment, "addressTooLong", "maxLength");
            if (Objects.nonNull(addressMaxLength) &&
                dto.getAddress().length() > addressMaxLength) {
                reportIssue(assessment, "addressTooLong", dto.getAddress(), addressMaxLength);
            }

            var addressPattern = getPatternConstraint(assessment, "invalidAddressFormat");
            if (Objects.nonNull(addressPattern) &&
                !addressPattern.matcher(dto.getAddress()).matches()) {
                reportIssue(assessment, "invalidAddressFormat", dto.getAddress());
            }
        }

        // TODO metadataLicenseMissing
        // TODO metadataAccessLevelMissing
        // TODO createDateMissing
        // TODO lastModificationDateMissing
    }

    private void assessEntity(IdentifierResponseDTO dto, DataQualityAssessment assessment) {
        //TODO: Identifier does not hold value
        // TODO: Type not needed as it is modeled using inheritance

        if (StringUtil.valueExists(dto.regularExpression())) {
            var regexMaxLength =
                getIntConstraint(assessment, "identifierRegularExpressionTooLong", "maxLength");
            if (Objects.nonNull(regexMaxLength) &&
                dto.regularExpression().length() > regexMaxLength) {
                reportIssue(assessment, "identifierRegularExpressionTooLong",
                    dto.regularExpression(), regexMaxLength);
            }

            try {
                Pattern.compile(dto.regularExpression());
            } catch (PatternSyntaxException ex) {
                reportIssue(assessment, "invalidIdentifierRegularExpression",
                    dto.regularExpression());
            }
        }

        if (StringUtil.valueExists(dto.urlTemplate())) {
            var uriMaxLength = getIntConstraint(assessment, "identifierUriTooLong", "maxLength");
            if (Objects.nonNull(uriMaxLength) && dto.urlTemplate().length() > uriMaxLength) {
                reportIssue(assessment, "identifierUriTooLong", dto.urlTemplate(), uriMaxLength);
            }

            var uriPattern = getPatternConstraint(assessment, "invalidIdentifierUriFormat");
            // The placeholder is substituted first so the template is judged as a resolved URL.
            var resolvedUrl =
                dto.urlTemplate().replace(IdentifierUtil.ID_PLACEHOLDER, "1");
            if (Objects.nonNull(uriPattern) && !uriPattern.matcher(resolvedUrl).matches()) {
                reportIssue(assessment, "invalidIdentifierUriFormat", dto.urlTemplate());
            }
        }

        // TODO metadataLicenseMissing
        // TODO metadataAccessLevelMissing
        // TODO createDateMissing
        // TODO lastModificationDateMissing
    }

    /**
     * Activity remarks describe a contribution or an involvement rather than the record itself, so
     * every one of them carries the identity of the activity it failed on - without it a record with
     * a dozen contributors reports a dozen indistinguishable remarks.
     * <p>
     * The type stays in its enum form: message parameters are stored once and reused for every
     * language, so there is nowhere to keep a translated form of it.
     */
    private String activityTypeToken(PersonContributionDTO dto) {
        var type = contributionType(dto);

        return type.isBlank() ? "-" : "contributionType." + type;
    }

    private String activityTypeToken(InvolvementDTO dto) {
        return Objects.isNull(dto.getInvolvementType())
            ? "-"
            : "involvementType." + dto.getInvolvementType().name();
    }

    private String activityName(PersonContributionDTO dto) {
        var name = personDisplayName(dto.getPersonName());

        return name.isBlank() ? "-" : name;
    }

    private String organisationUnitName(Integer organisationUnitId) {
        AtomicReference<String> organisationUnit = new AtomicReference<>("");

        if (Objects.nonNull(organisationUnitId)) {
            organisationUnitIndexRepository.findOrganisationUnitIndexByDatabaseId(
                organisationUnitId).ifPresent(index -> {
                    if (index.getNameSr().equals(index.getNameOther())) {
                        organisationUnit.set(index.getNameSr());
                    } else {
                        organisationUnit.set(index.getNameSr() + " (" + index.getNameOther() + ")");
                    }
                }
            );
        }

        return organisationUnit.get().isBlank() ? "-" : organisationUnit.get();
    }

    private String activityName(InvolvementDTO dto) {
        AtomicReference<String> organisationUnit = new AtomicReference<>("");

        if (Objects.nonNull(dto.getOrganisationUnitId())) {
            return organisationUnitName(dto.getOrganisationUnitId());
        } else {
            organisationUnit.set(StringUtil.getStringContent(dto.getDisplayOrganisationUnit(),
                LanguageAbbreviations.PORTUGUESE));
        }


        return organisationUnit.get().isBlank() ? "-" : organisationUnit.get();
    }

    private String contributionType(PersonContributionDTO dto) {
        if (dto instanceof PersonDocumentContributionDTO documentContribution &&
            Objects.nonNull(documentContribution.getContributionType())) {
            return documentContribution.getContributionType().name();
        }

        if (dto instanceof PersonEventContributionDTO eventContribution &&
            Objects.nonNull(eventContribution.getEventContributionType())) {
            return eventContribution.getEventContributionType().name();
        }

        if (dto instanceof PersonPublicationSeriesContributionDTO seriesContribution &&
            Objects.nonNull(seriesContribution.getContributionType())) {
            return seriesContribution.getContributionType().name();
        }

        return "";
    }

    private String personDisplayName(PersonNameDTO personName) {
        if (Objects.isNull(personName)) {
            return "";
        }

        return Stream.of(personName.getFirstname(), personName.getOtherName(),
                personName.getLastname())
            .filter(StringUtil::valueExists)
            .collect(Collectors.joining(" "))
            .trim();
    }

    private void assessEntity(InvolvementDTO dto, DataQualityAssessment assessment) {
        if (Objects.isNull(dto.getDateFrom()) && Objects.isNull(dto.getDateTo()) &&
            (Objects.isNull(dto.getResearchAreasId()) || dto.getResearchAreasId().isEmpty())) {
            return; // involvement is considered an activity if any of the following is set, otherwise don't check for any issues
        }

        assessment.setActivitiesCount(assessment.getActivitiesCount() + 1);
        var issuesBeforeActivity = assessment.getIssues().size();

        var activityType = activityTypeToken(dto);
        var activityName = activityName(dto);

        reportIfMissing(assessment, "involvementTypeMissing", dto.getInvolvementType(),
            activityType, activityName);

        if (dto instanceof MembershipDTO membership) {
            reportIfMissing(assessment, "membershipTypeMissing", membership.getMembershipType(),
                activityType, activityName);
        }

        if (dto instanceof EmploymentDTO employment &&
            Objects.isNull(employment.getEmploymentPosition()) &&
            Objects.isNull(employment.getEmploymentPositionId())) {
            reportIssue(assessment, "employmentPositionMissing", activityType, activityName);
        }

        if (dto instanceof EducationDTO education) {
            reportIfMissing(assessment, "educationDegreeTypeMissing", education.getDegreeType(),
                activityType, activityName);
            reportIfMissing(assessment, "educationStatusMissing", education.getEducationStatus(),
                activityType, activityName);
        }

        if (Objects.isNull(dto.getDateFrom())) {
            reportIssue(assessment, "activityStartDateMissing", "", activityType, activityName);
        } else {
            var startDateMinYear =
                getIntConstraint(assessment, "activityStartDateBefore", "minYear");
            if (Objects.nonNull(startDateMinYear) &&
                dto.getDateFrom().isBefore(LocalDate.of(startDateMinYear, 1, 1))) {
                reportIssue(
                    assessment,
                    "activityStartDateBefore", dto.getDateFrom(),
                    startDateMinYear, activityType, activityName);
            }

            var minAgeYears = getIntConstraint(
                assessment, "activityStartDateBeforeMinAge", "minAgeYears");
            if (Objects.nonNull(minAgeYears) && Objects.nonNull(dto.getPersonBirthDate()) &&
                dto.getDateFrom().isBefore(dto.getPersonBirthDate().plusYears(minAgeYears))) {
                reportIssue(
                    assessment,
                    "activityStartDateBeforeMinAge", dto.getDateFrom(),
                    dto.getPersonBirthDate(),
                    minAgeYears, activityType, activityName);
            }

            var startDateMaxFutureYears =
                getIntConstraint(assessment, "activityStartDateTooFarInFuture", "maxFutureYears");
            if (Objects.nonNull(startDateMaxFutureYears) &&
                dto.getDateFrom().isAfter(LocalDate.now().plusYears(startDateMaxFutureYears))) {
                reportIssue(
                    assessment,
                    "activityStartDateTooFarInFuture", dto.getDateFrom(),
                    startDateMaxFutureYears, activityType, activityName);
            }
        }

        if (Objects.isNull(dto.getDateTo())) {
            reportIssue(assessment, "activityEndDateMissing", "", activityType, activityName);
        } else if (Objects.nonNull(dto.getDateFrom()) &&
            dto.getDateTo().isBefore(dto.getDateFrom())) {
            reportIssue(
                assessment,
                "activityEndDateBeforeStartDate", dto.getDateTo(),
                dto.getDateFrom(), activityType, activityName);
        }

        if (!CollectionOperations.containsValues(dto.getResearchAreasId())) {
            reportIssue(assessment, "activityResearchAreasMissing", "", activityType, activityName);
        }

        scoreActivity(assessment, issuesBeforeActivity);

        // TODO metadataLicenseMissing
        // TODO metadataAccessLevelMissing
        // TODO createDateMissing
        // TODO lastModificationDateMissing
    }

    private void assessEntity(PersonContributionDTO dto, DataQualityAssessment assessment,
                              EventType eventType, OtherEventType otherEventType,
                              LocalDate documentDate) {
        if (Objects.isNull(dto.getDateFrom()) && Objects.isNull(dto.getDateTo()) &&
            (Objects.isNull(dto.getResearchAreasId()) || dto.getResearchAreasId().isEmpty())) {
            return; // contribution is considered an activity if any of the following is set, otherwise don't check for any issues
        }

        if (Objects.isNull(dto.getPersonId())) {
            return;
        }

        var person = personRepository.findById(dto.getPersonId());
        if (person.isEmpty()) {
            return;
        }

        var birthDate = FlexibleDate.toLocalDate(
            Objects.requireNonNullElse(person.get().getPersonalInfo(), new PersonalInfo())
                .getBirthDate());

        assessment.setActivitiesCount(assessment.getActivitiesCount() + 1);
        var issuesBeforeActivity = assessment.getIssues().size();

        var activityType = activityTypeToken(dto);
        var activityName = activityName(dto);

        assessContributionPeriod(assessment,
            FlexibleDateConverter.fromDTONullable(dto.getDateFrom()),
            FlexibleDateConverter.fromDTONullable(dto.getDateTo()), birthDate, activityType,
            activityName);

        if (!CollectionOperations.containsValues(dto.getResearchAreasId())) {
            reportIssue(assessment, "activityResearchAreasMissing", "", activityType, activityName);
        }

        if (dto instanceof PersonEventContributionDTO eventContribution) {
            boolean linkedWithCourse = eventType.equals(EventType.COURSE);

            if (!linkedWithCourse) {
                if (Objects.nonNull(eventContribution.getLectureHoursPerWeek())) {
                    reportIssue(assessment,
                        "lectureHoursOnlyForCourse", "", activityType, activityName);
                }

                if (Objects.nonNull(eventContribution.getTutorialHoursPerWeek())) {
                    reportIssue(assessment,
                        "tutorialHoursOnlyForCourse", "", activityType, activityName);
                }

                if (Objects.nonNull(eventContribution.getLabHoursPerWeek())) {
                    reportIssue(assessment,
                        "labHoursOnlyForCourse", "", activityType, activityName);
                }

                if (Objects.nonNull(eventContribution.getOtherContactHoursPerWeek())) {
                    reportIssue(assessment,
                        "otherContactHoursOnlyForCourse", "", activityType, activityName);
                }
            }

            boolean reviewerContribution =
                eventContribution.getEventContributionType().equals(EventContributionType.REVIEWER);

            boolean linkedWithConference = eventType.equals(EventType.CONFERENCE);

            if (Objects.nonNull(eventContribution.getNumberOfReviewsOrAssessment())) {
                var maxReviews = getIntConstraint(assessment, "numberOfReviewsTooHigh", "max");
                if (Objects.nonNull(maxReviews) &&
                    eventContribution.getNumberOfReviewsOrAssessment() > maxReviews) {
                    reportIssue(
                        assessment,
                        "numberOfReviewsTooHigh",
                        eventContribution.getNumberOfReviewsOrAssessment(),
                        maxReviews, activityType, activityName);
                }

                var minReviews = getIntConstraint(assessment, "numberOfReviewsTooLow", "min");
                if (Objects.nonNull(minReviews) &&
                    eventContribution.getNumberOfReviewsOrAssessment() < minReviews) {
                    reportIssue(
                        assessment,
                        "numberOfReviewsTooLow",
                        eventContribution.getNumberOfReviewsOrAssessment(),
                        minReviews, activityType, activityName);
                }

                if (!(linkedWithConference && reviewerContribution)) {
                    reportIssue(assessment, "numberOfReviewsOnlyForConferenceReviewer", "",
                        activityType, activityName);
                }
            }

            boolean trial = eventType.equals(EventType.OTHER_EVENT) &&
                OtherEventType.TRIAL.equals(otherEventType);

            if (CollectionOperations.containsValues(eventContribution.getCaseName()) && !trial) {
                reportIssue(assessment, "caseOnlyForTrial", "", activityType, activityName);
            }

            if (CollectionOperations.containsValues(eventContribution.getLocationJurisdiction()) &&
                !trial) {
                reportIssue(assessment, "locationJurisdictionOnlyForTrial", "", activityType,
                    activityName);
            }
        }

        if (dto instanceof PersonDocumentContributionDTO documentContribution) {
            if (Objects.nonNull(documentDate) && Objects.nonNull(birthDate) &&
                documentDate.isBefore(birthDate)) {
                reportIssue(assessment, "documentBeforePersonBirth", "", activityType,
                    activityName);
            }

            if (Boolean.TRUE.equals(documentContribution.getIsMainContributor()) &&
                !EnumSet.of(
                        DocumentContributionType.AUTHOR,
                        DocumentContributionType.PRESENTER,
                        DocumentContributionType.EDITOR,
                        DocumentContributionType.ADVISOR,
                        DocumentContributionType.ARGUER,
                        DocumentContributionType.BOARD_MEMBER)
                    .contains(documentContribution.getContributionType())) {
                reportIssue(
                    assessment,
                    "invalidMainContributorFlag", documentContribution.getContributionType().name(),
                    activityType, activityName);
            }

            if (Boolean.TRUE.equals(documentContribution.getIsCorrespondingContributor()) &&
                !EnumSet.of(
                        DocumentContributionType.AUTHOR,
                        DocumentContributionType.PRESENTER,
                        DocumentContributionType.EDITOR)
                    .contains(documentContribution.getContributionType())) {
                reportIssue(
                    assessment,
                    "invalidCorrespondingContributorFlag",
                    documentContribution.getContributionType().name(), activityType, activityName);
            }
        }

        assessEntity(dto.getContact(), assessment);

        scoreActivity(assessment, issuesBeforeActivity);

        // TODO metadataLicenseMissing
        // TODO metadataAccessLevelMissing
        // TODO createDateMissing
        // TODO lastModificationDateMissing
    }

    private void assessEntity(ProjectQualityViewDTO dto, DataQualityAssessment assessment) {
        checkMultilingualValue(assessment, "projectNameMissing", "projectNameTooShort",
            "projectNameTooLong", "invalidProjectNameFormat", dto.getName());

        if (!hasMultilingualValue(dto.getNameAbbreviation())) {
            reportIssue(assessment, "projectNameAbbreviationMissing");
        }

        if (!CollectionOperations.containsValues(dto.getDescription())) {
            reportIssue(assessment, "projectDescriptionMissing");
        }

        checkMultilingualMinLength(assessment, "projectDescriptionTooShort",
            dto.getDescription());

        if (!StringUtil.valueExists(dto.getDoi())) {
            reportIssue(assessment, "projectDoiMissing");
        } else {
            checkMinLength(assessment, "projectDoiTooShort", dto.getDoi());
            checkMaxLength(assessment, "projectDoiTooLong", dto.getDoi());
            checkPattern(assessment, "invalidProjectDoiFormat", dto.getDoi());
            if (noneReported(assessment, "projectDoiTooShort", "projectDoiTooLong",
                "invalidProjectDoiFormat")) {
                checkUnique(assessment, "projectDoiDuplicate", QualityIdentifierField.DOI,
                    dto.getDoi(), dto.getId());
            }

            if (!isResolvableDoi(dto.getDoi())) {
                reportIssue(assessment, "projectDoiNotResolvable", dto.getDoi());
            }
        }

        if (!StringUtil.valueExists(dto.getRaid())) {
            reportIssue(assessment, "projectRaidMissing");
        } else {
            checkMinLength(assessment, "projectRaidTooShort", dto.getRaid());
            checkMaxLength(assessment, "projectRaidTooLong", dto.getRaid());
            checkPattern(assessment, "invalidProjectRaidFormat", dto.getRaid());
            if (noneReported(assessment, "projectRaidTooShort", "projectRaidTooLong",
                "invalidProjectRaidFormat")) {
                checkUnique(assessment, "projectRaidDuplicate", QualityIdentifierField.RAID,
                    dto.getRaid(), dto.getId());
            }
        }

        if (!StringUtil.valueExists(dto.getNationalId())) {
            reportIssue(assessment, "projectNationalIdMissing");
        } else {
            checkMinLength(assessment, "projectNationalIdTooShort", dto.getNationalId());
            checkMaxLength(assessment, "projectNationalIdTooLong", dto.getNationalId());
            if (noneReported(assessment, "projectNationalIdTooShort", "projectNationalIdTooLong")) {
                checkUnique(assessment, "projectNationalIdDuplicate",
                    QualityIdentifierField.NATIONAL_ID, dto.getNationalId(), dto.getId());
            }
        }

        if (!hasAnyIdentifier(dto.getInternalIdentifiers(), dto.getDoi(), dto.getRaid(),
            dto.getNationalId())) {
            reportIssue(assessment, "noProjectIdentifierPresent");
        }

        reportIfMissing(assessment, "projectDateFromMissing", dto.getDateFrom());
        reportIfMissing(assessment, "projectDateToMissing", dto.getDateTo());

        checkMinYear(assessment, "projectDateFromBefore", dto.getDateFrom());
        checkMinYear(assessment, "projectDateToBefore", dto.getDateTo());
        checkMaxFutureYears(assessment, "projectDateFromTooFarInFuture", dto.getDateFrom());

        reportIfBefore(assessment, "projectDateToBeforeDateFrom", dto.getDateTo(),
            dto.getDateFrom());
        checkMaxYearsAfter(assessment, "projectDurationTooLong", dto.getDateTo(),
            dto.getDateFrom());

        if (!CollectionOperations.containsValues(dto.getResearchAreasId())) {
            reportIssue(assessment, "projectResearchAreasMissing");
        }

        assessProjectActivities(dto, assessment);

        // TODO: the Project.fundings rules of the PTCRIS 2.0.0 profile are unreachable - that
        //  field is excluded from the revision snapshot.
    }

    private void assessProjectActivities(ProjectQualityViewDTO dto,
                                         DataQualityAssessment assessment) {
        var provider = activityProviders.stream()
            .filter(candidate ->
                candidate.entityType().equals(assessment.getRevision().getEntityType()))
            .findFirst();

        if (provider.isEmpty() || Objects.isNull(dto.getId())) {
            return;
        }

        provider.get().personContributions(dto.getId())
            .forEach(contribution -> assessEntity(contribution, assessment, null, null, null));

        provider.get().organisationUnitContributions(dto.getId())
            .forEach(contribution -> assessEntity(contribution, assessment));
    }

    private void assessEntity(OrganisationUnitContributionDTO dto,
                              DataQualityAssessment assessment) {
        if (Objects.isNull(dto.getDateFrom()) && Objects.isNull(dto.getDateTo())) {
            return;
        }

        assessment.setActivitiesCount(assessment.getActivitiesCount() + 1);
        var issuesBeforeActivity = assessment.getIssues().size();

        var activityType = "-";
        var activityName = organisationUnitName(dto.getOrganisationUnitId());

        assessContributionPeriod(assessment,
            FlexibleDateConverter.fromDTONullable(dto.getDateFrom()),
            FlexibleDateConverter.fromDTONullable(dto.getDateTo()), null, activityType,
            activityName);

        scoreActivity(assessment, issuesBeforeActivity);
    }

    private void assessContributionPeriod(DataQualityAssessment assessment, FlexibleDate dateFrom,
                                          FlexibleDate dateTo, LocalDate earliestBirthDate,
                                          String activityType, String activityName) {
        var formattedFrom = FlexibleDate.toISOString(dateFrom);
        var formattedTo = FlexibleDate.toISOString(dateTo);
        var fromStart = FlexibleDate.toLocalDate(dateFrom);
        var fromEnd = FlexibleDate.toLocalDateEnd(dateFrom);

        if (Objects.isNull(dateFrom)) {
            reportIssue(assessment, "activityStartDateMissing", "", activityType, activityName);
        } else if (Objects.nonNull(fromStart)) {
            var startDateMinYear =
                getIntConstraint(assessment, "activityStartDateBefore", "minYear");
            if (Objects.nonNull(startDateMinYear) && dateFrom.getYear() < startDateMinYear) {
                reportIssue(assessment, "activityStartDateBefore", formattedFrom,
                    startDateMinYear, activityType, activityName);
            }

            var minAgeYears = getIntConstraint(
                assessment, "activityStartDateBeforeMinAge", "minAgeYears");
            if (Objects.nonNull(minAgeYears) && Objects.nonNull(earliestBirthDate) &&
                fromEnd.isBefore(earliestBirthDate.plusYears(minAgeYears))) {
                reportIssue(assessment, "activityStartDateBeforeMinAge", formattedFrom,
                    earliestBirthDate, minAgeYears, activityType, activityName);
            }

            var startDateMaxFutureYears =
                getIntConstraint(assessment, "activityStartDateTooFarInFuture", "maxFutureYears");
            if (Objects.nonNull(startDateMaxFutureYears) &&
                fromStart.isAfter(LocalDate.now().plusYears(startDateMaxFutureYears))) {
                reportIssue(assessment, "activityStartDateTooFarInFuture", formattedFrom,
                    startDateMaxFutureYears, activityType, activityName);
            }
        }

        if (Objects.isNull(dateTo)) {
            reportIssue(assessment, "activityEndDateMissing", "", activityType, activityName);
        } else if (!FlexibleDate.isRangeOrdered(dateFrom, dateTo)) {
            reportIssue(assessment, "activityEndDateBeforeStartDate", formattedTo, formattedFrom,
                activityType, activityName);
        }
    }

    private void assessEntity(FundingQualityViewDTO dto, DataQualityAssessment assessment) {
        checkMultilingualValue(assessment, "fundingNameMissing", "fundingNameTooShort",
            "fundingNameTooLong", "invalidFundingNameFormat", dto.getName());

        if (!CollectionOperations.containsValues(dto.getDescription())) {
            reportIssue(assessment, "fundingDescriptionMissing");
        }

        checkMultilingualMinLength(assessment, "fundingDescriptionTooShort",
            dto.getDescription());

        if (!StringUtil.valueExists(dto.getDoi())) {
            reportIssue(assessment, "fundingDoiMissing");
        } else {
            checkMinLength(assessment, "fundingDoiTooShort", dto.getDoi());
            checkMaxLength(assessment, "fundingDoiTooLong", dto.getDoi());
            checkPattern(assessment, "invalidFundingDoiFormat", dto.getDoi());
            if (noneReported(assessment, "fundingDoiTooShort", "fundingDoiTooLong",
                "invalidFundingDoiFormat")) {
                checkUnique(assessment, "fundingDoiDuplicate", QualityIdentifierField.DOI,
                    dto.getDoi(), dto.getId());
            }

            if (!isResolvableDoi(dto.getDoi())) {
                reportIssue(assessment, "fundingDoiNotResolvable", dto.getDoi());
            }
        }

        if (!hasAnyIdentifier(dto.getInternalIdentifiers(), dto.getDoi(),
            dto.getGrantAgreementId())) {
            reportIssue(assessment, "noFundingIdentifierPresent");
        }

        checkGrantAgreementProject(assessment, dto);
        checkSciProjIdentifier(assessment, dto);

        if (Objects.isNull(dto.getAmount())) {
            reportIssue(assessment, "fundingAmountMissing");
        }

        // A funding pays for a project or for a person's position; neither being set leaves it
        // attached to nothing.
        if (Objects.isNull(dto.getProjectId()) && Objects.isNull(dto.getInvolvementId())) {
            reportIssue(assessment, "fundingProjectOrInvolvementMissing");
        }

        if (!CollectionOperations.containsValues(dto.getResearchAreasId())) {
            reportIssue(assessment, "fundingResearchAreasMissing");
        }

        reportIfMissing(assessment, "fundingDateAwardedMissing", dto.getDateAwarded());
        reportIfMissing(assessment, "fundingDateFromMissing", dto.getDateFrom());
        reportIfMissing(assessment, "fundingDateToMissing", dto.getDateTo());

        checkMinYear(assessment, "fundingDateSubmittedBefore", dto.getDateSubmitted());
        checkMinYear(assessment, "fundingDateAwardedBefore", dto.getDateAwarded());

        checkMaxFutureYears(assessment, "fundingDateAwardedTooFarInFuture", dto.getDateAwarded());
        checkMaxFutureYears(assessment, "fundingDateFromTooFarInFuture", dto.getDateFrom());

        reportIfAfter(assessment, "fundingDateSubmittedAfterDateAwarded", dto.getDateSubmitted(),
            dto.getDateAwarded());
        reportIfBefore(assessment, "fundingDateToBeforeDateFrom", dto.getDateTo(),
            dto.getDateFrom());

        reportIfAfter(assessment, "fundingDateAwardedAfterDateFrom", dto.getDateAwarded(),
            dto.getDateFrom());

        assessFundingActivity(dto, assessment);
    }

    private void assessFundingActivity(FundingQualityViewDTO dto,
                                       DataQualityAssessment assessment) {
        if (Objects.isNull(dto.getInvolvementId())) {
            return;
        }

        involvementRepository.findById(dto.getInvolvementId())
            .ifPresent(involvement -> assessEntity(
                InvolvementConverter.<InvolvementDTO, Involvement>toSnapshotDTO(involvement),
                assessment));
    }

    private boolean isResolvableDoi(String doi) {
        try {
            restTemplateProvider.provideRestTemplate()
                .getForEntity("https://doi.org/" + doi, String.class);

            return true;
        } catch (RestClientException e) {
            return false;
        }
    }

    private boolean isResolvableHandle(String handle) {
        try {
            restTemplateProvider.provideRestTemplate()
                .getForEntity("https://hdl.handle.net/" + handle, String.class);

            return true;
        } catch (RestClientException e) {
            return false;
        }
    }

    private void validateRange(Integer value, String fieldName, DataQualityAssessment assessment) {
        if (Objects.isNull(value)) {
            return;
        }

        var min = getIntConstraint(assessment, fieldName + "BelowMinimum", "min");
        if (Objects.nonNull(min) && value < min) {
            reportIssue(assessment, fieldName + "BelowMinimum", value, min);
        }

        var max = getIntConstraint(assessment, fieldName + "AboveMaximum", "max");
        if (Objects.nonNull(max) && value > max) {
            reportIssue(assessment, fieldName + "AboveMaximum", value, max);
        }
    }

    private void checkMinLength(DataQualityAssessment assessment, String issueKey, String value) {
        if (!StringUtil.valueExists(value)) {
            return;
        }

        var minLength = getIntConstraint(assessment, issueKey, "minLength");
        if (Objects.nonNull(minLength) && value.length() < minLength) {
            reportIssue(assessment, issueKey, value, minLength);
        }
    }

    private void checkMaxLength(DataQualityAssessment assessment, String issueKey, String value) {
        if (!StringUtil.valueExists(value)) {
            return;
        }

        var maxLength = getIntConstraint(assessment, issueKey, "maxLength");
        if (Objects.nonNull(maxLength) && value.length() > maxLength) {
            reportIssue(assessment, issueKey, value, maxLength);
        }
    }

    private void checkPattern(DataQualityAssessment assessment, String issueKey, String value) {
        if (!StringUtil.valueExists(value)) {
            return;
        }

        var pattern = getPatternConstraint(assessment, issueKey);
        if (Objects.nonNull(pattern) && !pattern.matcher(value).matches()) {
            reportIssue(assessment, issueKey, value);
        }
    }

    private void checkMultilingualMinLength(DataQualityAssessment assessment, String issueKey,
                                            List<MultilingualContentDTO> content) {
        if (!CollectionOperations.containsValues(content)) {
            return;
        }

        var minLength = getIntConstraint(assessment, issueKey, "minLength");
        if (Objects.isNull(minLength)) {
            return;
        }

        content.stream()
            .map(MultilingualContentDTO::getContent)
            .filter(StringUtil::valueExists)
            .filter(value -> value.length() < minLength)
            .forEach(value -> reportIssue(assessment, issueKey, value.length(), minLength));
    }

    private void checkMaxFutureYears(DataQualityAssessment assessment, String issueKey,
                                     LocalDate date) {
        if (Objects.isNull(date)) {
            return;
        }

        var maxFutureYears = getIntConstraint(assessment, issueKey, "maxFutureYears");
        if (Objects.nonNull(maxFutureYears) &&
            date.isAfter(LocalDate.now().plusYears(maxFutureYears))) {
            reportIssue(assessment, issueKey, date, maxFutureYears);
        }
    }

    private void checkMaxCardinality(DataQualityAssessment assessment, String issueKey,
                                     int size) {
        var maxCardinality = getIntConstraint(assessment, issueKey, "maxCardinality");
        if (Objects.nonNull(maxCardinality) && size > maxCardinality) {
            reportIssue(assessment, issueKey, size, maxCardinality);
        }
    }

    /**
     * Length and format bounds applied to every locale entry of a multilingual value, so a name
     * that is well-formed in Serbian and stubbed in English is reported once for the entry that
     * offends rather than once for the field.
     */
    private void checkMultilingualValue(DataQualityAssessment assessment, String missingKey,
                                        String minLengthKey, String maxLengthKey,
                                        String patternKey,
                                        List<MultilingualContentDTO> content) {
        if (!hasMultilingualValue(content)) {
            reportIssue(assessment, missingKey);
            return;
        }

        content.forEach(entry -> {
            var value = entry.getContent();

            // A locale entry whose content canonicalized to null is an absent value, not a short
            // one - the length and format bounds would say nothing useful about it.
            if (!StringUtil.valueExists(value)) {
                reportIssue(assessment, missingKey);
                return;
            }

            checkMinLength(assessment, minLengthKey, value);
            checkMaxLength(assessment, maxLengthKey, value);
            checkPattern(assessment, patternKey, value);
        });
    }

    /**
     * Duplicate checks run only for identifiers that passed their own length and format rules -
     * records that share a malformed value do not share an identifier.
     */
    private boolean noneReported(DataQualityAssessment assessment, String... issueKeys) {
        var keys = Set.of(issueKeys);

        return Objects.isNull(assessment.getIssues()) ||
            assessment.getIssues().stream().noneMatch(issue -> keys.contains(issue.getKey()));
    }

    private void checkUnique(DataQualityAssessment assessment, String issueKey,
                             QualityIdentifierField field, String value, Integer entityId) {
        if (!StringUtil.valueExists(value)) {
            return;
        }

        uniquenessCheckers.stream()
            .filter(checker ->
                checker.entityType().equals(assessment.getRevision().getEntityType()))
            .findFirst()
            .filter(checker -> checker.isDuplicate(field, value, entityId))
            .ifPresent(checker -> reportIssue(assessment, issueKey, value));
    }

    /**
     * A funding without a project pays for a person's position, so there is no project to compare.
     */
    private void checkGrantAgreementProject(DataQualityAssessment assessment,
                                            FundingQualityViewDTO dto) {
        var grantAgreementId = dto.getGrantAgreementId();

        if (!StringUtil.valueExists(grantAgreementId) || Objects.isNull(dto.getProjectId())) {
            return;
        }

        var linkedToOtherProject = uniquenessCheckers.stream()
            .filter(checker ->
                checker.entityType().equals(assessment.getRevision().getEntityType()))
            .anyMatch(checker -> checker.isGrantAgreementLinkedToOtherProject(grantAgreementId,
                dto.getProjectId(), dto.getId()));

        if (linkedToOtherProject) {
            reportIssue(assessment, "fundingGrantAgreementIdLinkedToMultipleProjects",
                grantAgreementId);
        }
    }

    /**
     * Other identifiers are kept outside the revision snapshot, so the checker reads them from the
     * database. The identifier code comes from the profile, the migrator owns the constant.
     */
    private void checkSciProjIdentifier(DataQualityAssessment assessment,
                                        FundingQualityViewDTO dto) {
        // TODO: extend to "SciPROJ id OR funding.project.nationalId" (needs a project lookup
        //  through the SPI)
        var issueKey = "fundingSciProjIdMissing";
        var identifierCode = getStringConstraint(assessment, issueKey, "identifierCode");

        if (Objects.isNull(identifierCode) || Objects.isNull(dto.getId())) {
            return;
        }

        var present = uniquenessCheckers.stream()
            .filter(checker ->
                checker.entityType().equals(assessment.getRevision().getEntityType()))
            .anyMatch(checker -> checker.hasOtherIdentifier(dto.getId(), identifierCode));

        if (!present) {
            reportIssue(assessment, issueKey, identifierCode);
        }
    }

    private void checkMinYear(DataQualityAssessment assessment, String issueKey, LocalDate date) {
        if (Objects.isNull(date)) {
            return;
        }

        var minYear = getIntConstraint(assessment, issueKey, "minYear");
        if (Objects.nonNull(minYear) && date.getYear() < minYear) {
            reportIssue(assessment, issueKey, date, minYear);
        }
    }

    private void checkMaxYearsAfter(DataQualityAssessment assessment, String issueKey,
                                    LocalDate date, LocalDate reference) {
        if (Objects.isNull(date) || Objects.isNull(reference)) {
            return;
        }

        var maxYears = getIntConstraint(assessment, issueKey, "maxYears");
        if (Objects.nonNull(maxYears) && date.isAfter(reference.plusYears(maxYears))) {
            reportIssue(assessment, issueKey, date, maxYears);
        }
    }

    private void reportIfBefore(DataQualityAssessment assessment, String issueKey, LocalDate date,
                                LocalDate reference) {
        if (Objects.nonNull(date) && Objects.nonNull(reference) && date.isBefore(reference)) {
            reportIssue(assessment, issueKey, date, reference);
        }
    }

    private void reportIfAfter(DataQualityAssessment assessment, String issueKey, LocalDate date,
                               LocalDate reference) {
        if (Objects.nonNull(date) && Objects.nonNull(reference) && date.isAfter(reference)) {
            reportIssue(assessment, issueKey, date, reference);
        }
    }

    private void checkMinYear(DataQualityAssessment assessment, String issueKey,
                              FlexibleDate date) {
        if (!FlexibleDate.isValidCalendarDate(date)) {
            return;
        }

        var minYear = getIntConstraint(assessment, issueKey, "minYear");
        if (Objects.nonNull(minYear) && date.getYear() < minYear) {
            reportIssue(assessment, issueKey, FlexibleDate.toISOString(date), minYear);
        }
    }

    private void checkMaxFutureYears(DataQualityAssessment assessment, String issueKey,
                                     FlexibleDate date) {
        var start = FlexibleDate.toLocalDate(date);
        if (Objects.isNull(start)) {
            return;
        }

        var maxFutureYears = getIntConstraint(assessment, issueKey, "maxFutureYears");
        if (Objects.nonNull(maxFutureYears) &&
            start.isAfter(LocalDate.now().plusYears(maxFutureYears))) {
            reportIssue(assessment, issueKey, FlexibleDate.toISOString(date), maxFutureYears);
        }
    }

    private void checkMaxYearsAfter(DataQualityAssessment assessment, String issueKey,
                                    FlexibleDate date, FlexibleDate reference) {
        var start = FlexibleDate.toLocalDate(date);
        var referenceEnd = FlexibleDate.toLocalDateEnd(reference);
        if (Objects.isNull(start) || Objects.isNull(referenceEnd)) {
            return;
        }

        var maxYears = getIntConstraint(assessment, issueKey, "maxYears");
        if (Objects.nonNull(maxYears) && start.isAfter(referenceEnd.plusYears(maxYears))) {
            reportIssue(assessment, issueKey, FlexibleDate.toISOString(date), maxYears);
        }
    }

    private void reportIfBefore(DataQualityAssessment assessment, String issueKey,
                                FlexibleDate date, FlexibleDate reference) {
        if (FlexibleDate.isValidCalendarDate(date) && FlexibleDate.isValidCalendarDate(reference) &&
            !FlexibleDate.isRangeOrdered(reference, date)) {
            reportIssue(assessment, issueKey, FlexibleDate.toISOString(date),
                FlexibleDate.toISOString(reference));
        }
    }

    private void reportIfAfter(DataQualityAssessment assessment, String issueKey,
                               FlexibleDate date, FlexibleDate reference) {
        if (FlexibleDate.isValidCalendarDate(date) && FlexibleDate.isValidCalendarDate(reference) &&
            !FlexibleDate.isRangeOrdered(date, reference)) {
            reportIssue(assessment, issueKey, FlexibleDate.toISOString(date),
                FlexibleDate.toISOString(reference));
        }
    }

    private boolean hasAnyIdentifier(Collection<String> identifiers, String... values) {
        return Arrays.stream(values).anyMatch(StringUtil::valueExists) ||
            CollectionOperations.containsValues(identifiers);
    }

    private void reportIfMissing(DataQualityAssessment assessment, String issueKey, Object value,
                                 Object... params) {
        if (Objects.isNull(value)) {
            reportIssue(assessment, issueKey, params);
        }
    }

    @Nullable
    private Integer getIntConstraint(DataQualityAssessment assessment, String issueKey,
                                     String constraintKey) {
        var value = DataQualityAssessmentConfigurationLoader.getConstraint(
            assessment.getProfileName(), assessment.getProfileVersion(), issueKey, constraintKey);

        return value instanceof Number number ? number.intValue() : null;
    }

    @Nullable
    private Double getDoubleConstraint(DataQualityAssessment assessment, String issueKey,
                                       String constraintKey) {
        var value = DataQualityAssessmentConfigurationLoader.getConstraint(
            assessment.getProfileName(), assessment.getProfileVersion(), issueKey, constraintKey);

        return value instanceof Number number ? number.doubleValue() : null;
    }

    @Nullable
    private String getStringConstraint(DataQualityAssessment assessment, String issueKey,
                                       String constraintKey) {
        var value = DataQualityAssessmentConfigurationLoader.getConstraint(
            assessment.getProfileName(), assessment.getProfileVersion(), issueKey, constraintKey);

        return value instanceof String string && !string.isBlank() ? string : null;
    }

    @Nullable
    private Pattern getPatternConstraint(DataQualityAssessment assessment, String issueKey) {
        var value = DataQualityAssessmentConfigurationLoader.getConstraint(
            assessment.getProfileName(), assessment.getProfileVersion(), issueKey, "pattern");

        if (!(value instanceof String pattern)) {
            return null;
        }

        return compiledPatternCache.computeIfAbsent(pattern, Pattern::compile);
    }

    private void reportIssue(DataQualityAssessment assessment, String issueKey, Object... params) {
        if (Objects.isNull(assessment.getIssues())) {
            assessment.setIssues(new ArrayList<>());
        }

        var severityAndDimension =
            DataQualityAssessmentConfigurationLoader.getIssueSeverityAndDimension(
                assessment.getProfileName(),
                assessment.getProfileVersion(),
                issueKey
            );

        if (Objects.isNull(severityAndDimension)) {
            return;
        }

        assessment.getIssues().add(
            ConstraintEvaluationResult.builder()
                .key(issueKey)
                .parameters(Arrays.stream(params)
                    .map(String::valueOf)
                    .toList())
                .severity(severityAndDimension.a)
                .dimension(severityAndDimension.b)
                .blocking(severityAndDimension.c)
                .build()
        );
    }

    private void finishUpAssessment(DataQualityAssessment assessment, List<String> targets) {
        assessment.setFinishedAt(Instant.now());

        computeRuleCounts(assessment, targets);

        var scoringTargets = scoringTargets(targets);

        double totalPoints = DataQualityAssessmentConfigurationLoader.getTotalPointsWeighed(
            assessment.getProfileName(),
            assessment.getProfileVersion(),
            scoringTargets
        );

        double totalPointsFair =
            DataQualityAssessmentConfigurationLoader.getTotalPointsWeighedFair(
                assessment.getProfileName(),
                assessment.getProfileVersion(),
                scoringTargets
            );

        assessment.setTotalPoints(totalPoints);
        assessment.setTotalPointsFair(totalPointsFair);

        var deductions = computeDeductions(assessment);

        double achievedPoints = totalPoints - deductions.points();
        double achievedFairPoints = totalPointsFair - deductions.fairPoints();

        assessment.setAchievedPointsNormalised(achievedPoints);
        assessment.setAchievedFairPointsNormalised(achievedFairPoints);

        assessment.setDimensionScores(
            computeDimensionScores(assessment, scoringTargets, deductions.perDimension()));

        assessment.setQualityScore(percentage(achievedPoints, totalPoints));
        assessment.setQualityScoreFair(percentage(achievedFairPoints, totalPointsFair));

        assessment.setValid(
            assessment.getIssues().stream()
                .noneMatch(ConstraintEvaluationResult::isBlocking));

        assessment.setPublicationCandidate(assessment.getValid() && assessment.getQualityScore() >=
            DataQualityAssessmentConfigurationLoader.getProfile(assessment.getProfileName(),
                assessment.getProfileVersion()).minimumRequiredScore());

    }

    private void computeRuleCounts(DataQualityAssessment assessment, List<String> targets) {
        assessment.setErrorFailedRules(
            (int) assessment.getIssues().stream()
                .filter(i -> i.getSeverity() == IssueSeverity.ERROR)
                .count());

        assessment.setWarningFailedRules(
            (int) assessment.getIssues().stream()
                .filter(i -> i.getSeverity() == IssueSeverity.WARNING)
                .count());

        assessment.setInfoFailedRules(
            (int) assessment.getIssues().stream()
                .filter(i -> i.getSeverity() == IssueSeverity.INFO)
                .count());

        assessment.setBlockingFailedRules(
            (int) assessment.getIssues().stream()
                .filter(ConstraintEvaluationResult::isBlocking)
                .count());

        var distinctFailedRules = (int) assessment.getIssues().stream()
            .filter(i -> i.getSeverity() == IssueSeverity.ERROR ||
                i.getSeverity() == IssueSeverity.WARNING)
            .map(ConstraintEvaluationResult::getKey)
            .distinct()
            .count();

        assessment.setPassedRules(
            DataQualityAssessmentConfigurationLoader.getTotalRuleCount(
                assessment.getProfileName(),
                assessment.getProfileVersion(),
                targets)
                - distinctFailedRules
        );
    }

    private List<String> scoringTargets(List<String> targets) {
        return targets.stream().filter(this::isScoringTarget).toList();
    }

    private boolean isScoringTarget(String target) {
        return Objects.isNull(target) ||
            NON_SCORING_TARGETS.stream().noneMatch(target::startsWith);
    }

    private Deductions computeDeductions(DataQualityAssessment assessment) {
        return computeDeductions(assessment, assessment.getIssues());
    }

    private Deductions computeDeductions(DataQualityAssessment assessment,
                                         List<ConstraintEvaluationResult> issues) {
        double deductedPoints = 0;
        double deductedFairPoints = 0;

        EnumMap<QualityDimension, Double> deductedPerDimension =
            new EnumMap<>(QualityDimension.class);

        var distinctKeys = issues.stream()
            .map(ConstraintEvaluationResult::getKey)
            .distinct()
            .toList();

        for (var issueKey : distinctKeys) {
            var remark = scoringRemark(assessment, issueKey);

            if (Objects.isNull(remark)) {
                continue;
            }

            double weightedPoints =
                DataQualityAssessmentConfigurationLoader.getWeightedPoints(
                    assessment.getProfileName(),
                    assessment.getProfileVersion(),
                    remark
                );

            deductedPoints += weightedPoints;

            deductedPerDimension.merge(
                remark.dimension(),
                weightedPoints,
                Double::sum);

            if (remark.usedForFairCompliance()) {
                deductedFairPoints += weightedPoints;
            }
        }

        return new Deductions(deductedPoints, deductedFairPoints, deductedPerDimension);
    }

    private EnumMap<QualityDimension, DimensionScore> computeDimensionScores(
        DataQualityAssessment assessment, List<String> targets,
        EnumMap<QualityDimension, Double> deductedPerDimension) {

        EnumMap<QualityDimension, DimensionScore> dimensionScores =
            new EnumMap<>(QualityDimension.class);

        for (var dimension : QualityDimension.values()) {
            double dimensionTotal =
                DataQualityAssessmentConfigurationLoader
                    .getTotalPointsWeighed(
                        assessment.getProfileName(),
                        assessment.getProfileVersion(),
                        targets,
                        dimension
                    );

            if (dimensionTotal == 0) {
                dimensionTotal = 100.00;
            }

            double achieved =
                dimensionTotal - deductedPerDimension.getOrDefault(dimension, 0.0);

            dimensionScores.put(
                dimension,
                new DimensionScore(
                    dimensionTotal,
                    achieved,
                    percentage(achieved, dimensionTotal)));
        }

        return dimensionScores;
    }

    private void scoreActivity(DataQualityAssessment assessment, int issuesBeforeActivity) {
        var activityIssues = activityIssuesRaisedSince(assessment, issuesBeforeActivity);

        var deductions = computeDeductions(assessment, activityIssues);

        var totalPoints = DataQualityAssessmentConfigurationLoader.getTotalPointsWeighed(
            assessment.getProfileName(), assessment.getProfileVersion(), ACTIVITY_TARGETS);

        var score = percentage(totalPoints - deductions.points(), totalPoints);

        assessment.setActivityScoreSum(assessment.getActivityScoreSum() + score);

        accumulateActivityDimensionScores(assessment, deductions.perDimension());
        accumulateActivityFairScore(assessment, deductions.fairPoints());

        countActivityIssuesBySeverity(assessment, activityIssues);

        // The same two conditions the record itself is judged by, applied to one activity.
        var blocked = activityIssues.stream().anyMatch(ConstraintEvaluationResult::isBlocking);
        var minimumRequiredScore = DataQualityAssessmentConfigurationLoader.getProfile(
            assessment.getProfileName(), assessment.getProfileVersion()).minimumRequiredScore();

        if (!blocked && score >= minimumRequiredScore) {
            assessment.setActivityPublicationCandidatesCount(
                assessment.getActivityPublicationCandidatesCount() + 1);
        }
    }

    private List<ConstraintEvaluationResult> activityIssuesRaisedSince(
        DataQualityAssessment assessment, int issuesBeforeActivity) {

        return assessment.getIssues()
            .subList(issuesBeforeActivity, assessment.getIssues().size())
            .stream()
            .filter(issue -> isActivityRule(assessment, issue.getKey()))
            .toList();
    }

    private void accumulateActivityDimensionScores(
        DataQualityAssessment assessment,
        EnumMap<QualityDimension, Double> deductedPerDimension) {

        for (var dimension : QualityDimension.values()) {
            var dimensionTotal = DataQualityAssessmentConfigurationLoader.getTotalPointsWeighed(
                assessment.getProfileName(), assessment.getProfileVersion(), ACTIVITY_TARGETS,
                dimension);

            var score = percentage(
                dimensionTotal - deductedPerDimension.getOrDefault(dimension, 0.0),
                dimensionTotal);

            assessment.getActivityDimensionScoreSums().merge(dimension, score, Double::sum);
        }
    }

    private void accumulateActivityFairScore(DataQualityAssessment assessment,
                                             double deductedFairPoints) {
        var totalFairPoints = DataQualityAssessmentConfigurationLoader.getTotalPointsWeighedFair(
            assessment.getProfileName(), assessment.getProfileVersion(), ACTIVITY_TARGETS);

        assessment.setActivityFairScoreSum(assessment.getActivityFairScoreSum() +
            percentage(totalFairPoints - deductedFairPoints, totalFairPoints));
    }

    private boolean isActivityRule(DataQualityAssessment assessment, String ruleKey) {
        var remark = DataQualityAssessmentConfigurationLoader.getIssue(
            assessment.getProfileName(), assessment.getProfileVersion(), ruleKey);

        return Objects.nonNull(remark) && Objects.nonNull(remark.target()) &&
            remark.target().startsWith(ACTIVITY_TARGET);
    }

    private void countActivityIssuesBySeverity(DataQualityAssessment assessment,
                                               List<ConstraintEvaluationResult> activityIssues) {
        for (var issue : activityIssues) {
            switch (issue.getSeverity()) {
                case ERROR -> assessment.setActivityErrorIssues(
                    assessment.getActivityErrorIssues() + 1);
                case WARNING -> assessment.setActivityWarningIssues(
                    assessment.getActivityWarningIssues() + 1);
                case INFO -> assessment.setActivityInfoIssues(
                    assessment.getActivityInfoIssues() + 1);
            }
        }
    }

    @Nullable
    private DataQualityAssessmentConfigurationLoader.DataQualityRemark scoringRemark(
        DataQualityAssessment assessment, String ruleKey) {
        var remark = DataQualityAssessmentConfigurationLoader.getIssue(
            assessment.getProfileName(), assessment.getProfileVersion(), ruleKey);

        return Objects.isNull(remark) || !isScoringTarget(remark.target()) ? null : remark;
    }

    private double percentage(double achieved, double total) {
        if (total == 0) {
            return 100.0;
        }

        var percentage = achieved / total * 100.0;

        if (percentage < 0.0 || percentage > 100.0) {
            log.warn(
                "Quality percentage {} out of range, achieved {} of total {}.",
                percentage, achieved, total);
        }

        return Math.clamp(percentage, 0.0, 100.0);
    }

    private record Deductions(
        double points,
        double fairPoints,
        EnumMap<QualityDimension, Double> perDimension
    ) {
    }
}
