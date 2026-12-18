package rs.teslaris.project.service.impl.project;

import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.document.DocumentFileConverter;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.dto.project.ProjectResearchInfrastructureDTO;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.document.DocumentFile;
import rs.teslaris.core.service.impl.JPAServiceImpl;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.document.DocumentFileService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.project.ProjectResearchInfrastructureService;
import rs.teslaris.core.util.exceptionhandling.exception.DateRangeException;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.project.converter.project.ProjectResearchInfrastructureConverter;
import rs.teslaris.project.model.project.ProjectResearchInfrastructure;
import rs.teslaris.project.repository.project.ProjectResearchInfrastructureRepository;
import rs.teslaris.project.service.interfaces.project.ProjectService;

@Service
@RequiredArgsConstructor
@Transactional
@Traceable
public class ProjectResearchInfrastructureServiceImpl
    extends JPAServiceImpl<ProjectResearchInfrastructure>
    implements ProjectResearchInfrastructureService {

    private final ProjectResearchInfrastructureRepository projectResearchInfrastructureRepository;

    private final ProjectService projectService;

    private final MultilingualContentService multilingualContentService;

    private final DocumentFileService documentFileService;

    private final OrganisationUnitService organisationUnitService;


    @Override
    protected JpaRepository<ProjectResearchInfrastructure, Integer> getEntityRepository() {
        return projectResearchInfrastructureRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProjectResearchInfrastructureDTO> readLinksForResearchInfrastructure(
        Integer researchInfrastructureId) {
        return projectResearchInfrastructureRepository
            .findAllByResearchInfrastructureId(researchInfrastructureId).stream()
            .map(ProjectResearchInfrastructureConverter::toDTO)
            .toList();
    }

    @Override
    public ProjectResearchInfrastructureDTO addLink(Integer researchInfrastructureId,
                                                    ProjectResearchInfrastructureDTO dto) {
        var link = new ProjectResearchInfrastructure();
        link.setResearchInfrastructureId(researchInfrastructureId);
        link.setApproveStatus(ApproveStatus.APPROVED);
        setCommonFields(link, dto);

        return ProjectResearchInfrastructureConverter.toDTO(save(link));
    }

    @Override
    public void updateLink(Integer researchInfrastructureId, Integer linkId,
                           ProjectResearchInfrastructureDTO dto) {
        var link = findOwnLink(researchInfrastructureId, linkId);
        link.getRelationDescription().clear();
        setCommonFields(link, dto);

        save(link);
    }

    @Override
    public void deleteLink(Integer researchInfrastructureId, Integer linkId) {
        findOwnLink(researchInfrastructureId, linkId);
        delete(linkId);
    }

    @Override
    public DocumentFileResponseDTO addProof(Integer researchInfrastructureId, Integer linkId,
                                            DocumentFileDTO proof) {
        var link = findOwnLink(researchInfrastructureId, linkId);
        var documentFile = documentFileService.saveNewDocument(proof, false);
        link.getProofs().add(documentFile);
        save(link);

        return DocumentFileConverter.toDTO(documentFile);
    }

    @Override
    public DocumentFileResponseDTO updateProof(Integer researchInfrastructureId, Integer linkId,
                                               DocumentFileDTO proof) {
        findProof(findOwnLink(researchInfrastructureId, linkId), proof.getId());
        return documentFileService.editDocumentFile(proof, false);
    }

    @Override
    public void deleteProof(Integer researchInfrastructureId, Integer linkId, Integer proofId) {
        var link = findOwnLink(researchInfrastructureId, linkId);
        var documentFile = findProof(link, proofId);
        link.getProofs().remove(documentFile);
        save(link);

        documentFileService.deleteDocumentFile(documentFile.getServerFilename());
    }

    private DocumentFile findProof(ProjectResearchInfrastructure link, Integer proofId) {
        return link.getProofs().stream()
            .filter(proof -> proof.getId().equals(proofId))
            .findFirst()
            .orElseThrow(() -> new NotFoundException(
                "Research infrastructure project link proof does not exist."));
    }

    private ProjectResearchInfrastructure findOwnLink(Integer researchInfrastructureId,
                                                      Integer linkId) {
        var link = findOne(linkId);
        if (!link.getResearchInfrastructureId().equals(researchInfrastructureId)) {
            throw new NotFoundException("Research infrastructure project link does not exist.");
        }

        return link;
    }

    private void setCommonFields(ProjectResearchInfrastructure link,
                                 ProjectResearchInfrastructureDTO dto) {
        var dateFrom = FlexibleDateConverter.fromDTO(dto.getDateFrom());
        var dateTo = FlexibleDateConverter.fromDTO(dto.getDateTo());
        if (FlexibleDate.isBefore(dateTo, dateFrom)) {
            throw new DateRangeException("projectResearchInfrastructureEndBeforeStartMessage");
        }

        link.setProject(projectService.findOne(dto.getProjectId()));
        link.setRelationType(dto.getRelationType());
        link.setDateFrom(dateFrom);
        link.setDateTo(dateTo);
        link.setRelationDescription(
            multilingualContentService.getMultilingualContent(dto.getRelationDescription()));

        link.setProvidedBy(null);
        if (Objects.nonNull(dto.getProvidedById())) {
            link.setProvidedBy(organisationUnitService.findOne(dto.getProvidedById()));
        }
    }
}
