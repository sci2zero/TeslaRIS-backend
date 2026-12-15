package rs.teslaris.core.service.impl.document;

import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import jakarta.annotation.Nullable;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.tika.Tika;
import org.apache.tika.io.FilenameUtils;
import org.apache.tika.language.detect.LanguageDetector;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.InputStreamResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.converter.document.DocumentFileConverter;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.indexmodel.DocumentFileIndex;
import rs.teslaris.core.indexrepository.DocumentFileIndexRepository;
import rs.teslaris.core.indexrepository.DocumentPublicationIndexRepository;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.document.AccessRights;
import rs.teslaris.core.model.document.Document;
import rs.teslaris.core.model.document.DocumentFile;
import rs.teslaris.core.model.document.ResourceType;
import rs.teslaris.core.model.document.Thesis;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.model.user.UserRole;
import rs.teslaris.core.repository.document.DocumentFileRepository;
import rs.teslaris.core.repository.document.DocumentRepository;
import rs.teslaris.core.service.impl.JPAServiceImpl;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.commontypes.SearchService;
import rs.teslaris.core.service.interfaces.document.DocumentFileService;
import rs.teslaris.core.service.interfaces.document.DocumentLookupService;
import rs.teslaris.core.service.interfaces.document.FileService;
import rs.teslaris.core.util.exceptionhandling.exception.CantEditException;
import rs.teslaris.core.util.exceptionhandling.exception.LoadingException;
import rs.teslaris.core.util.exceptionhandling.exception.MissingDataException;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.core.util.exceptionhandling.exception.StorageException;
import rs.teslaris.core.util.files.InMemoryMultipartFile;
import rs.teslaris.core.util.files.ResourceMultipartFile;
import rs.teslaris.core.util.language.LanguageAbbreviations;
import rs.teslaris.core.util.reindex.ReindexResumeState;
import rs.teslaris.core.util.search.ExpressionTransformer;
import rs.teslaris.core.util.search.SearchRequestType;
import rs.teslaris.core.util.session.SessionUtil;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;

@Service
@RequiredArgsConstructor
@Traceable
@Slf4j
public class DocumentFileServiceImpl extends JPAServiceImpl<DocumentFile>
    implements DocumentFileService {

    private final FileService fileService;

    private final DocumentFileRepository documentFileRepository;

    private final DocumentRepository documentRepository;

    private final DocumentLookupService documentLookupService;

    private final DocumentPublicationIndexRepository documentPublicationIndexRepository;

    private final MultilingualContentService multilingualContentService;

    private final DocumentFileIndexRepository documentFileIndexRepository;

    private final LanguageDetector languageDetector;

    private final SearchService<DocumentFileIndex> searchService;

    private final ExpressionTransformer expressionTransformer;

    private final Tika tika = new Tika();

    @Value("${document_file.approved_by_default}")
    private Boolean documentFileApprovedByDefault;

    @Value("${migration-mode.enabled}")
    private Boolean migrationModeEnabled;


    @Override
    protected JpaRepository<DocumentFile, Integer> getEntityRepository() {
        return documentFileRepository;
    }

    @Override
    @Transactional
    @Deprecated(forRemoval = true)
    public DocumentFile findDocumentFileById(Integer id) {
        return documentFileRepository.findById(id).orElseThrow(
            () -> new NotFoundException("Document file with given id does not exist."));
    }

    @Override
    @Transactional
    public DocumentFile getDocumentByServerFilename(String serverFilename) {
        return documentFileRepository.getReferenceByServerFilename(serverFilename)
            .orElseThrow(() -> new NotFoundException("Document with given name does not exist."));
    }

    @Override
    public Optional<DocumentFileIndex> findDocumentFileIndexByDatabaseId(Integer databaseId) {
        return documentFileIndexRepository.findDocumentFileIndexByDatabaseId(databaseId);
    }

    private void setCommonFields(DocumentFile documentFile, DocumentFileDTO documentFileDTO) {
        if (documentFileDTO.getFile().getSize() > 0) {
            documentFile.setFilename(documentFileDTO.getFile().getOriginalFilename());
            documentFile.setMimeType(detectMimeType(documentFileDTO.getFile()));
            documentFile.setFileSize(
                Math.floorDiv(documentFileDTO.getFile().getSize(), (1024 * 1024)));
        }

        if (Objects.nonNull(documentFileDTO.getDescription())) {
            documentFile.setDescription(
                multilingualContentService.getMultilingualContent(
                    documentFileDTO.getDescription()));
        }

        documentFile.setResourceType(documentFileDTO.getResourceType());
        documentFile.setAccessRights(documentFileDTO.getAccessRights());

        if (documentFile.getAccessRights().equals(AccessRights.OPEN_ACCESS)) {
            if ((documentFile.getResourceType().equals(ResourceType.OFFICIAL_PUBLICATION) ||
                documentFile.getResourceType().equals(ResourceType.PREPRINT)) &&
                Objects.isNull(documentFileDTO.getLicense())) {
                throw new MissingDataException(
                    "You have to provide CC licence for open access documents.");
            }
            documentFile.setLicense(documentFileDTO.getLicense());
        }

        documentFile.setTimestamp(LocalDateTime.now());
    }

    @Override
    @Transactional
    public DocumentFile saveNewDocument(DocumentFileDTO documentFile, Boolean index) {
        var newDocumentFile = new DocumentFile();

        setCommonFields(newDocumentFile, documentFile);

        if (!index) {
            documentFile.setResourceType(
                ResourceType.PROOF); // Save every non-indexed (proof) as its own type
        }

        return saveDocument(documentFile, newDocumentFile, index);
    }

    @Override
    @Transactional
    public DocumentFile saveNewPublicationDocument(DocumentFileDTO documentFile, Boolean index,
                                                   Document document, boolean trusted) {
        var newDocumentFile = new DocumentFile();

        setCommonFields(newDocumentFile, documentFile);
        if (documentFile.getAccessRights().equals(AccessRights.OPEN_ACCESS)) {
            newDocumentFile.setIsVerifiedData(trusted);
        } else {
            newDocumentFile.setIsVerifiedData(true);
        }

        newDocumentFile.setDocument(document);

        if (!index) {
            documentFile.setResourceType(
                ResourceType.PROOF); // Save every non-indexed (proof) as its own type
        }

        return saveDocument(documentFile, newDocumentFile, index);
    }

    @Override
    @Transactional
    public DocumentFile saveNewPersonalDocument(DocumentFileDTO documentFile, Boolean index,
                                                Person person) {
        var newDocumentFile = new DocumentFile();

        setCommonFields(newDocumentFile, documentFile);
        newDocumentFile.setIsVerifiedData(false);
        newDocumentFile.setPerson(person);

        if (!index) {
            documentFile.setResourceType(
                ResourceType.PROOF); // Save every non-indexed (proof) as its own type
        }

        return saveDocument(documentFile, newDocumentFile, index);
    }

    @Override
    @Transactional
    public DocumentFile saveNewPreliminaryDocument(DocumentFileDTO documentFile) {
        var newDocumentFile = new DocumentFile();

        setCommonFields(newDocumentFile, documentFile);
        newDocumentFile.setCanEdit(false);
        newDocumentFile.setLatest(true);
        newDocumentFile.setIsVerifiedData(true);

        return saveDocument(documentFile, newDocumentFile, false);
    }

    private DocumentFile saveDocument(DocumentFileDTO documentFile, DocumentFile newDocumentFile,
                                      Boolean index) {
        var serverFilename =
            fileService.store(documentFile.getFile(), UUID.randomUUID().toString());
        newDocumentFile.setServerFilename(serverFilename);

        newDocumentFile.setApproveStatus(
            documentFileApprovedByDefault ? ApproveStatus.APPROVED : ApproveStatus.REQUESTED);
        var savedDocumentFile = save(newDocumentFile);

        if (index && (documentFile.getResourceType().equals(ResourceType.OFFICIAL_PUBLICATION) ||
            documentFile.getResourceType().equals(ResourceType.PREPRINT)) &&
            newDocumentFile.getApproveStatus().equals(ApproveStatus.APPROVED)) {
            parseAndIndexPdfDocument(newDocumentFile, documentFile.getFile(), serverFilename,
                new DocumentFileIndex());
        }

        return savedDocumentFile;
    }

    @Override
    @Transactional
    public DocumentFileResponseDTO editDocumentFile(DocumentFileDTO documentFile, Boolean index,
                                                    Integer documentId) {
        var documentFileResponse = editDocumentFile(documentFile, index);
        Document boundDocument = null;

        if (Objects.nonNull(documentId) && index) {
            documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(documentId)
                .ifPresent(documentIndex -> {
                    documentIndex.setIsOpenAccess(
                        documentRepository.isDocumentPubliclyAvailable(documentId));
                    documentPublicationIndexRepository.save(documentIndex);
                });

            boundDocument = documentLookupService.fastDocumentLookup(documentId);
        }

        if (SessionUtil.isUserLoggedIn()) {
            var loggedInUser = SessionUtil.getLoggedInUser();
            if (Objects.nonNull(loggedInUser) &&
                (loggedInUser.getAuthority().getName().equals(UserRole.ADMIN.name()) ||
                    loggedInUser.getAuthority().getName()
                        .equals(UserRole.INSTITUTIONAL_EDITOR.name()) ||
                    loggedInUser.getAuthority().getName()
                        .equals(UserRole.INSTITUTIONAL_LIBRARIAN.name()))) {
                var file = findDocumentFileById(documentFile.getId());
                file.setIsVerifiedData(true);
                save(file);
                refreshParentDocumentValidationStatus(boundDocument);
            } else if (Objects.nonNull(loggedInUser) &&
                documentFile.getAccessRights().equals(AccessRights.OPEN_ACCESS) &&
                loggedInUser.getAuthority().getName().equals(UserRole.RESEARCHER.name())) {
                var file = findDocumentFileById(documentFile.getId());
                file.setIsVerifiedData(false);
                save(file);
                refreshParentDocumentValidationStatus(boundDocument);
            }
        }

        return documentFileResponse;
    }

    private void refreshParentDocumentValidationStatus(Document document) {
        if (Objects.nonNull(document)) {
            document.setAreFilesValid(document.getFileItems().stream()
                .allMatch(DocumentFile::getIsVerifiedData));
            documentRepository.save(document);

            documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(
                document.getId()).ifPresent(docIndex -> {
                    docIndex.setAreFilesValid(document.getAreFilesValid());
                    documentPublicationIndexRepository.save(docIndex);
                }
            );
        }
    }

    @Override
    @Transactional
    public DocumentFileResponseDTO editDocumentFile(DocumentFileDTO documentFile, Boolean index) {
        var documentFileToEdit = findDocumentFileById(documentFile.getId());
        Document boundDocument = null;

        if (Objects.nonNull(documentFileToEdit.getDocument()) &&
            (boundDocument = documentLookupService.fastDocumentLookup(
                documentFileToEdit.getDocument().getId())).getIsArchived() &&
            !(migrationModeEnabled && SessionUtil.isUserLoggedInAndAdmin())) {
            throw new CantEditException("Document is archived. Can't edit.");
        }

        var oldResourceType = documentFileToEdit.getResourceType();

        if (!SessionUtil.isUserLoggedInAndAdmin() && !documentFileToEdit.getCanEdit()) {
            throw new StorageException(
                "Document file with ID " + documentFile.getId() + " can't be edited.");
        }

        setCommonFields(documentFileToEdit, documentFile);

        if ((documentFile.getResourceType().equals(ResourceType.STATEMENT) ||
            documentFile.getResourceType().equals(ResourceType.PREPRINT)) &&
            (SessionUtil.isUserLoggedInAndLibrarian() || SessionUtil.isUserLoggedInAndAdmin())) {
            var thesis =
                documentLookupService.fastDocumentLookup(documentFileToEdit.getDocument().getId());
            if (thesis instanceof Thesis &&
                !((Thesis) thesis).getPublicReviewEndDates().isEmpty()) {
                documentFileToEdit.setIsArchived(
                    Objects.requireNonNullElse(documentFile.getIsArchived(), false));
            }
        }

        if (!index) {
            documentFile.setResourceType(
                ResourceType.PROOF); // Save every non-indexed (proof) as supplement
        }

        if (documentFile.getFile().getSize() > 0) {
            var serverFilename =
                fileService.store(documentFile.getFile(), documentFileToEdit.getServerFilename());
            documentFileToEdit.setServerFilename(serverFilename);

            if (index &&
                (documentFile.getResourceType().equals(ResourceType.OFFICIAL_PUBLICATION) ||
                    documentFile.getResourceType().equals(ResourceType.PREPRINT)) &&
                documentFileToEdit.getApproveStatus().equals(ApproveStatus.APPROVED)) {
                try {
                    var documentIndexToUpdate =
                        documentFileIndexRepository.findDocumentFileIndexByDatabaseId(
                            documentFileToEdit.getId()).orElse(new DocumentFileIndex());

                    parseAndIndexPdfDocument(documentFileToEdit, documentFile.getFile(),
                        documentFileToEdit.getServerFilename(), documentIndexToUpdate);
                } catch (NotFoundException e) {
                    return DocumentFileConverter.toDTO(
                        documentFileRepository.save(documentFileToEdit));
                }
            }
            documentFileIndexRepository.findDocumentFileIndexByDatabaseId(
                documentFileToEdit.getId()).ifPresent(documentFileIndexRepository::delete);
        }

        var savedDocumentFile = documentFileRepository.save(documentFileToEdit);

        if (!documentFile.getResourceType().equals(oldResourceType)) {
            handlePossibleReindexing(documentFile, documentFileToEdit, oldResourceType,
                boundDocument);
        }

        return DocumentFileConverter.toDTO(savedDocumentFile);
    }

    public void handlePossibleReindexing(DocumentFileDTO documentFile,
                                         DocumentFile documentFileToEdit,
                                         ResourceType oldResourceType,
                                         Document boundDocument) {
        var indexableResourceTypes =
            List.of(ResourceType.OFFICIAL_PUBLICATION, ResourceType.PREPRINT);

        if (!indexableResourceTypes.contains(documentFile.getResourceType())) {
            documentFileIndexRepository.findDocumentFileIndexByDatabaseId(
                documentFileToEdit.getId()).ifPresent(documentFileIndexRepository::delete);
        } else {
            try {
                MultipartFile fileContent;
                try (var resource =
                         fileService.loadAsResource(documentFileToEdit.getServerFilename())) {
                    fileContent = getMultipartFileFromObjectResponse(resource, documentFileToEdit);
                }
                parseAndIndexPdfDocument(documentFileToEdit, fileContent,
                    documentFileToEdit.getServerFilename(), new DocumentFileIndex());
            } catch (Exception e) {
                log.error("SERIOUS: Could not find file ('{}','{}'). Possible data loss.",
                    documentFileToEdit.getServerFilename(), documentFileToEdit.getFilename());
            }
        }

        if (indexableResourceTypes.contains(oldResourceType) &&
            indexableResourceTypes.contains(documentFileToEdit.getResourceType())) {
            return; // reindex is not needed
        }

        if (Objects.nonNull(boundDocument)) {
            documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(
                boundDocument.getId()).ifPresent(documentIndex -> {
                documentIndex.setFullTextSr("");
                documentIndex.setFullTextOther("");

                boundDocument.getFileItems().forEach(fileToReindex -> {
                    if (!fileToReindex.getResourceType().equals(ResourceType.PREPRINT) &&
                        !fileToReindex.getResourceType()
                            .equals(ResourceType.OFFICIAL_PUBLICATION)) {
                        return;
                    }

                    var file =
                        documentFileIndexRepository.findDocumentFileIndexByDatabaseId(
                            fileToReindex.getId());
                    if (file.isEmpty()) {
                        return;
                    }

                    documentIndex.setFullTextSr(
                        documentIndex.getFullTextSr() + file.get().getPdfTextSr());
                    documentIndex.setFullTextOther(
                        documentIndex.getFullTextOther() + " " +
                            file.get().getPdfTextOther());
                });

                documentPublicationIndexRepository.save(documentIndex);
            });
        }
    }

    @Override
    @Transactional
    public void deleteDocumentFile(String serverFilename) {
        documentFileRepository.getReferenceByServerFilename(serverFilename)
            .ifPresent(documentFileToDelete -> {
                fileService.delete(serverFilename);
                delete(documentFileToDelete.getId());
            });
    }

    @Override
    @Transactional
    public void changeApproveStatus(Integer documentFileId, Boolean approved) throws IOException {
        var documentFile = findOne(documentFileId);
        documentFile.setApproveStatus(approved ? ApproveStatus.APPROVED : ApproveStatus.DECLINED);
        save(documentFile);

        MultipartFile fileContent;
        try (var fileResource = fileService.loadAsResource(documentFile.getServerFilename())) {
            fileContent = new ResourceMultipartFile(documentFile.getServerFilename(),
                documentFile.getFilename(),
                documentFile.getMimeType(),
                new ByteArrayResource(
                    new InputStreamResource(fileResource).getContentAsByteArray()));
        }

        parseAndIndexPdfDocument(documentFile, fileContent, documentFile.getServerFilename(),
            new DocumentFileIndex());
    }

    private String detectMimeType(MultipartFile file) {
        var originalFilename = FilenameUtils.normalize(
            Objects.requireNonNullElse(file.getOriginalFilename(), ""));

        String trueMimeType;
        String specifiedMimeType;

        try {
            var originalFilenamePath = Path.of(originalFilename);
            if (migrationModeEnabled && SessionUtil.isUserLoggedInAndAdmin()) {
                return Files.probeContentType(originalFilenamePath);
            }

            var contentAnalyzer = new Tika();
            trueMimeType = contentAnalyzer.detect(file.getInputStream());

            if (originalFilename.isEmpty()) {
                throw new StorageException("File does not have a valid name.");
            }
            specifiedMimeType = Files.probeContentType(originalFilenamePath);

        } catch (IOException e) {
            throw new StorageException("Failed to detect MIME type for file.");
        }

        if (!trueMimeType.equals(specifiedMimeType)) {
            if (!(trueMimeType.contains("zip") && specifiedMimeType.contains("zip"))) {
                throw new StorageException(String.format(
                    "MIME type mismatch: detected [%s], specified [%s]. Aborting.",
                    trueMimeType,
                    specifiedMimeType
                ));
            }
        }

        return trueMimeType;
    }

    @Override
    @Transactional
    public void parseAndIndexPdfDocument(DocumentFile documentFile, MultipartFile multipartPdfFile,
                                         String serverFilename, DocumentFileIndex documentIndex) {
        if (!isPdfFile(multipartPdfFile)) {
            return;
        }

        try (var inputStream = multipartPdfFile.getInputStream()) {
            var documentContent = extractDocumentContent(inputStream);
            var documentTitle = Objects.nonNull(documentFile.getId()) ? documentFile.getFilename() :
                extractDocumentTitle(multipartPdfFile);

            var contentLanguageDetected = detectLanguage(documentContent);
            var titleLanguageDetected = detectLanguage(documentTitle);

            saveDocumentIndex(documentContent, documentTitle, contentLanguageDetected,
                titleLanguageDetected, documentFile, serverFilename, documentIndex);
        } catch (IOException e) {
            throw new LoadingException("Error while trying to index PDF file content.");
        }

        documentFileIndexRepository.save(documentIndex);
    }

    @Override
    @Transactional
    public void parseAndIndexPdfDocument(DocumentFile documentFile, InputStream inputStream,
                                         String documentTitle, String serverFilename,
                                         DocumentFileIndex documentIndex) {
        // only called for duplicated files, no danger from any kind of injection/spoofing
        if (!serverFilename.endsWith(".pdf")) {
            return;
        }

        var documentContent = extractDocumentContent(inputStream);

        var contentLanguageDetected = detectLanguage(documentContent);
        var titleLanguageDetected = detectLanguage(documentTitle);

        saveDocumentIndex(documentContent, documentTitle, contentLanguageDetected,
            titleLanguageDetected, documentFile, serverFilename, documentIndex);

        documentFileIndexRepository.save(documentIndex);
    }

    @Override
    @Transactional
    public Page<DocumentFileIndex> searchDocumentFiles(List<String> tokens,
                                                       Pageable pageable, SearchRequestType type) {
        if (type.equals(SearchRequestType.SIMPLE)) {
            return searchService.runQuery(buildSimpleSearchQuery(tokens),
                pageable,
                DocumentFileIndex.class, "document_file");
        }

        return searchService.runQuery(
            expressionTransformer.parseAdvancedQuery(tokens), pageable,
            DocumentFileIndex.class, "document_file");
    }

    @Override
    @Transactional
    public void deleteIndexes() {
        documentFileIndexRepository.deleteAll();
    }

    @Override
    @Transactional(readOnly = true)
    public CompletableFuture<Void> reindexDocumentFiles(ReindexResumeState resumeState) {
        int pageNumber = 0;
        int chunkSize = 100;
        boolean hasNextPage = true;

        while (hasNextPage) {
            List<DocumentFile> chunk =
                documentFileRepository.findAllIndexable(
                        PageRequest.of(pageNumber, chunkSize, Sort.by(Sort.Direction.ASC, "id")))
                    .getContent();

            chunk.stream()
                .filter(documentFile -> !resumeState.isIndexed(documentFile.getId()))
                .forEach(this::reindexDocumentFile);

            pageNumber++;
            hasNextPage = chunk.size() == chunkSize;
        }

        return null;
    }

    @Override
    @Transactional(readOnly = true)
    public DocumentFileIndex reindexDocumentFile(DocumentFile documentFile) {
        try {
            MultipartFile fileContent;
            try (var resource = fileService.loadAsResource(documentFile.getServerFilename())) {
                fileContent = getMultipartFileFromObjectResponse(resource, documentFile);
            }
            parseAndIndexPdfDocument(documentFile, fileContent, documentFile.getServerFilename(),
                new DocumentFileIndex());
        } catch (Exception e) {
            log.error(
                "Error reindexing ('{}','{}'). Skipping reindexing. Reason: {}",
                documentFile.getServerFilename(), documentFile.getFilename(), e.getMessage());
        }

        return findDocumentFileIndexByDatabaseId(documentFile.getId()).orElse(null);
    }

    @Override
    @Transactional
    @Nullable
    public Integer findDocumentIdForFilename(String filename) {
        var id = documentFileRepository.getDocumentIdByFilename(filename);

        // Try preliminary files if not in file items
        if (Objects.isNull(id)) {
            id = documentFileRepository.getThesisIdByFilename(filename);
        }

        return id;
    }

    private Query buildSimpleSearchQuery(List<String> tokens) {
        var minShouldMatch = (int) Math.ceil(tokens.size() * 0.8);

        return BoolQuery.of(q -> q.must(mb -> mb.bool(b -> {
            tokens.forEach(token -> {
                b.should(sb -> sb.match(
                    m -> m.field("title_sr").query(token)));
                b.should(sb -> sb.match(
                    m -> m.field("title_other").query(token)));
                b.should(sb -> sb.match(
                    m -> m.field("description_sr").query(token)));
                b.should(sb -> sb.match(
                    m -> m.field("description_other").query(token)));
                b.should(sb -> sb.match(
                    m -> m.field("pdf_text_sr").query(token)));
                b.should(sb -> sb.match(
                    m -> m.field("pdf_text_other")
                        .query(token)));
            });
            return b.minimumShouldMatch(Integer.toString(minShouldMatch));
        })))._toQuery();
    }

    private boolean isPdfFile(MultipartFile multipartFile) {
        try {
            var isSpecifiedPDF =
                Objects.equals(multipartFile.getContentType(), "application/pdf");
            if (migrationModeEnabled && SessionUtil.isUserLoggedInAndAdmin()) {
                return isSpecifiedPDF;
            }

            var detectedType = tika.detect(multipartFile.getInputStream());

            if (isSpecifiedPDF && !detectedType.equals("application/pdf")) {
                throw new LoadingException("MIME type mismatch for indexable document.");
            }

            return isSpecifiedPDF;
        } catch (IOException e) {
            return false;
        }
    }

    private String extractDocumentContent(InputStream inputStream) {
        try (var pdDocument = Loader.loadPDF(inputStream.readAllBytes())) {
            var textStripper = new PDFTextStripper();
            return textStripper.getText(pdDocument);
        } catch (IOException e) {
            throw new LoadingException("Error while trying to load PDF file content.");
        }
    }


    private String extractDocumentTitle(MultipartFile multipartPdfFile) {
        var originalFilename = Objects.requireNonNull(multipartPdfFile.getOriginalFilename());
        return originalFilename.split("\\.")[0];
    }

    private String detectLanguage(String text) {
        return languageDetector.detect(text).getLanguage().toUpperCase();
    }

    private void saveDocumentIndex(String documentContent, String documentTitle,
                                   String contentLanguageDetected, String titleLanguageDetected,
                                   DocumentFile documentFile, String serverFilename,
                                   DocumentFileIndex documentIndex) {

        if (contentLanguageDetected.equals(LanguageAbbreviations.CROATIAN) ||
            contentLanguageDetected.equals(LanguageAbbreviations.SERBIAN)) {
            documentIndex.setPdfTextSr(documentContent);
        } else {
            documentIndex.setPdfTextOther(documentContent);
        }

        if (titleLanguageDetected.equals(LanguageAbbreviations.CROATIAN) ||
            titleLanguageDetected.equals(LanguageAbbreviations.SERBIAN)) {
            documentIndex.setTitleSr(documentTitle);
        } else {
            documentIndex.setTitleOther(documentTitle);
        }

        documentIndex.setDescriptionSr("");
        documentFile.getDescription().stream()
            .filter(d -> d.getLanguage().getLanguageTag().startsWith(LanguageAbbreviations.SERBIAN))
            .forEach(
                d -> documentIndex.setDescriptionSr(
                    documentIndex.getDescriptionSr() + d.getContent()));

        documentIndex.setDescriptionOther("");
        documentFile.getDescription().stream()
            .filter(
                d -> !d.getLanguage().getLanguageTag().startsWith(LanguageAbbreviations.SERBIAN))
            .forEach(
                d -> documentIndex.setDescriptionOther(
                    documentIndex.getDescriptionOther() + d.getContent() + " | "));

        documentIndex.setServerFilename(serverFilename);
        documentIndex.setDatabaseId(documentFile.getId());

        documentFileIndexRepository.save(documentIndex);
    }

    public MultipartFile getMultipartFileFromObjectResponse(
        ResponseInputStream<GetObjectResponse> file,
        DocumentFile documentFile)
        throws IOException {
        return new InMemoryMultipartFile(
            documentFile.getFilename(),                   // original filename
            documentFile.getServerFilename(),             // name
            documentFile.getMimeType(),                   // content type
            new ByteArrayInputStream(file.readAllBytes()) // content
        );
    }
}
