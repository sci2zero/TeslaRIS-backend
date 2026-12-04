package rs.teslaris.importer.service.interfaces;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import rs.teslaris.core.dto.document.Importable;
import rs.teslaris.core.dto.document.ProceedingsDTO;
import rs.teslaris.core.dto.document.PublicationSeriesDTO;
import rs.teslaris.core.dto.institution.OrganisationUnitDTO;
import rs.teslaris.core.dto.person.PersonResponseDTO;
import rs.teslaris.importer.dto.IgnoredImportDTO;

@Service
public interface CommonLoader {

    <R> R loadRecordsWizard(Integer userId, Integer institutionId, String recordId);

    <R> R loadSkippedRecordsWizard(Integer userId, Integer institutionId);

    void skipRecord(Integer userId, Integer institutionId, Boolean removeFromRecord);

    void ignoreRecord(Integer userId, Integer institutionId);

    Page<IgnoredImportDTO> findIgnoredRecords(Integer institutionId, Pageable pageable);

    void restoreIgnoredRecord(String recordId);

    void markRecordAsLoaded(Integer userId, Integer institutionId, Integer oldDocumentId,
                            Integer newDocumentId);

    Integer countRemainingDocumentsForLoading(Integer userId, Integer institutionId);

    OrganisationUnitDTO createInstitution(String importId, Integer userId, Integer institutionId);

    PersonResponseDTO createPerson(String importId, Integer userId, Integer institutionId);

    PublicationSeriesDTO createJournal(String eIssn, String printIssn, Integer userId,
                                       Integer institutionId);

    ProceedingsDTO createProceedings(Integer userId, Integer institutionId);

    void updateManuallySelectedPersonIdentifiers(String importId, Integer selectedPersonId,
                                                 Integer userId, Integer institutionId);

    void updateManuallySelectedInstitutionIdentifiers(String importId,
                                                      Integer selectedInstitutionId, Integer userId,
                                                      Integer institutionId);

    void updateManuallySelectedPublicationSeriesIdentifiers(String eIssn, String printIssn,
                                                            Integer selectedPubSeriesId,
                                                            Integer userId,
                                                            Integer institutionId);

    void updateManuallySelectedConferenceIdentifiers(Integer selectedConferenceId, Integer userId,
                                                     Integer institutionId);

    void prepareOldDocumentForOverwriting(Integer userId, Integer institutionId,
                                          Integer oldDocumentId);

    Importable readEnrichmentMetadata(Integer documentId);
}
