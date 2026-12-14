package rs.teslaris.researchinfrastructure.service.interfaces;

import java.util.List;
import org.springframework.stereotype.Service;
import rs.teslaris.core.service.interfaces.JPAService;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureOperationalPeriodDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureOperationalPeriod;

@Service
public interface ResearchInfrastructureOperationalPeriodService
    extends JPAService<ResearchInfrastructureOperationalPeriod> {

    List<ResearchInfrastructureOperationalPeriodDTO> readOperationalPeriods(
        Integer researchInfrastructureId);

    ResearchInfrastructureOperationalPeriodDTO addOperationalPeriod(
        Integer researchInfrastructureId, ResearchInfrastructureOperationalPeriodDTO dto);

    void updateOperationalPeriod(Integer researchInfrastructureId, Integer periodId,
                                 ResearchInfrastructureOperationalPeriodDTO dto);

    void deleteOperationalPeriod(Integer researchInfrastructureId, Integer periodId);
}
