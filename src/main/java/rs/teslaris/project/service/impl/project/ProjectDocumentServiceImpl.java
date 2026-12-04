package rs.teslaris.project.service.impl.project;

import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.dto.funding.FundingPartDTO;
import rs.teslaris.core.indexmodel.DocumentPublicationIndex;
import rs.teslaris.core.indexrepository.DocumentPublicationIndexRepository;
import rs.teslaris.core.model.document.Document;
import rs.teslaris.core.repository.document.DocumentRepository;
import rs.teslaris.core.service.impl.JPAServiceImpl;
import rs.teslaris.core.service.interfaces.commontypes.IndexBulkUpdateService;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.document.DocumentPublicationService;
import rs.teslaris.core.util.exceptionhandling.exception.MissingDataException;
import rs.teslaris.project.converter.project.ProjectDocumentConverter;
import rs.teslaris.project.dto.project.ProjectDocumentDTO;
import rs.teslaris.project.model.funding.FundingPart;
import rs.teslaris.project.model.project.Project;
import rs.teslaris.project.model.project.ProjectDocument;
import rs.teslaris.project.repository.funding.FundingPartRepository;
import rs.teslaris.project.repository.project.ProjectDocumentRepository;
import rs.teslaris.project.service.interfaces.project.ProjectDocumentService;
import rs.teslaris.project.service.interfaces.project.ProjectService;
import rs.teslaris.project.util.FundingPartFactory;

@Service
@RequiredArgsConstructor
public class ProjectDocumentServiceImpl extends JPAServiceImpl<ProjectDocument>
    implements ProjectDocumentService {

    private final ProjectDocumentRepository projectDocumentRepository;

    private final DocumentRepository documentRepository;

    private final FundingPartRepository fundingPartRepository;

    private final FundingPartFactory fundingPartFactory;

    private final MultilingualContentService multilingualContentService;

    private final ProjectService projectService;

    private final DocumentPublicationService documentService;

    private final IndexBulkUpdateService indexBulkUpdateService;

    private final DocumentPublicationIndexRepository documentPublicationIndexRepository;

    @Override
    protected JpaRepository<ProjectDocument, Integer> getEntityRepository() {
        return projectDocumentRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProjectDocumentDTO> readProjectDocuments(Integer projectId) {
        var projectDocuments = projectDocumentRepository.findAllByProjectId(projectId).stream()
            .map(ProjectDocumentConverter::toDTO)
            .toList();

        setDisplayFieldsFromIndex(projectDocuments);

        return projectDocuments;
    }

    private void setDisplayFieldsFromIndex(List<ProjectDocumentDTO> projectDocuments) {
        var documentIds = projectDocuments.stream()
            .map(ProjectDocumentDTO::getDocumentId)
            .filter(Objects::nonNull)
            .distinct()
            .toList();

        if (documentIds.isEmpty()) {
            return;
        }

        var indexes = documentPublicationIndexRepository
            .findDocumentPublicationIndexByDatabaseIdIn(documentIds,
                PageRequest.of(0, documentIds.size()))
            .getContent().stream()
            .collect(Collectors.toMap(DocumentPublicationIndex::getDatabaseId, index -> index,
                (first, second) -> first));

        projectDocuments.forEach(projectDocument -> {
            var index = indexes.get(projectDocument.getDocumentId());
            if (Objects.nonNull(index)) {
                projectDocument.setDocumentTitleSr(index.getTitleSr());
                projectDocument.setDocumentTitleOther(index.getTitleOther());
                projectDocument.setDocumentType(index.getType());
            }
        });
    }

    @Override
    @Transactional
    public ProjectDocument createProjectDocument(ProjectDocumentDTO projectDocumentDTO) {
        var newProjectDocument = new ProjectDocument();

        setCommonFields(newProjectDocument, projectDocumentDTO);

        var savedProjectDocument = save(newProjectDocument);

        buildFundingParts(savedProjectDocument, projectDocumentDTO);
        markProjectChanged(savedProjectDocument.getProject());
        markDocumentChanged(savedProjectDocument.getDocument());

        if (Objects.nonNull(savedProjectDocument.getDocument())) {
            indexBulkUpdateService.setIdFieldForRecord("document_publication", "databaseId",
                savedProjectDocument.getDocument().getId(), "project_id",
                savedProjectDocument.getProject().getId());
        }

        return savedProjectDocument;
    }

    @Override
    @Transactional
    public void deleteProjectDocument(Integer projectDocumentId) {
        var projectDocument = findOne(projectDocumentId);

        var document = projectDocument.getDocument();

        delete(projectDocumentId);
        markProjectChanged(projectDocument.getProject());
        markDocumentChanged(document);

        if (Objects.nonNull(document)) {
            indexBulkUpdateService.setIdFieldForRecord("document_publication", "databaseId",
                document.getId(), "project_id", null);
        }
    }

    // The project owns its document links in the common export. A ProjectDocument is a
    // separate entity, so this makes the daily export take the project (and its fundings) again.
    private void markProjectChanged(Project project) {
        if (Objects.isNull(project)) {
            return;
        }

        project.setLastModification(new Date());
        projectService.save(project);
    }

    private void markDocumentChanged(Document document) {
        if (Objects.isNull(document)) {
            return;
        }

        document.setLastModification(new Date());
        documentRepository.save(document);
    }

    private void setCommonFields(ProjectDocument projectDocument, ProjectDocumentDTO dto) {
        if (Objects.isNull(dto.getDocumentId()) &&
            (Objects.isNull(dto.getTextualDescription()) ||
                dto.getTextualDescription().isEmpty())) {
            throw new MissingDataException(
                "Either a document or a textual description has to be provided.");
        }

        projectDocument.setTextualDescription(
            multilingualContentService.getMultilingualContent(dto.getTextualDescription()));

        projectDocument.setRelationType(dto.getRelationType());

        if (Objects.nonNull(dto.getProjectId())) {
            projectDocument.setProject(projectService.findOne(dto.getProjectId()));
        } else {
            projectDocument.setProject(null);
        }

        if (Objects.nonNull(dto.getDocumentId())) {
            projectDocument.setDocument(documentService.findOne(dto.getDocumentId()));
        } else {
            projectDocument.setDocument(null);
        }
    }

    private void buildFundingParts(ProjectDocument projectDocument,
                                   ProjectDocumentDTO dto) {
        if (Objects.isNull(projectDocument.getFundingParts())) {
            projectDocument.setFundingParts(new HashSet<>());
        }

        dto.getFundingParts().forEach(partDTO -> {
            var part = buildFundingPart(partDTO, projectDocument);
            projectDocument.getFundingParts().add(fundingPartRepository.save(part));
        });
    }

    private FundingPart buildFundingPart(FundingPartDTO dto, ProjectDocument parent) {
        var part = fundingPartFactory.buildNestedFundingPart(dto);
        part.setProjectDocument(parent);

        return part;
    }


}
