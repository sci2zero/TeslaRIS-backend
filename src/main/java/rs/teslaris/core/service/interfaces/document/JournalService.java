package rs.teslaris.core.service.interfaces.document;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import rs.teslaris.core.dto.document.JournalBasicAdditionDTO;
import rs.teslaris.core.dto.document.JournalDTO;
import rs.teslaris.core.dto.document.JournalResponseDTO;
import rs.teslaris.core.indexmodel.JournalIndex;
import rs.teslaris.core.model.commontypes.Language;
import rs.teslaris.core.model.document.Journal;
import rs.teslaris.core.model.document.PublicationSeries;
import rs.teslaris.core.service.interfaces.ExistenceCheckable;
import rs.teslaris.core.util.reindex.ReindexResumeState;
import rs.teslaris.core.util.visibility.VisibilityFilter;

@Service
public interface JournalService extends ExistenceCheckable {

    Page<JournalResponseDTO> readAllJournals(Pageable pageable);

    default Page<JournalIndex> searchJournals(List<String> tokens, Pageable pageable,
                                              Integer institutionId, Integer commissionId) {
        return searchJournals(tokens, pageable, institutionId, commissionId,
            VisibilityFilter.ALL);
    }

    Page<JournalIndex> searchJournals(List<String> tokens, Pageable pageable,
                                      Integer institutionId, Integer commissionId,
                                      VisibilityFilter visibilityFilter);

    Journal findJournalByJournalName(String journalName, Language defaultLanguage,
                                     String eIssn, String printIssn);

    PublicationSeries findOrCreatePublicationSeries(String[] line,
                                                    String defaultLanguageTag,
                                                    String journalName,
                                                    String eIssn, String printIssn,
                                                    boolean issnSpecified);

    JournalResponseDTO readJournal(Integer journalId);

    JournalIndex readJournalByIssn(String eIssn, String printIssn);

    JournalIndex readJournalByIdentifiers(String eIssn, String printIssn, String openAlexId);

    Journal findJournalById(Integer journalId);

    Journal findRaw(Integer journalId);

    Optional<Journal> tryToFindById(Integer journalId);

    Journal findJournalByOldId(Integer journalId);

    Journal createJournal(JournalDTO journalDTO, Boolean index);

    Journal createJournal(JournalBasicAdditionDTO journalDTO);

    void updateJournal(Integer journalId, JournalDTO journalDTO);

    void deleteJournal(Integer journalId);

    void forceDeleteJournal(Integer journalId);

    CompletableFuture<Void> reindexJournals(ReindexResumeState resumeState);

    void indexJournal(Journal journal);

    void indexJournal(Journal journal, JournalIndex index);

    void reindexJournalVolatileInformation(Integer journalId);

    boolean isIdentifierInUse(String identifier, Integer publicationSeriesId);

    void addOldId(Integer id, Integer oldId);

    void save(Journal journal);
}
