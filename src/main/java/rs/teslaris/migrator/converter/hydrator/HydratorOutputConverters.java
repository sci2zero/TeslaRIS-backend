package rs.teslaris.migrator.converter.hydrator;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.document.DocumentDTO;
import rs.teslaris.core.dto.document.JournalPublicationDTO;
import rs.teslaris.core.dto.document.MonographDTO;
import rs.teslaris.core.dto.document.MonographPublicationDTO;
import rs.teslaris.core.dto.document.PerformanceRelatedOutputDTO;
import rs.teslaris.core.dto.document.PersonDocumentContributionDTO;
import rs.teslaris.core.dto.document.PersonEventContributionDTO;
import rs.teslaris.core.dto.document.ProceedingsPublicationDTO;
import rs.teslaris.core.dto.document.ThesisDTO;
import rs.teslaris.core.dto.person.PersonNameDTO;
import rs.teslaris.core.model.document.DocumentContributionType;
import rs.teslaris.core.model.document.EventContributionType;
import rs.teslaris.core.model.document.JournalPublicationType;
import rs.teslaris.core.model.document.MonographPublicationType;
import rs.teslaris.core.model.document.MonographType;
import rs.teslaris.core.model.document.PerformanceRelatedOutputType;
import rs.teslaris.core.model.document.ProceedingsPublicationType;
import rs.teslaris.core.model.document.PublicationStatus;
import rs.teslaris.core.model.document.ThesisType;
import rs.teslaris.core.service.interfaces.commontypes.CountryService;
import rs.teslaris.migrator.model.hydrator.HydratorCVModel;
import rs.teslaris.migrator.util.InvalidSourceValueException;
import rs.teslaris.migrator.util.MigrationEntityType;
import rs.teslaris.migrator.util.MigrationLog;

/**
 * Converters for the curriculum output kinds this PoC supports.
 * <p>
 * Contributions link the curriculum owner and co-authors with an already migrated Ciência ID to
 * their persons; everyone else is kept name-only.
 */
@Component
@RequiredArgsConstructor
public class HydratorOutputConverters {

    private static final Pattern ET_AL = Pattern.compile("et\\.?\\s*al\\.?",
        Pattern.CASE_INSENSITIVE);

    // relationship-type code of a container's identifier (journal ISSN, book ISBN)
    private static final String PART_OF = "PD";

    private static final String ISSN_CODE = "issn";

    private static final String ISBN_CODE = "isbn";

    private static final Pattern ISBN_PREFIX = Pattern.compile("^ISBN[-:\\s]*",
        Pattern.CASE_INSENSITIVE);

    // The ISBN format core accepts on a monograph
    private static final Pattern VALID_ISBN =
        Pattern.compile("^(?:(?:\\d[\\ |-]?){9}[\\dX]|(?:\\d[\\ |-]?){13})$");

    private static final String HANDLE_CODE = "handle";

    private static final String DOI_CODE = "doi";

    private static final Pattern DOI_URI =
        Pattern.compile("^https?://(?:dx\\.)?doi\\.org/10\\.", Pattern.CASE_INSENSITIVE);

    private static final String OTHER_ID_CODE = "other-id";

    // "No id" answers written into other-id, not values
    private static final Pattern OTHER_ID_PLACEHOLDER = Pattern.compile(
        "^(?:n/?a|nd|none|not available|n[aã]o(?: possui)?|-+)$",
        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    // Internal id of the source system, not a real PID - expected on almost every output
    private static final String SOURCE_WORK_ID_CODE = "source-work-id";

    private static final String NOT_INFORMED = "Not informed";

    private static final int MIN_THESIS_TITLE_LENGTH = 5;

    private static final Set<String> NO_THESIS_TITLES = Set.of("semtese", "notapplicable");

    /**
     * CW-001-MAP-000821: examination-role codes. The crosswalk defaults to BOARD_MEMBER
     * (MAP-000816) and defines no vocabulary; an arguer ("arguente") is the defence opponent.
     */
    private static final Map<String, DocumentContributionType> EXAMINATION_ROLES = Map.of(
        "A", DocumentContributionType.ARGUER,
        "AP", DocumentContributionType.ARGUER,
        "O", DocumentContributionType.ADVISOR,
        "V", DocumentContributionType.BOARD_MEMBER,
        "P", DocumentContributionType.BOARD_MEMBER
    );

    private static final String JURY_PRESIDENT = "P";

    /**
     * CW-001-MAP-000067: identifier types of the work itself, the document field each one fills,
     * and the format core accepts for it. Core rejects the whole document on a malformed
     * identifier, so a value failing the format is dropped here instead. The patterns mirror {@code
     * DocumentPublicationServiceImpl#setCommonIdentifiers}; keep them in sync.
     */
    private static final Map<String, IdentifierTarget> IDENTIFIER_TARGETS = Map.of(
        "doi", new IdentifierTarget((dto, doi) -> dto.setDoi(doi.toLowerCase()),
            "^10\\.\\d{4,9}\\/[-,._;()/:A-Z0-9]+$"),
        "eid", new IdentifierTarget(DocumentDTO::setScopusId, "^\\d{6,12}$"),
        "wosuid", new IdentifierTarget(DocumentDTO::setWebOfScienceId, "\\d{15}$"),
        "pmid", new IdentifierTarget(DocumentDTO::setPubmedId, "^(?:\\d{1,8})$"),
        "arxiv", new IdentifierTarget(DocumentDTO::setArxivId,
            "^(?:\\d{4}\\.\\d{4,5}|[a-z\\-]+/\\d{7})$"),
        "ssrn", new IdentifierTarget(DocumentDTO::setSsrnId, "^(?:\\d+)$"),
        "handle", new IdentifierTarget(DocumentDTO::setHandleId,
            "^(?:\\d{2}\\.\\d{3,}\\.\\d+/\\S+)$")
    );

    // Prefixes the source keeps on an id that core stores bare (DOI, Scopus EID, WoS UID)
    private static final Map<String, Pattern> IDENTIFIER_PREFIXES = Map.of(
        "doi",
        Pattern.compile("^(?:(?:https?://)?(?:dx\\.)?doi\\.org/|doi\\s*[:.]?|/(?=10\\.))\\s*",
            Pattern.CASE_INSENSITIVE),
        "eid", Pattern.compile("^2-s2\\.0-", Pattern.CASE_INSENSITIVE),
        "wosuid", Pattern.compile("^(?:WOS|ISI):", Pattern.CASE_INSENSITIVE)
    );

    private static final Map<String, PublicationStatus> PUBLICATION_STATUSES = Map.of(
        "PBD", PublicationStatus.PUBLISHED,
        "APB", PublicationStatus.ACCEPTED,
        "SBT", PublicationStatus.SUBMITTED,
        "NPR", PublicationStatus.IN_PRINT,
        "ERV", PublicationStatus.IN_REVIEW
    );

    /**
     * CW-001-MAP-000065: authoring / editing role codes of the curriculum owner.
     */
    private static final Map<String, DocumentContributionType> OWNER_ROLES = Map.of(
        "AT", DocumentContributionType.AUTHOR,
        "CA", DocumentContributionType.AUTHOR,
        "ED", DocumentContributionType.EDITOR,
        "CE", DocumentContributionType.EDITOR,
        "EC", DocumentContributionType.INVITED_EDITOR,
        "EA", DocumentContributionType.ASSOCIATED_EDITOR,
        "TD", DocumentContributionType.TRANSLATOR,
        "PS", DocumentContributionType.ASSISTANT_STAFF
    );

    // Every output type has its own CIÊNCIA VITAE rule for the same source field
    private static final Map<MigrationEntityType, OutputRules> OUTPUT_RULES = Map.of(
        MigrationEntityType.JOURNAL_PUBLICATION, new OutputRules(62, 67, 68, 69),
        MigrationEntityType.PROCEEDINGS_PUBLICATION, new OutputRules(76, 85, 86, 88),
        MigrationEntityType.CONFERENCE_ABSTRACT, new OutputRules(380, 382, 383, 384),
        MigrationEntityType.CONFERENCE_POSTER, new OutputRules(389, 391, 392, 393),
        MigrationEntityType.MONOGRAPH_PUBLICATION, new OutputRules(154, 160, 161, 163),
        MigrationEntityType.MONOGRAPH, new OutputRules(116, 122, 123, 125),
        // Slides carry only the presentation date and the presenters
        MigrationEntityType.CONFERENCE_PRESENTATION, new OutputRules(90, 90, 91, 90),
        MigrationEntityType.THESIS, new OutputRules(212, 214, 215, 217)
    );

    private final HydratorConversionUtil conversionUtil;

    private final HydratorJournalResolver journalResolver;

    private final HydratorPersonResolver personResolver;

    private final HydratorInstitutionResolver institutionResolver;

    private final CountryService countryService;

    private final MigrationLog migrationLog;


    public JournalPublicationDTO toJournalPublication(HydratorCVModel.Curriculum record,
                                                      HydratorCVModel.Output output) {
        var article = output.journalArticle();

        if (Objects.isNull(article) || isBlank(article.articleTitle())) {
            return null;
        }

        var language = languageOf(record);
        var dto = new JournalPublicationDTO();

        applyCommonFields(dto, record, output, MigrationEntityType.JOURNAL_PUBLICATION,
            article.articleTitle(), language, article.publicationDate(), article.url(),
            article.authors(), article.authoringRole());
        applyIdentifiers(dto, record, output, MigrationEntityType.JOURNAL_PUBLICATION,
            article.identifiers(), null);
        applyPublicationFields(dto, record, output, MigrationEntityType.JOURNAL_PUBLICATION,
            language, article.keywords(), article.publicationStatus(),
            article.researchClassifications());
        dto.setPeerReviewed(isTrue(article.refereed()));
        dto.setOpenAccess(isTrue(article.openAccess()));
        applyLocation(dto, language, article.publicationLocation());

        dto.setJournalPublicationType(JournalPublicationType.RESEARCH_ARTICLE);
        dto.setVolume(article.volume());
        dto.setIssue(article.issue());
        dto.setStartPage(article.pageFrom());
        dto.setEndPage(article.pageTo());

        ensureOwnerContribution(dto, record, output, MigrationEntityType.JOURNAL_PUBLICATION,
            article.authoringRole());

        return dto;
    }

    // Called on creation, so skipped or filtered articles create no journal stubs
    Integer journalId(HydratorCVModel.Curriculum record, HydratorCVModel.Output output) {
        var article = output.journalArticle();

        return journalResolver.resolveOrCreate(article.journal(),
            partOfIdentifier(article.identifiers(), ISSN_CODE), languageOf(record),
            outputKey(record, output));
    }

    /**
     * CW-001-MAP-000071: the paper only; its proceedings and conference are resolved when it is
     * created (see {@link HydratorProceedingsResolver}), as core overwrites the paper's date and
     * status from the proceedings anyway.
     */
    public ProceedingsPublicationDTO toProceedingsPublication(HydratorCVModel.Curriculum record,
                                                              HydratorCVModel.Output output) {
        var paper = output.conferencePaper();

        if (Objects.isNull(paper) || isBlank(paper.paperTitle())) {
            return null;
        }

        var language = languageOf(record);
        var dto = new ProceedingsPublicationDTO();
        var entityType = MigrationEntityType.PROCEEDINGS_PUBLICATION;

        applyCommonFields(dto, record, output, entityType, paper.paperTitle(), language,
            paper.conferenceDate(), null, paper.authors(), paper.authoringRole());
        applyIdentifiers(dto, record, output, entityType, paper.identifiers(), ISBN_CODE);
        applyPublicationFields(dto, record, output, entityType, language, paper.keywords(),
            paper.publicationStatus(), paper.researchClassifications());

        dto.setProceedingsPublicationType(ProceedingsPublicationType.REGULAR_FULL_ARTICLE);
        dto.setStartPage(paper.pageFrom());
        dto.setEndPage(paper.pageTo());

        ensureOwnerContribution(dto, record, output, MigrationEntityType.PROCEEDINGS_PUBLICATION,
            paper.authoringRole());

        return dto;
    }

    // CW-001-MAP-000370…385
    public ProceedingsPublicationDTO toConferenceAbstract(HydratorCVModel.Curriculum record,
                                                          HydratorCVModel.Output output) {
        var conferenceAbstract = output.conferenceAbstract();

        if (Objects.isNull(conferenceAbstract) || isBlank(conferenceAbstract.articleTitle())) {
            return null;
        }

        var language = languageOf(record);
        var dto = new ProceedingsPublicationDTO();
        var entityType = MigrationEntityType.CONFERENCE_ABSTRACT;

        applyCommonFields(dto, record, output, entityType, conferenceAbstract.articleTitle(),
            language, conferenceAbstract.publicationDate(), null, conferenceAbstract.authors(),
            conferenceAbstract.authoringRole());
        applyIdentifiers(dto, record, output, entityType, conferenceAbstract.identifiers(),
            ISBN_CODE);
        applyPublicationFields(dto, record, output, entityType, language,
            conferenceAbstract.keywords(), conferenceAbstract.publicationStatus(),
            conferenceAbstract.researchClassifications());

        dto.setProceedingsPublicationType(ProceedingsPublicationType.REGULAR_ABSTRACT_ARTICLE);
        dto.setStartPage(conferenceAbstract.pageFrom());
        dto.setEndPage(conferenceAbstract.pageTo());

        ensureOwnerContribution(dto, record, output, MigrationEntityType.CONFERENCE_ABSTRACT,
            conferenceAbstract.authoringRole());

        return dto;
    }

    // CW-001-MAP-000386…394: the poster only; its conference is resolved when it is created
    public PerformanceRelatedOutputDTO toConferencePoster(HydratorCVModel.Curriculum record,
                                                          HydratorCVModel.Output output) {
        var poster = output.conferencePoster();

        if (Objects.isNull(poster) || isBlank(poster.title())) {
            return null;
        }

        var language = languageOf(record);
        var dto = new PerformanceRelatedOutputDTO();
        var entityType = MigrationEntityType.CONFERENCE_POSTER;

        applyCommonFields(dto, record, output, entityType, poster.title(), language,
            poster.conferenceDate(), null, poster.authors(), poster.authoringRole());
        applyIdentifiers(dto, record, output, entityType, poster.identifiers(), null);
        dto.setKeywords(conversionUtil.multilingualContent(keywords(poster.keywords()), language));
        dto.setResearchAreasId(new HashSet<>(
            researchAreas(record, output, entityType, poster.researchClassifications())));
        dropPartOfIdentifiers(record, output, entityType, poster.identifiers(), null);

        dto.setType(PerformanceRelatedOutputType.POSTER);
        dto.getTitle().stream()
            .map(MultilingualContentDTO::getLanguageTagId)
            .filter(Objects::nonNull)
            .forEach(dto.getLanguageTagIds()::add);

        ensureOwnerContribution(dto, record, output, MigrationEntityType.CONFERENCE_POSTER,
            poster.authoringRole());
        addPresenters(dto, record, outputKey(record, output), entityType,
            HydratorMappingRule.cv(392), null);

        return dto;
    }

    /**
     * CW-001-MAP-000145…164: the chapter only; its book is resolved when it is created (see
     * {@link HydratorMonographResolver}), as core overwrites the chapter's date from the book.
     */
    public MonographPublicationDTO toBookChapter(HydratorCVModel.Curriculum record,
                                                 HydratorCVModel.Output output) {
        var chapter = output.bookChapter();

        if (Objects.isNull(chapter) || isBlank(chapter.chapterTitle())) {
            return null;
        }

        var language = languageOf(record);
        var dto = new MonographPublicationDTO();
        var entityType = MigrationEntityType.MONOGRAPH_PUBLICATION;

        applyCommonFields(dto, record, output, entityType, chapter.chapterTitle(), language,
            yearDate(chapter.publicationYear()), chapter.url(), chapter.authors(),
            chapter.authoringRole());
        applyIdentifiers(dto, record, output, entityType, chapter.identifiers(), ISBN_CODE);
        applyPublicationFields(dto, record, output, entityType, language, chapter.keywords(),
            chapter.publicationStatus(), chapter.researchClassifications());
        dropPartOfIdentifiers(record, output, entityType, chapter.identifiers(), ISBN_CODE);

        dto.setMonographPublicationType(MonographPublicationType.CHAPTER);
        dto.setPeerReviewed(isTrue(chapter.refereed()));
        dto.setStartPage(chapter.pageFrom());
        dto.setEndPage(chapter.pageTo());

        ensureOwnerContribution(dto, record, output, MigrationEntityType.MONOGRAPH_PUBLICATION,
            chapter.authoringRole());

        return dto;
    }

    /**
     * CW-001-MAP-000109…126: a research monograph, or an edited book when the owner is its editor.
     * Its publisher is resolved on creation, and a book already held by a chapter's stub fills that
     * stub instead (see {@link HydratorMonographResolver}).
     */
    public MonographDTO toBook(HydratorCVModel.Curriculum record, HydratorCVModel.Output output) {
        var book = output.book();

        if (Objects.isNull(book) || isBlank(book.title())) {
            return null;
        }

        var language = languageOf(record);
        var dto = new MonographDTO();
        var entityType = MigrationEntityType.MONOGRAPH;

        applyCommonFields(dto, record, output, entityType, book.title(), language,
            yearDate(book.publicationYear()), book.url(), book.authors(), book.authoringRole());
        applyIdentifiers(dto, record, output, entityType, book.identifiers(), ISBN_CODE);
        dropPartOfIdentifiers(record, output, entityType, book.identifiers(), ISBN_CODE);

        var contributions = new ArrayList<>(dto.getContributions());
        contributions.addAll(editorContributions(record, book.editors()));
        IntStream.range(0, contributions.size())
            .forEach(i -> contributions.get(i).setOrderNumber(i + 1));
        dto.setContributions(contributions);

        dto.setKeywords(conversionUtil.multilingualContent(keywords(book.keywords()), language));
        dto.setPublicationStatus(publicationStatus(book.publicationStatus()));
        dto.setPeerReviewed(isTrue(book.refereed()));
        dto.setMonographType(isEditorRole(book.authoringRole()) ? MonographType.EDITED_BOOK :
            MonographType.RESEARCH_MONOGRAPH);
        dto.setVolume(isBlank(book.volume()) ? null : book.volume().trim());
        dto.setNumberOfPages(numberOfPages(record, output, book.numberOfPages()));

        if (!isBlank(book.edition())) {
            dto.setEdition(conversionUtil.multilingualContent(book.edition(), language));
        }

        var isbns = new ArrayList<String>();
        bookIsbns(book.identifiers()).forEach(isbn -> {
            if (VALID_ISBN.matcher(isbn).matches()) {
                isbns.add(isbn);
            } else {
                dropValue(record, output, entityType, HydratorMappingRule.cv(122), isbn,
                    "invalid isbn format");
            }
        });
        dto.setPrintISBN(isbns.isEmpty() ? null : isbns.get(0));
        dto.setEisbn(isbns.size() > 1 ? isbns.get(1) : null);

        var languageId = conversionUtil.localeLanguageId(language);
        dto.setLanguageIds(Objects.isNull(languageId) ? new ArrayList<>() :
            new ArrayList<>(List.of(languageId)));
        applyLocation(dto, language, book.publicationLocation());

        dto.setResearchAreasId(new HashSet<>(
            researchAreas(record, output, entityType, book.researchClassifications())));

        ensureOwnerContribution(dto, record, output, MigrationEntityType.MONOGRAPH,
            book.authoringRole());

        return dto;
    }

    private boolean isEditorRole(HydratorCVModel.CodeValue role) {
        return DocumentContributionType.EDITOR.equals(ownerContributionType(role));
    }

    private Integer numberOfPages(HydratorCVModel.Curriculum record,
                                  HydratorCVModel.Output output, String value) {
        if (isBlank(value)) {
            return null;
        }

        try {
            return Integer.valueOf(value.trim());
        } catch (NumberFormatException e) {
            dropValue(record, output, MigrationEntityType.MONOGRAPH, HydratorMappingRule.cv(113),
                value, "invalid number of pages");
            return null;
        }
    }

    HydratorCVModel.DateInfo yearDate(String year) {
        return isBlank(year) ? null : new HydratorCVModel.DateInfo(year.trim(), null, null);
    }

    // CW-001-MAP-000160: a chapter has no ISBN of its own, so every ISBN on it is its book's
    List<String> bookIsbns(HydratorCVModel.OutputIdentifiers identifiers) {
        if (Objects.isNull(identifiers) || Objects.isNull(identifiers.identifier())) {
            return List.of();
        }

        return identifiers.identifier().stream()
            .filter(identifier -> Objects.nonNull(identifier) &&
                ISBN_CODE.equals(identifierCode(identifier)) && !isBlank(identifier.identifier()))
            .map(identifier -> ISBN_PREFIX.matcher(identifier.identifier().trim())
                .replaceFirst("").replaceFirst("[.,;\\s]+$", "").replaceAll("[\\s-]", "")
                .toUpperCase())
            .distinct()
            .toList();
    }

    // Identifiers of a container this output type has no place for
    private void dropPartOfIdentifiers(HydratorCVModel.Curriculum record,
                                       HydratorCVModel.Output output,
                                       MigrationEntityType entityType,
                                       HydratorCVModel.OutputIdentifiers identifiers,
                                       String containerCode) {
        if (Objects.isNull(identifiers) || Objects.isNull(identifiers.identifier())) {
            return;
        }

        identifiers.identifier().stream()
            .filter(identifier -> Objects.nonNull(identifier) && isPartOf(identifier) &&
                !isBlank(identifier.identifier()) &&
                !SOURCE_WORK_ID_CODE.equals(identifierCode(identifier)) &&
                !Objects.equals(containerCode, identifierCode(identifier)))
            .forEach(identifier -> migrationLog.valueDropped(HydratorSource.NAME,
                entityType.name(), outputKey(record, output),
                HydratorMappingRule.cv(OUTPUT_RULES.get(entityType).identifiers()),
                "part-of " + identifierCode(identifier) + " has no container: '" +
                    identifier.identifier().trim() + "'"));
    }

    /**
     * Drops the identifiers another document already holds, as core rejects the poster for them.
     * Posters often carry the DOI of the book or proceedings they were printed in.
     */
    void dropUsedIdentifiers(HydratorCVModel.Curriculum record, HydratorCVModel.Output output,
                             DocumentDTO dto, Integer ownerId) {
        migrationLog.valueDropped(HydratorSource.NAME,
            MigrationEntityType.CONFERENCE_POSTER.name(), outputKey(record, output),
            HydratorMappingRule.cv(OUTPUT_RULES.get(MigrationEntityType.CONFERENCE_POSTER)
                .identifiers()),
            String.format("identifier already used by document %d (doi='%s', scopus='%s', " +
                    "wos='%s', openAlex='%s')", ownerId, dto.getDoi(), dto.getScopusId(),
                dto.getWebOfScienceId(), dto.getOpenAlexId()));
        dto.setDoi(null);
        dto.setScopusId(null);
        dto.setWebOfScienceId(null);
        dto.setOpenAlexId(null);
    }

    /**
     * CW-001-MAP-000090/091: the paper's presentation as slides, held at a performance event of its
     * own (see {@link HydratorProceedingsResolver#createPresentationEvent}). TeslaRIS has no
     * TOPIC_OF document relation, so the slides are not linked to the paper.
     */
    public PerformanceRelatedOutputDTO toPresentation(HydratorCVModel.Curriculum record,
                                                      HydratorCVModel.Output output) {
        var paper = output.conferencePaper();

        if (Objects.isNull(paper) || isBlank(paper.paperTitle()) ||
            (Objects.isNull(conversionUtil.flexibleDate(paper.presentationDate())) &&
                !hasAuthors(paper.presenters()))) {
            return null;
        }

        var dto = new PerformanceRelatedOutputDTO();
        var entityType = MigrationEntityType.CONFERENCE_PRESENTATION;

        applyCommonFields(dto, record, output, entityType, paper.paperTitle(), languageOf(record),
            presentationDate(paper), null, null, null);
        dto.setType(PerformanceRelatedOutputType.SLIDES);
        dto.setContributions(new ArrayList<>());
        addPresenters(dto, record, outputKey(record, output), entityType,
            HydratorMappingRule.cv(91), paper.presenters());
        dto.getTitle().stream()
            .map(MultilingualContentDTO::getLanguageTagId)
            .filter(Objects::nonNull)
            .forEach(dto.getLanguageTagIds()::add);

        migrationLog.valueDropped(HydratorSource.NAME, entityType.name(),
            outputKey(record, output), HydratorMappingRule.cv(90),
            "no TOPIC_OF relation in TeslaRIS, slides are not linked to the paper");

        return dto;
    }

    // The presentation date, or the conference's when only the presenters are known
    HydratorCVModel.DateInfo presentationDate(HydratorCVModel.ConferencePaper paper) {
        return Objects.isNull(conversionUtil.flexibleDate(paper.presentationDate())) ?
            paper.conferenceDate() : paper.presentationDate();
    }

    public ThesisDTO toThesis(HydratorCVModel.Curriculum record, HydratorCVModel.Output output) {
        var dissertation = output.dissertation();

        if (Objects.isNull(dissertation) || isBlank(dissertation.title())) {
            return null;
        }

        var firstKey = dissertationKey(record, dissertation.title());
        if (!outputKey(record, output).equals(firstKey)) {
            migrationLog.valueDropped(HydratorSource.NAME, MigrationEntityType.THESIS.name(),
                outputKey(record, output), HydratorMappingRule.cv(212),
                "thesis not created (same dissertation as " + firstKey + ")");
            return null;
        }

        var language = languageOf(record);
        var dto = new ThesisDTO();
        var entityType = MigrationEntityType.THESIS;

        applyCommonFields(dto, record, output, entityType, dissertation.title(),
            language, dissertation.completionDate(), dissertation.url(),
            dissertation.authors(), null);
        applyIdentifiers(dto, record, output, entityType,
            dissertation.identifiers(), null);

        var classifications = researchClassifications(dissertation.researchClassifications());
        applyPublicationFields(dto, record, output, entityType, language, dissertation.keywords(),
            null, dissertation.researchClassifications());

        dto.setThesisType(thesisType(dissertation.degreeType()));
        dto.setThesisDefenceDate(defenceDate(dissertation.completionDate()));
        var key = outputKey(record, output);
        var institutions = dissertationInstitutions(record, dissertation, key);
        dto.setExternalOrganisationUnitName(conversionUtil.multilingualContent(
            institutionName(key, institutions, HydratorMappingRule.cv(209)), language));
        applyThesisInstitution(dto, key, institutions, HydratorMappingRule.cv(209));
        dto.setLanguageId(conversionUtil.localeLanguageId(language));
        dto.setWritingLanguageTagId(dto.getTitle().getFirst().getLanguageTagId());
        dto.getContributions().addAll(supervisorContributions(dissertation.supervisors(),
            outputKey(record, output), HydratorMappingRule.cv(216)));

        if (!classifications.isEmpty()) {
            applyScientificArea(dto, classifications.getFirst().value());
        }

        if (!isBlank(dissertation.numberOfVolumes())) {
            dto.setDescription(conversionUtil.multilingualContent(
                "Number of volumes: " + dissertation.numberOfVolumes().trim(), "en"));
        }

        dropValue(record, output, entityType, HydratorMappingRule.cv(211),
            dissertation.classification(),
            "classification vocabulary is not defined");

        ensureOwnerContribution(dto, record, output, MigrationEntityType.THESIS,
            null);

        return dto;
    }

    /**
     * The thesis of a concluded bachelor, master or PhD degree (CW-001-MAP-000038). The crosswalk
     * has no rule for degree theses, so the fields follow the dissertation output. The owner is the
     * author and the thesis supervisors are advisors.
     */
    public ThesisDTO toDegreeThesis(HydratorCVModel.Curriculum record,
                                    HydratorCVModel.Degree degree) {
        if (!isThesisDegree(degree) || Objects.nonNull(dissertationKey(record, degree))) {
            return null;
        }

        var key = degreeKey(record, degree);
        var firstKey = degreeThesisKey(record, degree);
        if (!key.equals(firstKey)) {
            migrationLog.valueDropped(HydratorSource.NAME,
                MigrationEntityType.PERSON_EDUCATION.name(), key, HydratorMappingRule.cv(38),
                "thesis not created (same thesis as " + firstKey + ")");
            return null;
        }

        var thesisType = HydratorDegreeTypes.thesisType(degree.degreeType());
        var language = languageOf(record);
        var dto = new ThesisDTO();
        var institutions = degreeThesisInstitutions(degree);

        dto.setTitle(conversionUtil.multilingualContent(degree.thesis().title(), language));
        dto.setSubTitle(List.of());
        dto.setDescription(List.of());
        dto.setKeywords(List.of());
        dto.setUris(new HashSet<>());
        dto.setDocumentDate(conversionUtil.flexibleDate(degree.endDate()));
        dto.setContributions(new ArrayList<>());

        var ownerName = personResolver.ownerName(record);
        if (Objects.nonNull(ownerName)) {
            dto.getContributions().add(contribution(DocumentContributionType.AUTHOR, 1,
                ownerName, personResolver.resolveOwner(record)));
        }

        dto.getContributions().addAll(
            supervisorContributions(degree.thesis().supervisors(), key,
                HydratorMappingRule.cv(38)));

        dto.setThesisType(thesisType);
        dto.setThesisDefenceDate(defenceDate(degree.endDate()));
        dto.setExternalOrganisationUnitName(conversionUtil.multilingualContent(
            institutionName(key, institutions, HydratorMappingRule.cv(209)), language));
        applyThesisInstitution(dto, key, institutions, HydratorMappingRule.cv(209));
        dto.setLanguageId(conversionUtil.localeLanguageId(language));
        dto.setWritingLanguageTagId(dto.getTitle().getFirst().getLanguageTagId());

        var classifications = researchClassifications(degree.researchClassifications());
        if (!classifications.isEmpty()) {
            applyScientificArea(dto, classifications.getFirst().value());
        }

        return dto;
    }

    /**
     * The student's thesis of a completed supervision (CW-001-MAP-000862 to 000874). The student
     * is kept by name only (MAP-000867) and the curriculum owner is the advisor, supervisor and
     * co-supervisor alike (MAP-000872), for the supervision period (MAP-000863, 000864).
     */
    public ThesisDTO toSupervisionThesis(HydratorCVModel.Curriculum record,
                                         HydratorCVModel.Service service) {
        var supervision = service.researchBasedDegreeSupervision();
        var key = supervisionKey(record, service);
        var language = languageOf(record);
        var dto = new ThesisDTO();

        dto.setTitle(conversionUtil.multilingualContent(supervision.thesisTitle(), language));
        dto.setSubTitle(List.of());
        dto.setDescription(List.of());
        dto.setKeywords(List.of());
        dto.setUris(new HashSet<>());
        dto.setDocumentDate(conversionUtil.flexibleDate(supervision.endDate()));
        dto.setContributions(new ArrayList<>());

        var studentName = conversionUtil.splitName(studentName(supervision), null);
        if (Objects.nonNull(studentName)) {
            dto.getContributions().add(contribution(DocumentContributionType.AUTHOR, 1,
                studentName, null));
        }

        var ownerName = personResolver.ownerName(record);
        if (Objects.nonNull(ownerName)) {
            var advisor = contribution(DocumentContributionType.ADVISOR, 2, ownerName,
                personResolver.resolveOwner(record));
            advisor.setDateFrom(supervisionDate(key, supervision.startDate(),
                HydratorMappingRule.cv(863)));
            advisor.setDateTo(supervisionDate(key, supervision.endDate(),
                HydratorMappingRule.cv(864)));
            dto.getContributions().add(advisor);
        }

        // CW-001-MAP-000873
        if (!isBlank(supervision.url())) {
            dto.getUris().add(supervision.url().trim());
        }

        dto.setThesisType(HydratorDegreeTypes.serviceThesisType(supervision.degreeType()));
        dto.setThesisDefenceDate(defenceDate(supervision.endDate()));
        dto.setExternalOrganisationUnitName(conversionUtil.multilingualContent(
            institutionName(key, supervision.academicInstitutions(), HydratorMappingRule.cv(874)),
            language));
        applyThesisInstitution(dto, key, supervision.academicInstitutions(),
            HydratorMappingRule.cv(874));
        dto.setLanguageId(conversionUtil.localeLanguageId(language));
        dto.setWritingLanguageTagId(dto.getTitle().getFirst().getLanguageTagId());

        return dto;
    }

    public String studentName(HydratorCVModel.Supervision supervision) {
        return Objects.isNull(supervision.studentName()) ? null :
            studentName(supervision.studentName().name());
    }

    // The student's name without the stray punctuation the source often carries ("Name. ", "Name¿")
    public String studentName(String value) {
        if (isBlank(value)) {
            return null;
        }

        var name = value.replaceAll("^[^\\p{L}]+|[^\\p{L}]+$", "");

        return name.isBlank() ? null : name;
    }

    // Service ids are unique only within a curriculum, hence the composite key
    public String supervisionKey(HydratorCVModel.Curriculum record,
                                 HydratorCVModel.Service service) {
        return record.id() + "#supervision#" + Objects.toString(service.id(), "unknown");
    }

    /**
     * The examined student's thesis (CW-001-MAP-000816 to 000827). The crosswalk keeps the thesis
     * by name only (MAP-000819); TeslaRIS needs a document, so it is created like a supervised
     * one, with the student by name and the curriculum owner in their examination role.
     */
    public ThesisDTO toExaminationThesis(HydratorCVModel.Curriculum record,
                                         HydratorCVModel.Service service) {
        var examination = service.graduateExamination();
        var key = examinationKey(record, service);
        var language = languageOf(record);
        var dto = new ThesisDTO();

        dto.setTitle(conversionUtil.multilingualContent(examination.theme(), language));
        dto.setSubTitle(List.of());
        dto.setDescription(List.of());
        dto.setKeywords(conversionUtil.multilingualContent(keywords(examination.keywords()),
            language));
        dto.setUris(new HashSet<>());
        dto.setDocumentDate(conversionUtil.flexibleDate(examination.date()));
        dto.setContributions(new ArrayList<>());

        var studentName = conversionUtil.splitName(studentName(examination.studentName()), null);
        if (Objects.nonNull(studentName)) {
            dto.getContributions().add(contribution(DocumentContributionType.AUTHOR, 1,
                studentName, null));
        }

        var classifications = researchClassifications(examination.researchClassifications());

        var ownerName = personResolver.ownerName(record);
        if (Objects.nonNull(ownerName)) {
            var role = Objects.isNull(examination.examinationRole()) ? "" :
                Objects.toString(examination.examinationRole().code(), "").trim();
            var examiner = contribution(
                EXAMINATION_ROLES.getOrDefault(role, DocumentContributionType.BOARD_MEMBER), 2,
                ownerName, personResolver.resolveOwner(record));
            examiner.setIsBoardPresident(JURY_PRESIDENT.equals(role));
            // CW-001-MAP-000826: the examiner's own research areas, on their contribution
            examiner.setResearchAreasId(new HashSet<>(conversionUtil.researchAreaIds(
                classifications, reason -> migrationLog.valueDropped(HydratorSource.NAME,
                    MigrationEntityType.THESIS_EXAMINATION.name(), key,
                    HydratorMappingRule.cv(826), reason))));
            dto.getContributions().add(examiner);
        }

        dto.setThesisType(HydratorDegreeTypes.serviceThesisType(examination.examinationDegree()));
        dto.setThesisDefenceDate(defenceDate(examination.date()));
        dto.setExternalOrganisationUnitName(conversionUtil.multilingualContent(
            institutionName(key, examination.institutions(), HydratorMappingRule.cv(825)),
            language));
        applyThesisInstitution(dto, key, examination.institutions(), HydratorMappingRule.cv(825));
        dto.setLanguageId(conversionUtil.localeLanguageId(language));
        dto.setWritingLanguageTagId(dto.getTitle().getFirst().getLanguageTagId());

        if (!classifications.isEmpty()) {
            applyScientificArea(dto, classifications.getFirst().value());
        }

        return dto;
    }

    public String examinationKey(HydratorCVModel.Curriculum record,
                                 HydratorCVModel.Service service) {
        return record.id() + "#examination#" + Objects.toString(service.id(), "unknown");
    }

    public String serviceKey(HydratorCVModel.Curriculum record, HydratorCVModel.Service service) {
        return record.id() + "#service#" + Objects.toString(service.id(), "unknown");
    }

    /**
     * CW-001-MAP-000945…956: an oral presentation. Its presenters are speakers on its event (see
     * {@link #speakerContributions}), its authors are the document's authors.
     */
    public PerformanceRelatedOutputDTO toNonResearchPresentation(HydratorCVModel.Curriculum record,
                                                                 HydratorCVModel.Service service) {
        var presentation = service.nonResearchPresentation();

        if (Objects.isNull(presentation) || isBlank(presentation.title())) {
            return null;
        }

        var key = serviceKey(record, service);
        var entityType = MigrationEntityType.PERFORMANCE_RELATED_OUTPUT;
        var dto = serviceOutput(record, PerformanceRelatedOutputType.NON_RESEARCH_PRESENTATION,
            presentation.title(), presentation.presentationDate(), null, null);

        dto.setContributions(contributions(record, key, entityType, HydratorMappingRule.cv(955),
            presentation.authors(), null));
        ensureOwnerContribution(dto, record, key, entityType, HydratorMappingRule.cv(955), null);
        addPresenters(dto, record, key, entityType, HydratorMappingRule.cv(956),
            presentation.presenters());

        if (Boolean.TRUE.equals(presentation.keynote())) {
            migrationLog.valueDropped(HydratorSource.NAME, entityType.name(), key,
                HydratorMappingRule.cv(953), "event contribution has no keynote flag");
        }

        if (Boolean.TRUE.equals(presentation.competitive())) {
            migrationLog.valueDropped(HydratorSource.NAME, entityType.name(), key,
                HydratorMappingRule.cv(954), "performance related output has no competitive flag");
        }

        return dto;
    }

    // CW-001-MAP-000956/952: every presenter is a speaker on the output's event, for the output's
    // date (Dragan, 2026-11-25)
    public List<PersonEventContributionDTO> speakerContributions(PerformanceRelatedOutputDTO output,
                                                                 HydratorCVModel.DateInfo date,
                                                                 Boolean invited) {
        var flexibleDate = conversionUtil.flexibleDate(date);
        var dateFrom = firstDay(flexibleDate);
        var dateTo = lastDay(flexibleDate);

        return output.getContributions().stream()
            .filter(contribution ->
                DocumentContributionType.PRESENTER.equals(contribution.getContributionType()))
            .map(presenter -> {
                var speaker = new PersonEventContributionDTO();
                speaker.setEventContributionType(EventContributionType.SPEAKER);
                speaker.setIsInvitedContributor(Boolean.TRUE.equals(invited));
                speaker.setIsMainContributor(false);
                speaker.setOrderNumber(presenter.getOrderNumber());
                speaker.setContributionDescription(List.of());
                speaker.setDisplayAffiliationStatement(List.of());
                speaker.setInstitutionIds(List.of());
                speaker.setPersonName(presenter.getPersonName());
                speaker.setPersonId(presenter.getPersonId());
                speaker.setDateFrom(dateFrom);
                speaker.setDateTo(dateTo);
                return speaker;
            })
            .toList();
    }

    // The presenters, or the curriculum owner when the source lists none
    private void addPresenters(PerformanceRelatedOutputDTO dto, HydratorCVModel.Curriculum record,
                               String key, MigrationEntityType entityType, String rule,
                               HydratorCVModel.OutputAuthors presenters) {
        var added = linkedContributions(record, presenters, DocumentContributionType.PRESENTER);
        var ownerName = personResolver.ownerName(record);
        var ownerId = personResolver.resolveOwner(record);

        if (Objects.nonNull(ownerName) && Objects.nonNull(ownerId) && added.stream()
            .noneMatch(presenter -> ownerId.equals(presenter.getPersonId()))) {
            added.stream()
                .filter(presenter -> Objects.isNull(presenter.getPersonId()) &&
                    conversionUtil.namesMatch(ownerName, presenter.getPersonName()))
                .findFirst()
                .ifPresent(presenter -> presenter.setPersonId(ownerId));
        }

        if (added.isEmpty()) {
            if (Objects.isNull(ownerName)) {
                return;
            }

            added.add(contribution(DocumentContributionType.PRESENTER, 1, ownerName, ownerId));
            migrationLog.valueDefaulted(HydratorSource.NAME, entityType.name(), key, rule,
                "no presenters in the source, curriculum owner added as PRESENTER");
        }

        var contributions = new ArrayList<>(dto.getContributions());
        contributions.addAll(added);
        dto.setContributions(contributions);
    }

    private LocalDate firstDay(FlexibleDateDTO date) {
        if (Objects.isNull(date)) {
            return null;
        }

        return LocalDate.of(date.year(), Objects.requireNonNullElse(date.month(), 1),
            Objects.requireNonNullElse(date.day(), 1));
    }

    private LocalDate lastDay(FlexibleDateDTO date) {
        if (Objects.isNull(date)) {
            return null;
        }

        if (Objects.nonNull(date.day())) {
            return LocalDate.of(date.year(), date.month(), date.day());
        }

        if (Objects.nonNull(date.month())) {
            return YearMonth.of(date.year(), date.month()).atEndOfMonth();
        }

        return LocalDate.of(date.year(), 12, 31);
    }

    // CW-001-MAP-000844…853; the program is the event's name
    public PerformanceRelatedOutputDTO toBroadcastInterview(HydratorCVModel.Curriculum record,
                                                            HydratorCVModel.Service service) {
        var interview = service.broadcastInterview();

        if (Objects.isNull(interview) || isBlank(interview.theme())) {
            return null;
        }

        var key = serviceKey(record, service);
        var language = languageOf(record);
        var dto = serviceOutput(record, PerformanceRelatedOutputType.BROADCAST_INTERVIEW,
            interview.theme(), interview.firstBroadcastDate(), interview.url(),
            interview.keywords());

        dto.setOtherActors(conversionUtil.multilingualContent(interview.interviewerName(),
            language));
        dto.setProducer(conversionUtil.multilingualContent(interview.producer(), language));
        ensureOwnerContribution(dto, record, key, MigrationEntityType.PERFORMANCE_RELATED_OUTPUT,
            HydratorMappingRule.cv(844), null);
        addPresenters(dto, record, key, MigrationEntityType.PERFORMANCE_RELATED_OUTPUT,
            HydratorMappingRule.cv(844), null);
        dto.setResearchAreasId(serviceResearchAreas(key, HydratorMappingRule.cv(852),
            interview.researchClassifications()));

        return dto;
    }

    // CW-001-MAP-000854…861
    public PerformanceRelatedOutputDTO toTextInterview(HydratorCVModel.Curriculum record,
                                                       HydratorCVModel.Service service) {
        var interview = service.textInterview();

        if (Objects.isNull(interview) || isBlank(interview.topic())) {
            return null;
        }

        var key = serviceKey(record, service);
        var language = languageOf(record);
        var dto = serviceOutput(record, PerformanceRelatedOutputType.TEXT_INTERVIEW,
            interview.topic(), interview.publicationDate(), interview.url(), interview.keywords());

        dto.setDescription(conversionUtil.multilingualContent(interview.forum(), language));
        dto.setOtherActors(conversionUtil.multilingualContent(interview.interviewerName(),
            language));
        ensureOwnerContribution(dto, record, key, MigrationEntityType.PERFORMANCE_RELATED_OUTPUT,
            HydratorMappingRule.cv(854), null);
        addPresenters(dto, record, key, MigrationEntityType.PERFORMANCE_RELATED_OUTPUT,
            HydratorMappingRule.cv(854), null);
        dto.setResearchAreasId(serviceResearchAreas(key, HydratorMappingRule.cv(860),
            interview.researchClassifications()));

        return dto;
    }

    private PerformanceRelatedOutputDTO serviceOutput(HydratorCVModel.Curriculum record,
                                                      PerformanceRelatedOutputType type,
                                                      String title, HydratorCVModel.DateInfo date,
                                                      String url,
                                                      HydratorCVModel.Keywords keywords) {
        var language = languageOf(record);
        var dto = new PerformanceRelatedOutputDTO();

        dto.setType(type);
        dto.setTitle(conversionUtil.multilingualContent(title, language));
        dto.setSubTitle(List.of());
        dto.setDescription(List.of());
        dto.setKeywords(conversionUtil.multilingualContent(keywords(keywords), language));
        dto.setUris(new HashSet<>());
        dto.setDocumentDate(conversionUtil.flexibleDate(date));
        dto.setContributions(new ArrayList<>());

        if (!isBlank(url)) {
            dto.getUris().add(url.trim());
        }

        dto.getTitle().stream()
            .map(MultilingualContentDTO::getLanguageTagId)
            .filter(Objects::nonNull)
            .forEach(dto.getLanguageTagIds()::add);

        return dto;
    }

    private Set<Integer> serviceResearchAreas(String key, String rule,
                                              HydratorCVModel.ResearchClassifications
                                                  classifications) {
        return new HashSet<>(conversionUtil.researchAreaIds(
            researchClassifications(classifications),
            reason -> migrationLog.valueDropped(HydratorSource.NAME,
                MigrationEntityType.PERFORMANCE_RELATED_OUTPUT.name(), key, rule, reason)));
    }

    private LocalDate supervisionDate(String key, HydratorCVModel.DateInfo date, String rule) {
        try {
            return conversionUtil.localDate(date);
        } catch (InvalidSourceValueException e) {
            migrationLog.valueDropped(HydratorSource.NAME,
                MigrationEntityType.THESIS_SUPERVISION.name(), key, rule, e.getMessage());
            return null;
        }
    }

    // A concluded bachelor, master or PhD degree with a thesis title
    public boolean isThesisDegree(HydratorCVModel.Degree degree) {
        return hasThesisTitle(degree) &&
            Objects.nonNull(HydratorDegreeTypes.thesisType(degree.degreeType())) &&
            isConcluded(degree);
    }

    /**
     * Key of the first thesis degree of the same curriculum carrying the degree's thesis title, or
     * {@code null} when the degree has no thesis. The same thesis is often listed under several
     * degrees; only the first one creates it.
     */
    public String degreeThesisKey(HydratorCVModel.Curriculum record,
                                  HydratorCVModel.Degree degree) {
        if (!isThesisDegree(degree)) {
            return null;
        }

        var title = conversionUtil.titleKey(degree.thesis().title());

        return record.curriculum().degrees().degree().stream()
            .filter(candidate -> Objects.nonNull(candidate) && !isBlank(candidate.id()) &&
                isThesisDegree(candidate) &&
                title.equals(conversionUtil.titleKey(candidate.thesis().title())))
            .findFirst()
            .map(candidate -> degreeKey(record, candidate))
            .orElse(null);
    }

    public boolean isConcluded(HydratorCVModel.Degree degree) {
        return Objects.nonNull(degree.degreeStatus()) &&
            "Concluded".equalsIgnoreCase(Objects.toString(degree.degreeStatus().status(), "")
                .trim());
    }

    /**
     * Key of the dissertation output of the same curriculum carrying the degree's thesis title,
     * or {@code null} - that thesis is already migrated by the document pass.
     */
    public String dissertationKey(HydratorCVModel.Curriculum record,
                                  HydratorCVModel.Degree degree) {
        return hasThesisTitle(degree) ? dissertationKey(record, degree.thesis().title()) : null;
    }

    // The first dissertation output of the curriculum with this title; only that one is migrated
    private String dissertationKey(HydratorCVModel.Curriculum record, String thesisTitle) {
        if (Objects.isNull(record.curriculum().outputs()) ||
            Objects.isNull(record.curriculum().outputs().output())) {
            return null;
        }

        var title = conversionUtil.titleKey(thesisTitle);

        return record.curriculum().outputs().output().stream()
            .filter(output -> Objects.nonNull(output.dissertation()) &&
                title.equals(conversionUtil.titleKey(output.dissertation().title())))
            .findFirst()
            .map(output -> outputKey(record, output))
            .orElse(null);
    }

    // "n/a", "-", "Sem tese" and the like stand for a degree without a thesis
    public boolean hasThesisTitle(HydratorCVModel.Degree degree) {
        return Objects.nonNull(degree.thesis()) && isThesisTitle(degree.thesis().title());
    }

    public boolean isThesisTitle(String title) {
        if (isBlank(title)) {
            return false;
        }

        var key = conversionUtil.titleKey(title);

        return key.length() >= MIN_THESIS_TITLE_LENGTH && !NO_THESIS_TITLES.contains(key);
    }

    // Degree ids are unique only within a curriculum, hence the composite key
    public String degreeKey(HydratorCVModel.Curriculum record, HydratorCVModel.Degree degree) {
        return record.id() + "#degree#" + Objects.toString(degree.id(), "unknown");
    }

    // The thesis's own institution, falling back to the degree's
    private HydratorCVModel.Institutions degreeThesisInstitutions(
        HydratorCVModel.Degree degree) {
        if (Objects.nonNull(degree.thesis().institution())) {
            return new HydratorCVModel.Institutions(1, List.of(degree.thesis().institution()));
        }

        return degree.institutions();
    }

    /**
     * A dissertation listed without its institution takes the one of the degree the same thesis is
     * listed under in the curriculum, where the institution usually is (Dragan, 2026-11-19).
     */
    private HydratorCVModel.Institutions dissertationInstitutions(
        HydratorCVModel.Curriculum record, HydratorCVModel.Dissertation dissertation, String key) {
        if (hasInstitution(dissertation.institutions()) ||
            Objects.isNull(record.curriculum().degrees()) ||
            Objects.isNull(record.curriculum().degrees().degree())) {
            return dissertation.institutions();
        }

        var title = conversionUtil.titleKey(dissertation.title());

        return record.curriculum().degrees().degree().stream()
            .filter(degree -> Objects.nonNull(degree) && hasThesisTitle(degree) &&
                title.equals(conversionUtil.titleKey(degree.thesis().title())))
            .map(this::degreeThesisInstitutions)
            .filter(this::hasInstitution)
            .findFirst()
            .map(institutions -> {
                migrationLog.valueDefaulted(HydratorSource.NAME,
                    MigrationEntityType.THESIS.name(), key, HydratorMappingRule.cv(209),
                    "institution taken from the degree of the same thesis");
                return institutions;
            })
            .orElse(dissertation.institutions());
    }

    private boolean hasInstitution(HydratorCVModel.Institutions institutions) {
        return Objects.nonNull(institutions) && Objects.nonNull(institutions.institution()) &&
            institutions.institution().stream()
                .anyMatch(institution -> Objects.nonNull(institution) &&
                    !isBlank(institution.name()));
    }

    // CW-001-MAP-000209: a thesis has one institution, kept by name until matched to an
    // organisation unit; core rejects a thesis without one
    private String institutionName(String key, HydratorCVModel.Institutions institutions,
                                   String rule) {
        var names = Objects.isNull(institutions) || Objects.isNull(institutions.institution()) ?
            List.<String>of() : institutions.institution().stream()
            .filter(Objects::nonNull)
            .map(HydratorCVModel.Institution::name)
            .filter(name -> !isBlank(name))
            .map(String::trim)
            .toList();

        if (names.isEmpty()) {
            return NOT_INFORMED;
        }

        names.stream().skip(1).forEach(name -> migrationLog.valueDropped(HydratorSource.NAME,
            MigrationEntityType.THESIS.name(), key, rule,
            "only one institution is kept: '" + name + "'"));

        return names.getFirst();
    }

    private void applyThesisInstitution(ThesisDTO dto, String key,
                                        HydratorCVModel.Institutions institutions, String rule) {
        var institution = Objects.isNull(institutions) ||
            Objects.isNull(institutions.institution()) ? null :
            institutions.institution().stream()
                .filter(Objects::nonNull)
                .filter(candidate -> !isBlank(candidate.name()))
                .findFirst()
                .orElse(null);

        if (Objects.isNull(institution)) {
            return;
        }

        var match = institutionResolver.resolve(institution);

        if (match.found()) {
            dto.setOrganisationUnitId(match.organisationUnitId());
        } else {
            migrationLog.valueDropped(HydratorSource.NAME, MigrationEntityType.THESIS.name(),
                key, rule,
                "organisation unit not linked, institution kept as display name: " +
                    match.reason());
        }
    }

    private LocalDate defenceDate(HydratorCVModel.DateInfo date) {
        var flexibleDate = conversionUtil.flexibleDate(date);

        if (Objects.isNull(flexibleDate)) {
            return null;
        }

        return LocalDate.of(flexibleDate.year(),
            Objects.requireNonNullElse(flexibleDate.month(), 1),
            Objects.requireNonNullElse(flexibleDate.day(), 1));
    }

    private List<HydratorCVModel.ResearchClassification> researchClassifications(
        HydratorCVModel.ResearchClassifications classifications) {
        if (Objects.isNull(classifications) ||
            Objects.isNull(classifications.researchClassification())) {
            return List.of();
        }

        return classifications.researchClassification().stream()
            .filter(Objects::nonNull)
            .filter(classification -> !isBlank(classification.value()))
            .toList();
    }

    private void applyScientificArea(ThesisDTO dto, String label) {
        var parts = label.trim().split("\\s+-\\s+", 2);

        dto.setScientificArea(conversionUtil.multilingualContent(parts[0], "en"));

        if (parts.length > 1) {
            dto.setScientificSubArea(conversionUtil.multilingualContent(parts[1], "en"));
        }
    }

    // CW-001-MAP-000216: supervisors and co-supervisors alike, after the author
    private List<PersonDocumentContributionDTO> supervisorContributions(
        HydratorCVModel.Supervisors supervisors, String key, String rule) {
        var contributions = new ArrayList<PersonDocumentContributionDTO>();

        if (Objects.isNull(supervisors) || Objects.isNull(supervisors.supervisor())) {
            return contributions;
        }

        for (var supervisor : supervisors.supervisor()) {
            if (Objects.nonNull(supervisor) && !isBlank(supervisor.name()) &&
                conversionUtil.isNoValue(supervisor.name())) {
                migrationLog.valueDropped(HydratorSource.NAME, MigrationEntityType.THESIS.name(),
                    key, rule, "not a supervisor name: '" + supervisor.name().trim() + "'");
                continue;
            }

            var name = Objects.isNull(supervisor) ? null :
                conversionUtil.splitName(supervisor.name(), null);

            if (Objects.nonNull(name)) {
                contributions.add(contribution(DocumentContributionType.ADVISOR,
                    contributions.size() + 2, name,
                    personResolver.resolveByCienciaId(supervisor.cienciaId())));
            }
        }

        return contributions;
    }

    private void dropValue(HydratorCVModel.Curriculum record, HydratorCVModel.Output output,
                           MigrationEntityType entityType, String rule, String value,
                           String reason) {
        if (!isBlank(value)) {
            migrationLog.valueDropped(HydratorSource.NAME, entityType.name(),
                outputKey(record, output), rule, reason + ": '" + value.trim() + "'");
        }
    }

    /**
     * A work listed in a curriculum without any author is the curriculum owner's: the owner is put
     * first, in the role the curriculum gives them. A document the owner already takes part in, as
     * an editor or an advisor, is left as it is.
     */
    private void ensureOwnerContribution(DocumentDTO dto, HydratorCVModel.Curriculum record,
                                         HydratorCVModel.Output output,
                                         MigrationEntityType entityType,
                                         HydratorCVModel.CodeValue ownerRole) {
        ensureOwnerContribution(dto, record, outputKey(record, output), entityType,
            HydratorMappingRule.cv(OUTPUT_RULES.get(entityType).authors()), ownerRole);
    }

    private void ensureOwnerContribution(DocumentDTO dto, HydratorCVModel.Curriculum record,
                                         String key, MigrationEntityType entityType,
                                         String authorsRule,
                                         HydratorCVModel.CodeValue ownerRole) {
        var contributions = dto.getContributions();

        if (contributions.stream().anyMatch(contribution ->
            DocumentContributionType.AUTHOR.equals(contribution.getContributionType()))) {
            return;
        }

        var ownerId = personResolver.resolveOwner(record);
        var ownerName = personResolver.ownerName(record);

        if (Objects.isNull(ownerName) || contributions.stream().anyMatch(contribution ->
            (Objects.nonNull(ownerId) && ownerId.equals(contribution.getPersonId())) ||
                conversionUtil.namesMatch(ownerName, contribution.getPersonName()))) {
            return;
        }

        var role = ownerContributionType(ownerRole);
        var withOwner = new ArrayList<PersonDocumentContributionDTO>();
        withOwner.add(contribution(role, 1, ownerName, ownerId));
        withOwner.addAll(contributions);
        IntStream.range(0, withOwner.size())
            .forEach(i -> withOwner.get(i).setOrderNumber(i + 1));
        dto.setContributions(withOwner);

        migrationLog.valueDefaulted(HydratorSource.NAME, entityType.name(), key, authorsRule,
            "no authors in the source, curriculum owner added as " + role);
    }

    private void applyCommonFields(DocumentDTO dto, HydratorCVModel.Curriculum record,
                                   HydratorCVModel.Output output, MigrationEntityType entityType,
                                   String title, String language, HydratorCVModel.DateInfo date,
                                   String url, HydratorCVModel.OutputAuthors authors,
                                   HydratorCVModel.CodeValue ownerRole) {
        dto.setTitle(conversionUtil.multilingualContent(
            conversionUtil.withoutInlineMarkup(title), language));
        dto.setSubTitle(List.of());
        dto.setDescription(List.of());
        dto.setKeywords(List.of());
        dto.setUris(new HashSet<>());
        dto.setDocumentDate(documentDate(record, output, entityType, date));
        dto.setContributions(contributions(record, output, entityType, authors, ownerRole));

        // CW-001-MAP-000972 asks for a generated citation as the fallback description. The source's
        // output:citation is only the author list, so the description is left empty for now.

        if (!isBlank(url)) {
            dto.getUris().add(url.trim());
        }
    }

    private FlexibleDateDTO documentDate(HydratorCVModel.Curriculum record,
                                         HydratorCVModel.Output output,
                                         MigrationEntityType entityType,
                                         HydratorCVModel.DateInfo date) {
        var documentDate = conversionUtil.flexibleDate(date);

        if (Objects.nonNull(documentDate) &&
            ((!isBlank(date.month()) && Objects.isNull(documentDate.month())) ||
                (!isBlank(date.day()) && Objects.isNull(documentDate.day())))) {
            migrationLog.valueDropped(HydratorSource.NAME, entityType.name(),
                outputKey(record, output),
                HydratorMappingRule.cv(OUTPUT_RULES.get(entityType).date()),
                String.format("invalid date part (year='%s', month='%s', day='%s')",
                    date.year(), date.month(), date.day()));
        }

        return documentDate;
    }

    // Fields the published output types share
    private void applyPublicationFields(DocumentDTO dto, HydratorCVModel.Curriculum record,
                                        HydratorCVModel.Output output,
                                        MigrationEntityType entityType, String language,
                                        HydratorCVModel.Keywords keywords,
                                        HydratorCVModel.CodeValue status,
                                        HydratorCVModel.ResearchClassifications classifications) {
        dto.setKeywords(conversionUtil.multilingualContent(keywords(keywords), language));
        dto.setPublicationStatus(publicationStatus(status));
        dto.setResearchAreasId(
            new HashSet<>(researchAreas(record, output, entityType, classifications)));
    }

    void applyLocation(DocumentDTO dto, String language,
                       HydratorCVModel.PublicationLocation location) {
        if (Objects.isNull(location)) {
            return;
        }

        if (!isBlank(location.city())) {
            dto.setCity(conversionUtil.multilingualContent(location.city(), language));
        }

        if (Objects.nonNull(location.country()) && !isBlank(location.country().code())) {
            countryService.findCountryByCode(location.country().code().trim())
                .ifPresent(country -> dto.setCountryId(country.getId()));
        }
    }

    private Set<Integer> researchAreas(HydratorCVModel.Curriculum record,
                                       HydratorCVModel.Output output,
                                       MigrationEntityType entityType,
                                       HydratorCVModel.ResearchClassifications classifications) {
        if (Objects.isNull(classifications) ||
            Objects.isNull(classifications.researchClassification())) {
            return Set.of();
        }

        return conversionUtil.researchAreaIds(classifications.researchClassification(),
            reason -> migrationLog.valueDropped(HydratorSource.NAME, entityType.name(),
                outputKey(record, output),
                HydratorMappingRule.cv(OUTPUT_RULES.get(entityType).researchClassifications()),
                reason));
    }

    /**
     * Identifiers of the work itself fill their document fields, first value wins. "Part of"
     * identifiers, and any of the container's type, belong to the container and are join keys,
     * not attributes.
     */
    private void applyIdentifiers(DocumentDTO dto, HydratorCVModel.Curriculum record,
                                  HydratorCVModel.Output output, MigrationEntityType entityType,
                                  HydratorCVModel.OutputIdentifiers identifiers,
                                  String containerCode) {
        if (Objects.isNull(identifiers) || Objects.isNull(identifiers.identifier())) {
            applyDoiFromUri(dto);
            return;
        }

        var filled = new HashSet<String>();

        for (var identifier : identifiers.identifier()) {
            var code = identifierCode(identifier);

            if (Objects.isNull(code) || isBlank(identifier.identifier()) ||
                isPartOf(identifier) || SOURCE_WORK_ID_CODE.equals(code) ||
                code.equals(containerCode)) {
                continue;
            }

            if (OTHER_ID_CODE.equals(code)) {
                var value = identifier.identifier().trim();

                if (value.matches("(?i)^https?://\\S+$")) {
                    dto.getUris().add(value);
                    continue;
                }

                if (OTHER_ID_PLACEHOLDER.matcher(value).matches()) {
                    continue;
                }
            }

            var target = IDENTIFIER_TARGETS.get(code);

            if (Objects.isNull(target)) {
                migrationLog.valueDropped(HydratorSource.NAME, entityType.name(),
                    outputKey(record, output),
                    HydratorMappingRule.cv(OUTPUT_RULES.get(entityType).identifiers()),
                    "unsupported identifier type '" + code + "'");
                continue;
            }

            var value = withoutPrefix(code, identifier.identifier().trim());

            if (!target.pattern().matcher(value).matches()) {
                var handleUri = HANDLE_CODE.equals(code) ? handleUri(value) : null;

                if (Objects.nonNull(handleUri)) {
                    dto.getUris().add(handleUri);
                    continue;
                }

                migrationLog.valueDropped(HydratorSource.NAME, entityType.name(),
                    outputKey(record, output),
                    HydratorMappingRule.cv(OUTPUT_RULES.get(entityType).identifiers()),
                    "invalid " + code + " format: '" + value + "'");
                continue;
            }

            if (filled.add(code)) {
                target.setter().accept(dto, value);
            }
        }

        applyDoiFromUri(dto);
    }

    // Some outputs carry their DOI only as the link ("https://doi.org/10.3390/nu9060638")
    private void applyDoiFromUri(DocumentDTO dto) {
        if (!isBlank(dto.getDoi()) || Objects.isNull(dto.getUris())) {
            return;
        }

        var target = IDENTIFIER_TARGETS.get(DOI_CODE);

        dto.getUris().stream()
            .map(String::trim)
            .filter(uri -> DOI_URI.matcher(uri).find())
            .map(uri -> withoutPrefix(DOI_CODE, uri))
            .filter(doi -> target.pattern().matcher(doi).matches())
            .findFirst()
            .ifPresent(doi -> target.setter().accept(dto, doi));
    }

    // Core's handle field only takes "20.500.x/…", so any other handle is kept as a link
    private String handleUri(String value) {
        if (value.matches("(?i)^https?://\\S+$")) {
            return value;
        }

        return value.matches("^\\d+(\\.\\d+)*/\\S+$") ? "https://hdl.handle.net/" + value : null;
    }

    private String withoutPrefix(String code, String value) {
        var prefix = IDENTIFIER_PREFIXES.get(code);

        return Objects.isNull(prefix) ? value : prefix.matcher(value).replaceFirst("");
    }

    // The curriculum's own id of the output ("cv-prod-id-…"), whatever its kind
    String sourceWorkId(HydratorCVModel.Output output) {
        var identifiers = Optional.ofNullable(output.journalArticle())
            .map(HydratorCVModel.JournalArticle::identifiers)
            .or(() -> Optional.ofNullable(output.conferencePaper())
                .map(HydratorCVModel.ConferencePaper::identifiers))
            .or(() -> Optional.ofNullable(output.conferenceAbstract())
                .map(HydratorCVModel.ConferenceAbstract::identifiers))
            .or(() -> Optional.ofNullable(output.conferencePoster())
                .map(HydratorCVModel.ConferencePoster::identifiers))
            .or(() -> Optional.ofNullable(output.bookChapter())
                .map(HydratorCVModel.BookChapter::identifiers))
            .or(() -> Optional.ofNullable(output.book()).map(HydratorCVModel.Book::identifiers))
            .or(() -> Optional.ofNullable(output.dissertation())
                .map(HydratorCVModel.Dissertation::identifiers))
            .orElse(null);

        var value = firstIdentifier(identifiers, SOURCE_WORK_ID_CODE,
            identifier -> !isPartOf(identifier));

        return isBlank(value) ? null : value.trim();
    }

    String partOfIdentifier(HydratorCVModel.OutputIdentifiers identifiers, String code) {
        return firstIdentifier(identifiers, code, this::isPartOf);
    }

    // CW-001-MAP-000085: a paper has no ISBN of its own, so one marked "Self" is its proceedings'
    String proceedingsIsbn(HydratorCVModel.OutputIdentifiers identifiers) {
        return Optional.ofNullable(partOfIdentifier(identifiers, ISBN_CODE))
            .orElseGet(() -> firstIdentifier(identifiers, ISBN_CODE, identifier -> true));
    }

    private String firstIdentifier(HydratorCVModel.OutputIdentifiers identifiers, String code,
                                   Predicate<HydratorCVModel.OutputIdentifier> filter) {
        if (Objects.isNull(identifiers) || Objects.isNull(identifiers.identifier())) {
            return null;
        }

        return identifiers.identifier().stream()
            .filter(filter)
            .filter(identifier -> code.equals(identifierCode(identifier)))
            .map(HydratorCVModel.OutputIdentifier::identifier)
            .filter(value -> !isBlank(value))
            .findFirst()
            .orElse(null);
    }

    private boolean isPartOf(HydratorCVModel.OutputIdentifier identifier) {
        return Objects.nonNull(identifier.relationshipType()) &&
            PART_OF.equalsIgnoreCase(identifier.relationshipType().code());
    }

    private String identifierCode(HydratorCVModel.OutputIdentifier identifier) {
        if (Objects.isNull(identifier.identifierType()) ||
            isBlank(identifier.identifierType().code())) {
            return null;
        }

        return identifier.identifierType().code().trim().toLowerCase();
    }

    private List<PersonDocumentContributionDTO> contributions(HydratorCVModel.Curriculum record,
                                                              HydratorCVModel.Output output,
                                                              MigrationEntityType entityType,
                                                              HydratorCVModel.OutputAuthors authors,
                                                              HydratorCVModel.CodeValue ownerRole) {
        return contributions(record, outputKey(record, output), entityType,
            HydratorMappingRule.cv(OUTPUT_RULES.get(entityType).authors()), authors, ownerRole);
    }

    private List<PersonDocumentContributionDTO> contributions(HydratorCVModel.Curriculum record,
                                                              String key,
                                                              MigrationEntityType entityType,
                                                              String authorsRule,
                                                              HydratorCVModel.OutputAuthors authors,
                                                              HydratorCVModel.CodeValue ownerRole) {
        var contributions = new ArrayList<PersonDocumentContributionDTO>();

        if (Objects.isNull(authors) || Objects.isNull(authors.author())) {
            return contributions;
        }

        var people = new ArrayList<HydratorCVModel.OutputAuthor>();
        var names = new ArrayList<PersonNameDTO>();
        var truncated = false;

        for (var author : separated(authors.author())) {
            var personName = conversionUtil.splitName(author.name(), null);

            if (Objects.isNull(personName)) {
                continue;
            }

            if (isEtAl(author.name())) {
                truncated = true;
            } else {
                people.add(author);
                names.add(personName);
            }
        }

        var ownerIndex = ownerIndex(record, key, entityType, authorsRule, people, names);

        for (int i = 0; i < people.size(); i++) {
            var isOwner = i == ownerIndex;

            contributions.add(contribution(
                isOwner ? ownerContributionType(ownerRole) : DocumentContributionType.AUTHOR,
                i + 1, names.get(i), isOwner ? personResolver.resolveOwner(record) :
                    personResolver.resolveByCienciaId(people.get(i).cienciaId())));
        }

        if (truncated && ownerIndex == -1 && !people.isEmpty()) {
            addOwnerAfterTruncatedAuthors(contributions, record, key, entityType, authorsRule,
                ownerRole);
        }

        return contributions;
    }

    // The owner listed the work, but the author list stops at "et al" before reaching them
    private void addOwnerAfterTruncatedAuthors(List<PersonDocumentContributionDTO> contributions,
                                               HydratorCVModel.Curriculum record, String key,
                                               MigrationEntityType entityType,
                                               String authorsRule,
                                               HydratorCVModel.CodeValue ownerRole) {
        var ownerName = personResolver.ownerName(record);

        if (Objects.isNull(ownerName)) {
            return;
        }

        var role = ownerContributionType(ownerRole);
        contributions.add(contribution(role, contributions.size() + 1, ownerName,
            personResolver.resolveOwner(record)));

        migrationLog.valueDefaulted(HydratorSource.NAME, entityType.name(), key, authorsRule,
            "owner not in the author list cut at 'et al', added last as " + role);
    }

    // CW-001-MAP-000087: proceedings editors
    List<PersonDocumentContributionDTO> editorContributions(HydratorCVModel.Curriculum record,
                                                            HydratorCVModel.OutputAuthors editors) {
        return linkedContributions(record, editors, DocumentContributionType.EDITOR);
    }

    // People of one role, linked as the owner when marked "self", otherwise by Ciência ID only
    private List<PersonDocumentContributionDTO> linkedContributions(
        HydratorCVModel.Curriculum record, HydratorCVModel.OutputAuthors people,
        DocumentContributionType type) {
        var contributions = new ArrayList<PersonDocumentContributionDTO>();

        if (!hasAuthors(people)) {
            return contributions;
        }

        for (var person : separated(people.author())) {
            var personName = conversionUtil.splitName(person.name(), null);

            if (Objects.nonNull(personName) && !isEtAl(person.name())) {
                contributions.add(contribution(type, contributions.size() + 1, personName,
                    Boolean.TRUE.equals(person.self()) ? personResolver.resolveOwner(record) :
                        personResolver.resolveByCienciaId(person.cienciaId())));
            }
        }

        return contributions;
    }

    // Whole author lists kept in one entry, separated by ";"
    private List<HydratorCVModel.OutputAuthor> separated(
        List<HydratorCVModel.OutputAuthor> authors) {
        var separated = new ArrayList<HydratorCVModel.OutputAuthor>();

        for (var author : authors) {
            if (Objects.isNull(author) || isBlank(author.name()) || !author.name().contains(";")) {
                separated.add(author);
                continue;
            }

            Arrays.stream(author.name().split(";"))
                .map(String::trim)
                .filter(name -> !name.isEmpty())
                .forEach(name -> separated.add(new HydratorCVModel.OutputAuthor(null, null, name)));
        }

        return separated;
    }

    private PersonDocumentContributionDTO contribution(DocumentContributionType type,
                                                       int orderNumber, PersonNameDTO name,
                                                       Integer personId) {
        var contribution = new PersonDocumentContributionDTO();
        contribution.setContributionType(type);
        contribution.setIsMainContributor(false);
        contribution.setIsCorrespondingContributor(false);
        contribution.setIsBoardPresident(false);
        contribution.setOrderNumber(orderNumber);
        contribution.setContributionDescription(List.of());
        contribution.setDisplayAffiliationStatement(List.of());
        contribution.setInstitutionIds(List.of());
        contribution.setPersonName(name);
        contribution.setPersonId(personId);

        return contribution;
    }

    private boolean hasAuthors(HydratorCVModel.OutputAuthors authors) {
        return Objects.nonNull(authors) && Objects.nonNull(authors.author()) &&
            !authors.author().isEmpty();
    }

    /**
     * Which author is the curriculum owner. The source does not always mark them with
     * {@code self}, so the owner's Ciência ID and then their name forms are tried as well, read
     * surname first only when nothing else matches.
     *
     * @return the owner's position in {@code people}, -1 when no author matches, -2 when several
     */
    private int ownerIndex(HydratorCVModel.Curriculum record, String key,
                           MigrationEntityType entityType, String authorsRule,
                           List<HydratorCVModel.OutputAuthor> people, List<PersonNameDTO> names) {
        for (int i = 0; i < people.size(); i++) {
            if (Boolean.TRUE.equals(people.get(i).self())) {
                return i;
            }
        }

        var ownerCienciaId = personResolver.ownerCienciaId(record);

        if (Objects.nonNull(ownerCienciaId)) {
            for (int i = 0; i < people.size(); i++) {
                if (ownerCienciaId.equalsIgnoreCase(
                    Objects.toString(people.get(i).cienciaId(), "").trim())) {
                    return i;
                }
            }
        }

        var match = nameMatch(names, personResolver.ownerNames(record));

        if (match == -1) {
            match = nameMatch(names, personResolver.ownerSurnameFirstNames(record));
        }

        if (match == -1) {
            match = surnameWordMatch(names, personResolver.ownerNames(record));

            if (match >= 0) {
                migrationLog.valueDefaulted(HydratorSource.NAME, entityType.name(), key,
                    authorsRule, "owner matched by surname word: '" +
                        people.get(match).name().trim() + "'");
            }
        }

        if (match < 0 && !people.isEmpty()) {
            migrationLog.valueDropped(HydratorSource.NAME, entityType.name(), key, authorsRule,
                (match == -2 ? "several authors match the owner's name" :
                    "owner not identified") + " among " + people.size() + " authors");
        }

        return match;
    }

    /**
     * The author whose surname and first initial match one of the owner's names. Authors sharing
     * those are told apart by the full first given name; one author entered twice is the first.
     *
     * @return the author's position, -1 when none matches, -2 when several remain
     */
    private int nameMatch(List<PersonNameDTO> names, List<PersonNameDTO> ownerNames) {
        var ownerKeys = ownerNames.stream()
            .map(conversionUtil::authorMatchKey)
            .filter(Objects::nonNull)
            .collect(Collectors.toSet());
        var candidates = IntStream.range(0, names.size())
            .filter(i -> ownerKeys.contains(conversionUtil.authorMatchKey(names.get(i))))
            .boxed()
            .toList();

        if (candidates.size() <= 1) {
            return candidates.isEmpty() ? -1 : candidates.getFirst();
        }

        var ownerGivenNames = ownerNames.stream()
            .map(conversionUtil::firstGivenName)
            .filter(givenName -> givenName.length() > 1)
            .collect(Collectors.toSet());
        var byGivenName = candidates.stream()
            .filter(i -> ownerGivenNames.contains(conversionUtil.firstGivenName(names.get(i))))
            .toList();

        if (byGivenName.size() == 1) {
            return byGivenName.getFirst();
        }

        var isRepeated = candidates.stream()
            .map(i -> conversionUtil.fullNameKey(names.get(i)))
            .distinct()
            .count() == 1;

        return isRepeated ? candidates.getFirst() : -2;
    }

    /**
     * The author sharing one surname word and the first initial with one of the owner's names, for
     * compound surnames written in part ("Rina Simón, César" for "Simón, César", "Cepeda, Gabriel"
     * for "Cepeda-Carrion, Gabriel"). Every initial of the author must occur in the owner's names,
     * and an author given only by initials must carry the owner's last surname word, so that
     * "Ribeiro da Silva, M." is not taken for "Maria Agostinha Ribeiro de Matos". A first given
     * name written out must be one of the owner's, so "Lima, Adriano" is not "Lima, Adriana".
     *
     * @return the author's position, -1 when none matches, -2 when several remain
     */
    private int surnameWordMatch(List<PersonNameDTO> names, List<PersonNameDTO> ownerNames) {
        var ownerSurnameWords = new HashSet<String>();
        var ownerLastSurnameWords = new HashSet<String>();
        var ownerFirstInitials = new HashSet<String>();
        var ownerInitials = new HashSet<String>();
        var ownerGivenNames = new HashSet<String>();

        for (var ownerName : ownerNames) {
            var surnameWords = conversionUtil.surnameWords(ownerName);
            var initials = conversionUtil.givenNameInitials(ownerName);

            if (surnameWords.isEmpty() || initials.isEmpty()) {
                continue;
            }

            ownerSurnameWords.addAll(surnameWords);
            ownerLastSurnameWords.add(surnameWords.getLast());
            ownerFirstInitials.add(initials.getFirst());
            ownerInitials.addAll(initials);
            surnameWords.forEach(word -> ownerInitials.add(word.substring(0, 1)));
            ownerGivenNames.addAll(conversionUtil.fullGivenNames(ownerName));
        }

        var candidates = IntStream.range(0, names.size())
            .filter(i -> {
                var name = names.get(i);
                var surnameWords = conversionUtil.surnameWords(name);
                var initials = conversionUtil.givenNameInitials(name);
                var firstGivenName = conversionUtil.fullFirstGivenName(name);

                return !initials.isEmpty() && ownerFirstInitials.contains(initials.getFirst()) &&
                    (firstGivenName.isEmpty() || ownerGivenNames.contains(firstGivenName)) &&
                    ownerInitials.containsAll(initials) &&
                    surnameWords.stream().anyMatch(ownerSurnameWords::contains) &&
                    (!conversionUtil.hasOnlyInitials(name) ||
                        surnameWords.stream().anyMatch(ownerLastSurnameWords::contains));
            })
            .boxed()
            .toList();

        if (candidates.size() <= 1) {
            return candidates.isEmpty() ? -1 : candidates.getFirst();
        }

        var isRepeated = candidates.stream()
            .map(i -> conversionUtil.fullNameKey(names.get(i)))
            .distinct()
            .count() == 1;

        return isRepeated ? candidates.getFirst() : -2;
    }

    // Only the owner's role is known
    private DocumentContributionType ownerContributionType(HydratorCVModel.CodeValue role) {
        if (Objects.isNull(role) || isBlank(role.code())) {
            return DocumentContributionType.AUTHOR;
        }

        return OWNER_ROLES.getOrDefault(role.code().trim().toUpperCase(),
            DocumentContributionType.AUTHOR);
    }

    // "et al" closes truncated author lists in the source; it is not a person
    private boolean isEtAl(String name) {
        return ET_AL.matcher(name.trim()).matches();
    }

    private PublicationStatus publicationStatus(HydratorCVModel.CodeValue status) {
        if (Objects.isNull(status) || isBlank(status.code())) {
            return null;
        }

        return PUBLICATION_STATUSES.get(status.code().trim().toUpperCase());
    }

    // CW-001-MAP-000070: one keyword per line, as everywhere else in TeslaRIS
    private String keywords(HydratorCVModel.Keywords keywords) {
        if (Objects.isNull(keywords) || Objects.isNull(keywords.keyword())) {
            return null;
        }

        return String.join("\n", keywords.keyword().stream()
            .filter(keyword -> !isBlank(keyword))
            .map(String::trim)
            .distinct()
            .toList());
    }

    private ThesisType thesisType(HydratorCVModel.DegreeType degreeType) {
        if (Objects.isNull(degreeType)) {
            return ThesisType.PHD;
        }

        var value = Objects.toString(degreeType.value(), "").toLowerCase();

        if (value.contains("master")) {
            return ThesisType.MASTER;
        }

        if (value.contains("magist")) {
            return ThesisType.MR;
        }

        // "Degree" is the Portuguese licenciatura
        if (value.contains("degree")) {
            return ThesisType.BACHELOR;
        }

        return ThesisType.PHD;
    }

    /**
     * Output ids are unique within a curriculum only, so the key is composite. The same paper
     * listed in several co-authors' curricula therefore produces different keys - cross-curriculum
     * duplicates are caught by the duplicate failure handler, not by the record log.
     */
    String outputKey(HydratorCVModel.Curriculum record, HydratorCVModel.Output output) {
        return record.id() + "#output#" + Objects.toString(output.id(), "unknown");
    }

    String languageOf(HydratorCVModel.Curriculum record) {
        return Objects.isNull(record.curriculum()) ? null : record.curriculum().language();
    }

    private boolean isTrue(String value) {
        return "true".equalsIgnoreCase(Objects.toString(value, "").trim());
    }

    private boolean isBlank(String value) {
        return Objects.isNull(value) || value.isBlank();
    }

    private record OutputRules(int date, int identifiers, int authors,
                               int researchClassifications) {
    }

    private record IdentifierTarget(BiConsumer<DocumentDTO, String> setter, Pattern pattern) {

        IdentifierTarget(BiConsumer<DocumentDTO, String> setter, String regex) {
            // Core matches case-insensitively as well
            this(setter, Pattern.compile(regex, Pattern.CASE_INSENSITIVE));
        }
    }
}
