package rs.teslaris.researchinfrastructure.converter;

import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.commontypes.MultilingualContentConverter;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureOperationalPeriodDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureOperationalPeriod;

public class ResearchInfrastructureOperationalPeriodConverter {

    public static ResearchInfrastructureOperationalPeriodDTO toDTO(
        ResearchInfrastructureOperationalPeriod period) {
        return new ResearchInfrastructureOperationalPeriodDTO(
            period.getId(),
            period.getStatus(),
            FlexibleDateConverter.toDTO(period.getDateFrom()),
            FlexibleDateConverter.toDTO(period.getDateTo()),
            MultilingualContentConverter.getMultilingualContentDTO(period.getDescription()));
    }
}
