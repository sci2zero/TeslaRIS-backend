package rs.teslaris.project.service.impl.project;

import jakarta.validation.ValidationException;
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
import rs.teslaris.core.dto.funding.FundingPartDTO;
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
import rs.teslaris.project.converter.funding.FundingPartConverter;
import rs.teslaris.project.converter.project.ProjectResearchInfrastructureConverter;
import rs.teslaris.project.model.funding.FundingPart;
import rs.teslaris.project.model.project.ProjectResearchInfrastructure;
import rs.teslaris.project.repository.funding.FundingPartRepository;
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

    private final FundingPartRepository fundingPartRepository;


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
        var savedLink = save(link);
        linkFundingParts(savedLink, dto.getFundingPartIds());

        return ProjectResearchInfrastructureConverter.toDTO(savedLink);
    }

    @Override
    public void updateLink(Integer researchInfrastructureId, Integer linkId,
                           ProjectResearchInfrastructureDTO dto) {
        var link = findOwnLink(researchInfrastructureId, linkId);
        link.getRelationDescription().clear();
        setCommonFields(link, dto);
        linkFundingParts(link, dto.getFundingPartIds());

        save(link);
    }

    @Override
    public void deleteLink(Integer researchInfrastructureId, Integer linkId) {
        var link = findOwnLink(researchInfrastructureId, linkId);
        linkFundingParts(link, List.of());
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

    @Override
    @Transactional(readOnly = true)
    public List<FundingPartDTO> readAvailableFundingParts(Integer projectId, Integer linkId) {
        return fundingPartRepository.findAvailableForProjectResearchInfrastructure(projectId,
                linkId).stream()
            .map(FundingPartConverter::toDTO)
            .toList();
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

    private void linkFundingParts(ProjectResearchInfrastructure link,
                                  List<Integer> fundingPartIds) {
        var requestedParts = Objects.requireNonNullElse(fundingPartIds, List.<Integer>of())
            .stream()
            .distinct()
            .map(fundingPartId -> fundingPartRepository.findById(fundingPartId)
                .orElseThrow(() -> new NotFoundException("Funding part does not exist.")))
            .toList();
        requestedParts.forEach(fundingPart -> validateAllocation(link, fundingPart));

        var requestedIds = requestedParts.stream().map(FundingPart::getId).toList();
        link.getFundingParts().stream()
            .filter(fundingPart -> !requestedIds.contains(fundingPart.getId()))
            .toList()
            .forEach(fundingPart -> {
                fundingPart.setProjectResearchInfrastructure(null);
                fundingPartRepository.save(fundingPart);
                link.getFundingParts().remove(fundingPart);
            });

        requestedParts.forEach(fundingPart -> {
            fundingPart.setProjectResearchInfrastructure(link);
            fundingPartRepository.save(fundingPart);
            link.getFundingParts().add(fundingPart);
        });
    }

    private void validateAllocation(ProjectResearchInfrastructure link, FundingPart fundingPart) {
        var funding = fundingPart.getFunding();
        if (Objects.isNull(funding) || Objects.isNull(funding.getProject()) ||
            !funding.getProject().getId().equals(link.getProject().getId())) {
            throw new ValidationException("fundingPartNotFromProjectMessage");
        }

        var allocatedLink = fundingPart.getProjectResearchInfrastructure();
        if (Objects.nonNull(fundingPart.getProjectEvent()) ||
            Objects.nonNull(fundingPart.getFundingApplication()) ||
            Objects.nonNull(fundingPart.getProjectDocument()) ||
            Objects.nonNull(fundingPart.getPersonContribution()) ||
            Objects.nonNull(fundingPart.getOrganisationUnitContribution()) ||
            (Objects.nonNull(allocatedLink) && !allocatedLink.getId().equals(link.getId()))) {
            throw new ValidationException("fundingPartAlreadyAllocatedMessage");
        }
    }
}
