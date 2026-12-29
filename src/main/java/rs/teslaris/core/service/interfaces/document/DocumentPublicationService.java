package rs.teslaris.core.service.interfaces.document;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.document.DocumentDTO;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.dto.document.DocumentIdentifierUpdateDTO;
import rs.teslaris.core.indexmodel.DocumentPublicationIndex;
import rs.teslaris.core.indexmodel.DocumentPublicationType;
import rs.teslaris.core.model.document.BibliographicFormat;
import rs.teslaris.core.model.document.Document;
import rs.teslaris.core.model.document.DocumentContributionType;
import rs.teslaris.core.service.interfaces.JPAService;
import rs.teslaris.core.util.functional.Pair;
import rs.teslaris.core.util.functional.Triple;
import rs.teslaris.core.util.institution.OrganisationUnitAssociationCalculator.Contribution;
import rs.teslaris.core.util.search.SearchRequestType;
import rs.teslaris.core.util.visibility.VisibilityFilter;

@Service
public interface DocumentPublicationService extends JPAService<Document> {

    Document findOne(Integer documentId);

    DocumentDTO readDocumentPublication(Integer documentId);

    DocumentDTO readTypedDocumentPublication(Integer documentId);

    String readBibliographicMetadataById(Integer datasetId, BibliographicFormat format);

    Document findDocumentByOldId(Integer documentId);

    Page<DocumentPublicationIndex> findResearcherPublications(Integer authorId,
                                                              List<Integer> ignore,
                                                              List<String> tokens,
                                                              List<DocumentPublicationType> allowedTypes,
                                                              DocumentContributionType contributionType,
                                                              Pageable pageable);

    List<Integer> getResearchOutputIdsForDocument(Integer documentId);

    Page<DocumentPublicationIndex> findPublicationsForPublisher(Integer publisherId,
                                                                Pageable pageable);

    Page<DocumentPublicationIndex> findPublicationsForOrganisationUnit(Integer organisationUnitId,
                                                                       List<String> tokens,
                                                                       List<DocumentPublicationType> allowedTypes,
                                                                       Boolean notArchivedOnly,
                                                                       Pageable pageable);

    Long getPublicationCount();

    void updateDocumentApprovalStatus(Integer documentId, Boolean isApproved);

    DocumentFileResponseDTO addDocumentFile(Integer documentId, DocumentFileDTO documentFile,
                                            Boolean isProof);

    void deleteDocumentFile(Integer documentId, Integer documentFileId);

    void deleteDocumentPublication(Integer documentId);

    List<Integer> getContributorIds(Integer publicationId);

    List<Contribution> getContributionsForAssociation(Integer publicationId);

    void indexContributionFields(Document document, DocumentPublicationIndex index);

    void indexCommonFields(Document document, DocumentPublicationIndex index);

    void reindexDocumentVolatileInformation(Integer documentId);

    DocumentPublicationIndex findDocumentPublicationIndexByDatabaseId(Integer documentId);

    Page<DocumentPublicationIndex> searchDocumentPublications(List<String> tokens,
                                                              Pageable pageable,
                                                              SearchRequestType type,
                                                              Integer institutionId,
                                                              Integer commissionId,
                                                              Boolean authorReprint,
                                                              Boolean unmanaged,
                                                              List<DocumentPublicationType> allowedTypes,
                                                              Boolean notArchivedOnly,
                                                              Boolean showProceedings,
                                                              Boolean emptyProceedingsOnly,
                                                              Boolean noContributionsProceedingsOnly,
                                                              Integer authorId);

    Page<DocumentPublicationIndex> searchDocumentPublications(List<String> tokens,
                                                              Pageable pageable,
                                                              SearchRequestType type,
                                                              Integer institutionId,
                                                              Integer commissionId,
                                                              Boolean authorReprint,
                                                              Boolean unmanaged,
                                                              List<DocumentPublicationType> allowedTypes,
                                                              Boolean notArchivedOnly,
                                                              Boolean showProceedings,
                                                              Boolean emptyProceedingsOnly,
                                                              Boolean noContributionsProceedingsOnly,
                                                              Integer authorId,
                                                              VisibilityFilter visibilityFilter);

    Page<DocumentPublicationIndex> findDocumentDuplicates(List<String> titles, String doi,
                                                          String scopusId, String openAlexId,
                                                          String webOfScienceId,
                                                          List<String> internalIdentifiers);

    Page<DocumentPublicationIndex> findNonAffiliatedDocuments(Integer organisationUnitId,
                                                              Integer personId,
                                                              Pageable pageable);

    void massAssignContributionInstitution(Integer organisationUnitId, Integer personId,
                                           List<Integer> documentIds, Boolean deleteOthers);

    void deleteIndexes();

    void reorderDocumentContributions(Integer documentId, Integer contributionId,
                                      Integer oldContributionOrderNumber,
                                      Integer newContributionOrderNumber);

    void unbindResearcherFromContribution(Integer personId, Integer documentId);

    void unbindInstitutionResearchersFromDocument(Integer institutionId, Integer documentId);

    boolean isIdentifierInUse(String identifier, Integer documentPublicationId);

    Pair<Long, Long> getDocumentCountsBelongingToInstitution(Integer institutionId);

    Pair<Long, Long> getAssessedDocumentCountsForCommission(Integer institutionId,
                                                            Integer commissionId);

    List<Triple<String, List<MultilingualContentDTO>, String>> getSearchFields(
        Boolean onlyExportFields);

    List<Pair<String, Long>> getWordCloudForSingleDocument(Integer documentId,
                                                           DocumentPublicationType documentType,
                                                           String language);

    Optional<Document> findDocumentByCommonIdentifier(String doi, String openAlexId,
                                                      String scopusId, String webOfScienceId);

    boolean isDoiInUse(String doi);

    void archiveDocument(Integer documentId);

    void unarchiveDocument(Integer documentId);

    void reindexEmploymentInformationForAllPersonPublications(Integer personId);

    void deleteNonManagedDocuments();

    void updateDocumentIdentifiers(Integer documentId, DocumentIdentifierUpdateDTO requestDTO);

    void deleteIndexesByType(DocumentPublicationType type);
}
