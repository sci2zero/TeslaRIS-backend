package rs.teslaris.migrator.converter.hydrator;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.document.MonographDTO;
import rs.teslaris.core.model.document.DocumentContributionType;
import rs.teslaris.core.model.document.Monograph;
import rs.teslaris.core.model.document.MonographType;
import rs.teslaris.core.service.interfaces.document.MonographService;
import rs.teslaris.migrator.model.MigrationItemStatus;
import rs.teslaris.migrator.model.MigrationRecordLog;
import rs.teslaris.migrator.model.hydrator.HydratorCVModel;
import rs.teslaris.migrator.pipeline.RunScopedCache;
import rs.teslaris.migrator.repository.MigrationRecordLogRepository;
import rs.teslaris.migrator.util.MigrationEntityType;
import rs.teslaris.migrator.util.MigrationLog;

/**
 * The book of a chapter is only named in the curriculum, so it is created on demand as an edited
 * book stub (CW-001-MAP-000147…149, 000155…157, 000162), the only monograph type core accepts for a
 * chapter.
 * <p>
 * Books are matched by their ISBN (CW-001-MAP-000160), otherwise by title and year. A chapter
 * without either gets a "Not informed" book of its own.
 */
@Component
@RequiredArgsConstructor
public class HydratorMonographResolver implements RunScopedCache {

    private static final String NOT_INFORMED = "Not informed";

    private static final Pattern ISBN =
        Pattern.compile("^(?:(?:\\d[\\ |-]?){9}[\\dX]|(?:\\d[\\ |-]?){13})$");

    private static final Pattern TRAILING_PUNCTUATION = Pattern.compile("[\\p{Punct}\\s]+$");

    private static final int IDENTIFIERS_RULE = 160;

    private final MonographService monographService;

    private final HydratorPublisherResolver publisherResolver;

    private final HydratorContributionLinker contributionLinker;

    private final HydratorOutputConverters converters;

    private final HydratorConversionUtil conversionUtil;

    private final MigrationLog migrationLog;

    private final MigrationRecordLogRepository recordLogRepository;

    private final Map<String, Integer> monographIds = new ConcurrentHashMap<>();

    private final Set<Integer> untitledStubs = ConcurrentHashMap.newKeySet();

    private final Set<Integer> undatedStubs = ConcurrentHashMap.newKeySet();


    public Integer resolveOrCreate(HydratorCVModel.Curriculum record,
                                   HydratorCVModel.Output output, boolean performIndex) {
        var isbns = isbns(record, output);

        if (!isbns.isEmpty()) {
            var existing = monographIds.computeIfAbsent("isbn:" + digits(isbns.getFirst()),
                key -> existingByIsbn(record, output, isbns)
                    .or(() -> storedStub(key))
                    .orElseGet(() -> create(key, record, output, isbns, performIndex)));

            if (Objects.nonNull(existing)) {
                dateUndatedStub(output, existing);
                nameUntitledStub(record, output, existing);
                return existing;
            }
        }

        var chapter = output.bookChapter();
        var key = isBlank(chapter.bookTitle()) ?
            "output:" + converters.outputKey(record, output) :
            titleKey(chapter.bookTitle(), chapter.publicationYear());

        return monographIds.computeIfAbsent(key, k -> storedStub(k)
            .orElseGet(() -> create(k, record, output, List.of(), performIndex)));
    }

    /**
     * The monograph a book output describes, when one already exists: held by its ISBN (a chapter's
     * stub, the same book entered again, or a co-author's), or a chapter's stub of its title and
     * year.
     */
    public Optional<Integer> existingBook(HydratorCVModel.Output output, MonographDTO book) {
        for (var isbn : Arrays.asList(book.getPrintISBN(), book.getEisbn())) {
            if (isBlank(isbn)) {
                continue;
            }

            var monograph = monographService.findMonographByIsbn(isbn, isbn);
            if (Objects.nonNull(monograph)) {
                return Optional.of(monograph.getId());
            }
        }

        return storedStub(titleKey(output.book().title(), output.book().publicationYear()));
    }

    /**
     * Brings a book output onto the monograph already holding it. A chapter's stub is filled from
     * the book and stays an edited book, so its chapters stay valid; a monograph with authors of
     * its own is the same book from another entry, which only gains the people linked here.
     */
    public String mergeBook(HydratorCVModel.Curriculum record, HydratorCVModel.Output output,
                            Integer monographId, MonographDTO book) {
        var existing = monographService.readMonographById(monographId);
        var isStub = existing.getContributions().stream().noneMatch(contribution ->
            DocumentContributionType.AUTHOR.equals(contribution.getContributionType()));

        if (!isStub) {
            return contributionLinker.link(monographId, book, monographService::readMonographById,
                monographService::editMonograph);
        }

        fill(existing, book);
        untitledStubs.remove(monographId);
        if (Objects.isNull(existing.getPublisherId())) {
            existing.setPublisherId(publisherResolver.resolveOrCreate(output.book().publisher(),
                converters.languageOf(record), output.book().publicationLocation()));
        }

        monographService.editMonograph(monographId, existing);

        return "book filled the stub of monograph " + monographId;
    }

    // A chapter giving the year of a stub created from an undated chapter of the same book
    private void dateUndatedStub(HydratorCVModel.Output output, Integer monographId) {
        var date = conversionUtil.flexibleDate(
            converters.yearDate(output.bookChapter().publicationYear()));

        if (Objects.isNull(date) || !undatedStubs.remove(monographId)) {
            return;
        }

        var stub = monographService.readMonographById(monographId);
        stub.setDocumentDate(date);
        monographService.editMonograph(monographId, stub);
    }

    // A chapter naming the book of a stub created untitled from its ISBN
    private void nameUntitledStub(HydratorCVModel.Curriculum record,
                                  HydratorCVModel.Output output, Integer monographId) {
        var bookTitle = output.bookChapter().bookTitle();

        if (isBlank(bookTitle) || !untitledStubs.remove(monographId)) {
            return;
        }

        var stub = monographService.readMonographById(monographId);
        if (Objects.isNull(stub.getDocumentDate())) {
            stub.setDocumentDate(conversionUtil.flexibleDate(
                converters.yearDate(output.bookChapter().publicationYear())));
        }

        // Core cannot edit a monograph without a date
        if (Objects.isNull(stub.getDocumentDate())) {
            return;
        }

        stub.setTitle(
            conversionUtil.multilingualContent(bookTitle.trim(), converters.languageOf(record)));
        monographService.editMonograph(monographId, stub);
    }

    private boolean notInformed(List<MultilingualContentDTO> title) {
        return isEmpty(title) || title.stream()
            .allMatch(content -> NOT_INFORMED.equals(content.getContent()));
    }

    private void fill(MonographDTO stub, MonographDTO book) {
        if (notInformed(stub.getTitle()) && !notInformed(book.getTitle())) {
            stub.setTitle(book.getTitle());
        }

        var contributions = new ArrayList<>(stub.getContributions());

        for (var contribution : book.getContributions()) {
            var same = contributions.stream()
                .filter(other -> Objects.equals(other.getContributionType(),
                    contribution.getContributionType()) &&
                    conversionUtil.namesMatch(other.getPersonName(), contribution.getPersonName()))
                .findFirst();

            if (same.isPresent()) {
                if (Objects.isNull(same.get().getPersonId())) {
                    same.get().setPersonId(contribution.getPersonId());
                }
                continue;
            }

            contribution.setOrderNumber(contributions.size() + 1);
            contributions.add(contribution);
        }

        stub.setContributions(contributions);
        stub.setVolume(firstNonBlank(stub.getVolume(), book.getVolume()));
        stub.setPrintISBN(firstNonBlank(stub.getPrintISBN(), book.getPrintISBN()));
        stub.setEisbn(firstNonBlank(stub.getEisbn(), book.getEisbn()));
        stub.setDoi(firstNonBlank(stub.getDoi(), book.getDoi()));
        stub.setScopusId(firstNonBlank(stub.getScopusId(), book.getScopusId()));
        stub.setWebOfScienceId(firstNonBlank(stub.getWebOfScienceId(),
            book.getWebOfScienceId()));
        stub.setHandleId(firstNonBlank(stub.getHandleId(), book.getHandleId()));
        stub.setNumberOfPages(firstNonNull(stub.getNumberOfPages(), book.getNumberOfPages()));
        if (Objects.isNull(stub.getResearchAreasId()) || stub.getResearchAreasId().isEmpty()) {
            stub.setResearchAreasId(book.getResearchAreasId());
        }
        stub.setCountryId(firstNonNull(stub.getCountryId(), book.getCountryId()));
        stub.setPublicationStatus(firstNonNull(stub.getPublicationStatus(),
            book.getPublicationStatus()));
        stub.setPeerReviewed(Boolean.TRUE.equals(stub.getPeerReviewed()) ||
            Boolean.TRUE.equals(book.getPeerReviewed()));

        if (Objects.isNull(stub.getDocumentDate())) {
            stub.setDocumentDate(book.getDocumentDate());
        }

        if (isEmpty(stub.getEdition())) {
            stub.setEdition(book.getEdition());
        }

        if (isEmpty(stub.getCity())) {
            stub.setCity(book.getCity());
        }

        if (isEmpty(stub.getKeywords())) {
            stub.setKeywords(book.getKeywords());
        }

        if (isEmpty(stub.getLanguageIds())) {
            stub.setLanguageIds(book.getLanguageIds());
        }

        var uris = new HashSet<>(Objects.requireNonNullElse(stub.getUris(), Set.<String>of()));
        uris.addAll(Objects.requireNonNullElse(book.getUris(), Set.of()));
        stub.setUris(uris);
    }

    private String titleKey(String title, String year) {
        return "title:" + TRAILING_PUNCTUATION.matcher(conversionUtil.normalise(title))
            .replaceFirst("") + "|" + Objects.toString(year, "").trim();
    }

    // Either may be null, unlike Objects.requireNonNullElse
    private <T> T firstNonNull(T first, T second) {
        return Objects.nonNull(first) ? first : second;
    }

    private String firstNonBlank(String first, String second) {
        return isBlank(first) ? (isBlank(second) ? first : second) : first;
    }

    private boolean isEmpty(Collection<?> values) {
        return Objects.isNull(values) || values.isEmpty();
    }

    @Override
    public void clearCache() {
        monographIds.clear();
        untitledStubs.clear();
        undatedStubs.clear();
    }

    private List<String> isbns(HydratorCVModel.Curriculum record, HydratorCVModel.Output output) {
        var valid = new ArrayList<String>();

        converters.bookIsbns(output.bookChapter().identifiers()).forEach(isbn -> {
            if (ISBN.matcher(isbn).matches()) {
                valid.add(isbn);
            } else {
                dropped(record, output, "invalid isbn format: '" + isbn + "'");
            }
        });

        return valid;
    }

    /**
     * A monograph already holding the ISBN. One of another type cannot take the chapter, and its
     * ISBN cannot be reused, so the chapter falls back to a book matched by title.
     */
    private Optional<Integer> existingByIsbn(HydratorCVModel.Curriculum record,
                                             HydratorCVModel.Output output, List<String> isbns) {
        for (var isbn : isbns) {
            var monograph = monographService.findMonographByIsbn(isbn, isbn);

            if (Objects.isNull(monograph)) {
                continue;
            }

            if (MonographType.EDITED_BOOK.equals(monograph.getMonographType())) {
                return Optional.of(monograph.getId());
            }

            // A migrated book turns out to have chapters, which core keeps in edited books only
            if (recordLogRepository.isWrittenTarget(HydratorSource.NAME,
                MigrationEntityType.MONOGRAPH, monograph.getId())) {
                var book = monographService.readMonographById(monograph.getId());
                book.setMonographType(MonographType.EDITED_BOOK);
                monographService.editMonograph(monograph.getId(), book);
                migrationLog.valueDropped(HydratorSource.NAME,
                    MigrationEntityType.MONOGRAPH_PUBLICATION.name(),
                    converters.outputKey(record, output), HydratorMappingRule.cv(109),
                    "monograph " + monograph.getId() + " was a " + monograph.getMonographType() +
                        ", switched to EDITED_BOOK to hold the chapter");
                return Optional.of(monograph.getId());
            }

            dropped(record, output, "isbn '" + isbn + "' belongs to monograph " +
                monograph.getId() + " of type " + monograph.getMonographType() +
                ", not an edited book");
            return Optional.empty();
        }

        return Optional.empty();
    }

    private Optional<Integer> storedStub(String key) {
        return recordLogRepository.findTargetEntityId(HydratorSource.NAME,
            MigrationEntityType.MONOGRAPH, key);
    }

    private Integer create(String key, HydratorCVModel.Curriculum record,
                           HydratorCVModel.Output output, List<String> isbns,
                           boolean performIndex) {
        if (!isbns.isEmpty() && existsWithOtherType(isbns)) {
            return null;
        }

        var chapter = output.bookChapter();
        var language = converters.languageOf(record);
        var title = isBlank(chapter.bookTitle()) ? NOT_INFORMED : chapter.bookTitle().trim();

        var dto = new MonographDTO();
        dto.setMonographType(MonographType.EDITED_BOOK);
        dto.setTitle(conversionUtil.multilingualContent(title, language));
        dto.setSubTitle(List.of());
        dto.setDescription(List.of());
        dto.setKeywords(List.of());
        dto.setUris(new HashSet<>());
        dto.setDocumentDate(
            conversionUtil.flexibleDate(converters.yearDate(chapter.publicationYear())));
        dto.setContributions(converters.editorContributions(record, chapter.editors()));
        dto.setPrintISBN(isbns.isEmpty() ? null : isbns.get(0));
        dto.setEisbn(isbns.size() > 1 ? isbns.get(1) : null);
        dto.setVolume(isBlank(chapter.bookVolume()) ? null : chapter.bookVolume().trim());

        if (!isBlank(chapter.bookEdition())) {
            dto.setEdition(conversionUtil.multilingualContent(chapter.bookEdition(), language));
        }

        var languageId = conversionUtil.localeLanguageId(language);
        dto.setLanguageIds(Objects.isNull(languageId) ? new ArrayList<>() :
            new ArrayList<>(List.of(languageId)));

        converters.applyLocation(dto, language, chapter.publicationLocation());
        dto.setPublisherId(publisherResolver.resolveOrCreate(chapter.bookPublisher(), language,
            chapter.publicationLocation()));

        var created = monographService.createMonograph(dto, performIndex);
        migrationLog.stubCreated(HydratorSource.NAME, MigrationEntityType.MONOGRAPH.name(), key,
            created.getId(), title);
        recordLogRepository.record(MigrationRecordLog.builder()
            .source(HydratorSource.NAME)
            .entityType(MigrationEntityType.MONOGRAPH)
            .sourceKey(key)
            .status(MigrationItemStatus.CREATED)
            .targetEntityId(created.getId())
            .processedAt(Instant.now())
            .build());

        if (!isbns.isEmpty() && NOT_INFORMED.equals(title)) {
            untitledStubs.add(created.getId());
        }

        if (!isbns.isEmpty() && Objects.isNull(dto.getDocumentDate())) {
            undatedStubs.add(created.getId());
        }

        return created.getId();
    }

    // The second ISBN may already be on a monograph of another type, which would reject the stub
    private boolean existsWithOtherType(List<String> isbns) {
        return isbns.stream()
            .map(isbn -> monographService.findMonographByIsbn(isbn, isbn))
            .filter(Objects::nonNull)
            .map(Monograph::getMonographType)
            .anyMatch(type -> !MonographType.EDITED_BOOK.equals(type));
    }

    private void dropped(HydratorCVModel.Curriculum record, HydratorCVModel.Output output,
                         String reason) {
        migrationLog.valueDropped(HydratorSource.NAME,
            MigrationEntityType.MONOGRAPH_PUBLICATION.name(), converters.outputKey(record, output),
            HydratorMappingRule.cv(IDENTIFIERS_RULE), reason);
    }

    private String digits(String isbn) {
        return isbn.replaceAll("[^0-9X]", "");
    }

    private boolean isBlank(String value) {
        return Objects.isNull(value) || value.isBlank();
    }
}
