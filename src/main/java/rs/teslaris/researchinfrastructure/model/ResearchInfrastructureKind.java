package rs.teslaris.researchinfrastructure.model;

import static rs.teslaris.researchinfrastructure.model.ResearchInfrastructureOperationalStatus.AVAILABLE;
import static rs.teslaris.researchinfrastructure.model.ResearchInfrastructureOperationalStatus.DISCONTINUED;
import static rs.teslaris.researchinfrastructure.model.ResearchInfrastructureOperationalStatus.OPERATIONAL;
import static rs.teslaris.researchinfrastructure.model.ResearchInfrastructureOperationalStatus.OUT_OF_SERVICE;
import static rs.teslaris.researchinfrastructure.model.ResearchInfrastructureOperationalStatus.TEMPORARILY_UNAVAILABLE;
import static rs.teslaris.researchinfrastructure.model.ResearchInfrastructureOperationalStatus.UNDER_MAINTENANCE;

import java.util.Set;

public enum ResearchInfrastructureKind {
    EQUIPMENT,
    FACILITY,
    SERVICE;

    public Set<ResearchInfrastructureOperationalStatus> allowedOperationalStatuses() {
        if (this == SERVICE) {
            return Set.of(AVAILABLE, TEMPORARILY_UNAVAILABLE, DISCONTINUED);
        }

        return Set.of(OPERATIONAL, UNDER_MAINTENANCE, TEMPORARILY_UNAVAILABLE, OUT_OF_SERVICE,
            DISCONTINUED);
    }
}
