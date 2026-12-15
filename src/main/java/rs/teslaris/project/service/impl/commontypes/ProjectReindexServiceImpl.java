package rs.teslaris.project.service.impl.commontypes;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import rs.teslaris.core.applicationevent.ProjectEventReindexingEvent;
import rs.teslaris.core.indexmodel.EntityType;
import rs.teslaris.core.util.reindex.ReindexResumeSupport;
import rs.teslaris.project.indexmodel.funding.FundingApplicationIndex;
import rs.teslaris.project.indexmodel.funding.FundingCallIndex;
import rs.teslaris.project.indexmodel.funding.FundingIndex;
import rs.teslaris.project.indexmodel.funding.FundingProgramIndex;
import rs.teslaris.project.indexmodel.project.ProjectIndex;
import rs.teslaris.project.service.interfaces.commontypes.ProjectReindexService;
import rs.teslaris.project.service.interfaces.funding.FundingApplicationService;
import rs.teslaris.project.service.interfaces.funding.FundingCallService;
import rs.teslaris.project.service.interfaces.funding.FundingProgramService;
import rs.teslaris.project.service.interfaces.funding.FundingService;
import rs.teslaris.project.service.interfaces.project.ProjectService;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProjectReindexServiceImpl implements ProjectReindexService {

    private final FundingProgramService fundingProgramService;

    private final FundingCallService fundingCallService;

    private final FundingApplicationService fundingApplicationService;

    private final FundingService fundingService;

    private final ProjectService projectService;

    private final ReindexResumeSupport reindexResumeSupport;


    @Override
    public void reindexDatabase(List<EntityType> indexesToRepopulate, boolean resume) {
        List<CompletableFuture<Void>> futures = new ArrayList<>();

        if (indexesToRepopulate.contains(EntityType.FUNDING_PROGRAM)) {
            futures.add(fundingProgramService.reindexFundingPrograms(
                reindexResumeSupport.resolveState(resume, FundingProgramIndex.class,
                    FundingProgramIndex::getDatabaseId)));
        }

        if (indexesToRepopulate.contains(EntityType.FUNDING_CALL)) {
            futures.add(fundingCallService.reindexFundingCalls(
                reindexResumeSupport.resolveState(resume, FundingCallIndex.class,
                    FundingCallIndex::getDatabaseId)));
        }

        if (indexesToRepopulate.contains(EntityType.FUNDING_APPLICATION)) {
            futures.add(fundingApplicationService.reindexFundingApplications(
                reindexResumeSupport.resolveState(resume, FundingApplicationIndex.class,
                    "database_id", FundingApplicationIndex::getDatabaseId)));
        }

        if (indexesToRepopulate.contains(EntityType.FUNDING)) {
            futures.add(fundingService.reindexFunding(
                reindexResumeSupport.resolveState(resume, FundingIndex.class,
                    FundingIndex::getDatabaseId)));
        }

        if (indexesToRepopulate.contains(EntityType.PROJECT)) {
            futures.add(projectService.reindexProject(
                reindexResumeSupport.resolveState(resume, ProjectIndex.class,
                    ProjectIndex::getDatabaseId)));
        }

        try {
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
            futures.clear();
        } catch (CompletionException e) {
            log.error("Error during parallel reindexing of project entities. Reason: ", e);
            throw e;
        }
    }

    @EventListener
    public void handleProjectEventReindexingEvent(ProjectEventReindexingEvent event) {
        reindexDatabase(event.indexesToRepopulate(), event.resume());
    }
}
