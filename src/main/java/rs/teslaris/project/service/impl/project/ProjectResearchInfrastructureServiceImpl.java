package rs.teslaris.project.service.impl.project;

import jakarta.validation.ValidationException;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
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
import rs.teslaris.core.dto.researchinfrastructure.ResearchInfrastructureSummaryDTO;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.document.DocumentFile;
import rs.teslaris.core.service.impl.JPAServiceImpl;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.document.DocumentFileService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.project.ProjectResearchInfrastructureService;
import rs.teslaris.core.service.interfaces.researchinfrastructure.ResearchInfrastructureLookupService;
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

    private final ResearchInfrastructureLookupService researchInfrastructureLookupService;


    @Override
    protected JpaRepository<ProjectResearchInfrastructure, Integer> getEntityRepository() {
        return projectResearchInfrastructureRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProjectResearchInfrastructureDTO> readLinksForResearchInfrastructure(
        Integer researchInfrastructureId) {
        return withResearchInfrastructureSummaries(projectResearchInfrastructureRepository
            .findAllByResearchInfrastructureId(researchInfrastructureId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProjectResearchInfrastructureDTO> readLinksForProject(Integer projectId) {
        return withResearchInfrastructureSummaries(
            projectResearchInfrastructureRepository.findAllByProjectId(projectId));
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
        applyUpdate(findOwnLink(researchInfrastructureId, linkId), dto);
    }

    @Override
    public void deleteLink(Integer researchInfrastructureId, Integer linkId) {
        removeLink(findOwnLink(researchInfrastructureId, linkId));
    }

    @Override
    public ProjectResearchInfrastructureDTO addLinkForProject(
        Integer projectId, ProjectResearchInfrastructureDTO dto) {
        dto.setProjectId(projectId);
        return addLink(requireResearchInfrastructure(dto), dto);
    }

    @Override
    public void updateLinkForProject(Integer projectId, Integer linkId,
                                     ProjectResearchInfrastructureDTO dto) {
        var link = findOwnLinkForProject(projectId, linkId);
        dto.setProjectId(projectId);
        link.setResearchInfrastructureId(requireResearchInfrastructure(dto));
        applyUpdate(link, dto);
    }

    @Override
    public void deleteLinkForProject(Integer projectId, Integer linkId) {
        removeLink(findOwnLinkForProject(projectId, linkId));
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

    private ProjectResearchInfrastructure findOwnLinkForProject(Integer projectId,
                                                                Integer linkId) {
        var link = findOne(linkId);
        if (!link.getProject().getId().equals(projectId)) {
            throw new NotFoundException("Project research infrastructure link does not exist.");
        }

        return link;
    }

    private Integer requireResearchInfrastructure(ProjectResearchInfrastructureDTO dto) {
        var researchInfrastructureId = dto.getResearchInfrastructureId();
        if (Objects.isNull(researchInfrastructureId)) {
            throw new ValidationException("researchInfrastructureRequiredMessage");
        }

        if (!researchInfrastructureLookupService.exists(researchInfrastructureId)) {
            throw new NotFoundException("Research infrastructure does not exist.");
        }

        return researchInfrastructureId;
    }

    private void applyUpdate(ProjectResearchInfrastructure link,
                             ProjectResearchInfrastructureDTO dto) {
        link.getRelationDescription().clear();
        setCommonFields(link, dto);
        linkFundingParts(link, dto.getFundingPartIds());

        save(link);
    }

    private void removeLink(ProjectResearchInfrastructure link) {
        linkFundingParts(link, List.of());
        delete(link.getId());
    }

    private List<ProjectResearchInfrastructureDTO> withResearchInfrastructureSummaries(
        List<ProjectResearchInfrastructure> links) {
        var dtos = links.stream().map(ProjectResearchInfrastructureConverter::toDTO).toList();
        var summaries = researchInfrastructureLookupService.findSummaries(
                dtos.stream().map(ProjectResearchInfrastructureDTO::getResearchInfrastructureId)
                    .distinct().toList()).stream()
            .collect(Collectors.toMap(ResearchInfrastructureSummaryDTO::id, Function.identity()));

        dtos.forEach(dto -> {
            var summary = summaries.get(dto.getResearchInfrastructureId());
            if (Objects.nonNull(summary)) {
                dto.setResearchInfrastructureName(summary.name());
                dto.setResearchInfrastructureKind(summary.kind());
            }
        });

        return dtos;
    }

    private void setCommonFields(ProjectResearchInfrastructure link,
                                 ProjectResearchInfrastructureDTO dto) {
        var dateFrom = FlexibleDateConverter.fromDTO(dto.getDateFrom());
        var dateTo = FlexibleDateConverter.fromDTO(dto.getDateTo());
        if (!FlexibleDate.isRangeOrdered(dateFrom, dateTo)) {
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
