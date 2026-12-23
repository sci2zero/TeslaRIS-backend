package rs.teslaris.researchinfrastructure.service.impl;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.converter.commontypes.MultilingualContentConverter;
import rs.teslaris.core.dto.researchinfrastructure.ResearchInfrastructureSummaryDTO;
import rs.teslaris.core.service.interfaces.researchinfrastructure.ResearchInfrastructureLookupService;
import rs.teslaris.researchinfrastructure.repository.ResearchInfrastructureRepository;

@Service
@RequiredArgsConstructor
public class ResearchInfrastructureLookupServiceImpl
    implements ResearchInfrastructureLookupService {

    private final ResearchInfrastructureRepository researchInfrastructureRepository;


    @Override
    @Transactional(readOnly = true)
    public boolean exists(Integer researchInfrastructureId) {
        return Objects.nonNull(researchInfrastructureId) &&
            researchInfrastructureRepository.existsById(researchInfrastructureId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ResearchInfrastructureSummaryDTO> findSummaries(
        Collection<Integer> researchInfrastructureIds) {
        if (researchInfrastructureIds.isEmpty()) {
            return List.of();
        }

        return researchInfrastructureRepository.findAllById(researchInfrastructureIds).stream()
            .map(researchInfrastructure -> new ResearchInfrastructureSummaryDTO(
                researchInfrastructure.getId(),
                MultilingualContentConverter.getMultilingualContentDTO(
                    researchInfrastructure.getName()),
                Objects.nonNull(researchInfrastructure.getKind()) ?
                    researchInfrastructure.getKind().name() : null))
            .toList();
    }
}
