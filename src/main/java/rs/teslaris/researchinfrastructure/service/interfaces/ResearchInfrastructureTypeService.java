package rs.teslaris.researchinfrastructure.service.interfaces;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import rs.teslaris.core.service.interfaces.JPAService;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureTypeDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureTypeNodeDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureTypeResponseDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureType;

@Service
public interface ResearchInfrastructureTypeService extends JPAService<ResearchInfrastructureType> {

    Page<ResearchInfrastructureTypeResponseDTO> searchTypes(Pageable pageable,
                                                            String searchExpression,
                                                            String languageTag,
                                                            ResearchInfrastructureKind kind);

    ResearchInfrastructureTypeResponseDTO readType(Integer typeId);

    /**
     * Children of the given type, or the top-level types when parentId is null or 0; the kind
     * filter applies only to the top level, as children always share their parent's kind.
     */
    List<ResearchInfrastructureTypeNodeDTO> getChildTypes(Integer parentId,
                                                          ResearchInfrastructureKind kind);

    ResearchInfrastructureType createType(ResearchInfrastructureTypeDTO typeDTO);

    void updateType(Integer typeId, ResearchInfrastructureTypeDTO typeDTO);

    void deleteType(Integer typeId);
}
