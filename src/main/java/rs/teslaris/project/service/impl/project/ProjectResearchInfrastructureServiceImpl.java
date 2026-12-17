package rs.teslaris.project.service.impl.project;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.dto.project.ProjectResearchInfrastructureDTO;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.service.impl.JPAServiceImpl;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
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
    }
}
