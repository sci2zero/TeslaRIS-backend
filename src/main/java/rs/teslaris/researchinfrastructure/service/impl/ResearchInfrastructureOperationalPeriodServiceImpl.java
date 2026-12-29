package rs.teslaris.researchinfrastructure.service.impl;

import jakarta.validation.ValidationException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.service.impl.JPAServiceImpl;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.util.exceptionhandling.exception.DateRangeException;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.researchinfrastructure.converter.ResearchInfrastructureOperationalPeriodConverter;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureOperationalPeriodDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructure;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureOperationalPeriod;
import rs.teslaris.researchinfrastructure.repository.ResearchInfrastructureOperationalPeriodRepository;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureOperationalPeriodService;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureService;

@Service
@RequiredArgsConstructor
@Transactional
@Traceable
public class ResearchInfrastructureOperationalPeriodServiceImpl
    extends JPAServiceImpl<ResearchInfrastructureOperationalPeriod>
    implements ResearchInfrastructureOperationalPeriodService {

    private final ResearchInfrastructureOperationalPeriodRepository
        researchInfrastructureOperationalPeriodRepository;

    private final ResearchInfrastructureService researchInfrastructureService;

    private final MultilingualContentService multilingualContentService;


    @Override
    protected JpaRepository<ResearchInfrastructureOperationalPeriod, Integer> getEntityRepository() {
        return researchInfrastructureOperationalPeriodRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ResearchInfrastructureOperationalPeriodDTO> readOperationalPeriods(
        Integer researchInfrastructureId) {
        return researchInfrastructureOperationalPeriodRepository.findAllByResearchInfrastructureId(
                researchInfrastructureId).stream()
            .map(ResearchInfrastructureOperationalPeriodConverter::toDTO)
            .toList();
    }

    @Override
    public ResearchInfrastructureOperationalPeriodDTO addOperationalPeriod(
        Integer researchInfrastructureId, ResearchInfrastructureOperationalPeriodDTO dto) {
        var researchInfrastructure = researchInfrastructureService.findOne(
            researchInfrastructureId);

        var period = new ResearchInfrastructureOperationalPeriod();
        period.setResearchInfrastructure(researchInfrastructure);
        setCommonFields(period, researchInfrastructure, dto);

        return ResearchInfrastructureOperationalPeriodConverter.toDTO(save(period));
    }

    @Override
    public void updateOperationalPeriod(Integer researchInfrastructureId, Integer periodId,
                                        ResearchInfrastructureOperationalPeriodDTO dto) {
        var period = findOwnPeriod(researchInfrastructureId, periodId);
        period.getDescription().clear();
        setCommonFields(period, period.getResearchInfrastructure(), dto);

        save(period);
    }

    @Override
    public void deleteOperationalPeriod(Integer researchInfrastructureId, Integer periodId) {
        findOwnPeriod(researchInfrastructureId, periodId);
        delete(periodId);
    }

    private ResearchInfrastructureOperationalPeriod findOwnPeriod(
        Integer researchInfrastructureId, Integer periodId) {
        var period = findOne(periodId);
        if (!period.getResearchInfrastructure().getId().equals(researchInfrastructureId)) {
            throw new NotFoundException("Operational period does not exist.");
        }

        return period;
    }

    private void setCommonFields(ResearchInfrastructureOperationalPeriod period,
                                 ResearchInfrastructure researchInfrastructure,
                                 ResearchInfrastructureOperationalPeriodDTO dto) {
        if (!researchInfrastructure.getKind().allowedOperationalStatuses()
            .contains(dto.getStatus())) {
            throw new ValidationException(
                "researchInfrastructureOperationalStatusNotAllowedMessage");
        }

        var dateFrom = FlexibleDateConverter.fromDTO(dto.getDateFrom());
        var dateTo = FlexibleDateConverter.fromDTO(dto.getDateTo());
        if (!FlexibleDate.isRangeOrdered(dateFrom, dateTo)) {
            throw new DateRangeException(
                "researchInfrastructureOperationalPeriodEndBeforeStartMessage");
        }

        period.setStatus(dto.getStatus());
        period.setDateFrom(dateFrom);
        period.setDateTo(dateTo);
        period.setDescription(
            multilingualContentService.getMultilingualContent(dto.getDescription()));
    }
}
