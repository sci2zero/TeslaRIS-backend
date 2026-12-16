package rs.teslaris.researchinfrastructure.service.interfaces;

import java.util.List;
import org.springframework.stereotype.Service;
import rs.teslaris.core.applicationevent.ResearchInfrastructureReindexingEvent;
import rs.teslaris.core.indexmodel.EntityType;

@Service
public interface ResearchInfrastructureReindexService {

    void reindexDatabase(List<EntityType> indexesToRepopulate);

    void handleResearchInfrastructureReindexingEvent(ResearchInfrastructureReindexingEvent event);
}
