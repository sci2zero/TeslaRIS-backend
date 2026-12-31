package rs.teslaris.project.revision;

import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import rs.teslaris.core.indexmodel.EntityType;
import rs.teslaris.core.revision.ClientVisibilityRefresher;
import rs.teslaris.core.revision.RepositoryClientVisibilityRefresher;
import rs.teslaris.core.service.interfaces.commontypes.SearchService;
import rs.teslaris.project.indexmodel.funding.FundingIndex;
import rs.teslaris.project.indexmodel.project.ProjectIndex;
import rs.teslaris.project.indexrepository.funding.FundingIndexRepository;
import rs.teslaris.project.indexrepository.project.ProjectIndexRepository;
import rs.teslaris.project.model.funding.Funding;
import rs.teslaris.project.model.project.Project;
import rs.teslaris.project.repository.funding.FundingRepository;
import rs.teslaris.project.repository.project.ProjectRepository;
import rs.teslaris.project.service.interfaces.funding.FundingService;
import rs.teslaris.project.service.interfaces.project.ProjectService;

@Configuration
public class ProjectClientVisibilityConfiguration {

    @Bean
    public ClientVisibilityRefresher projectClientVisibilityRefresher(
        SearchService<ProjectIndex> searchService, ProjectRepository projectRepository,
        ProjectIndexRepository projectIndexRepository, ProjectService projectService,
        PlatformTransactionManager transactionManager,
        ApplicationEventPublisher applicationEventPublisher) {
        return RepositoryClientVisibilityRefresher.<Project, ProjectIndex>builder()
            .indexName("project")
            .indexClass(ProjectIndex.class)
            .organisationUnitFields(List.of("organisation_unit_ids"))
            .searchService(searchService)
            .entityRepository(projectRepository)
            .indexRepository(projectIndexRepository)
            .indexLookup(projectIndexRepository::findProjectIndexByDatabaseId)
            .entityLookup(index -> projectRepository.findById(index.getDatabaseId()))
            .databaseIdExtractor(ProjectIndex::getDatabaseId)
            .scopeIndexer(projectService::indexProject)
            .entityTypeExtractor(project -> EntityType.PROJECT.name())
            .transactionOperations(new TransactionTemplate(transactionManager))
            .applicationEventPublisher(applicationEventPublisher)
            .build();
    }

    @Bean
    public ClientVisibilityRefresher fundingClientVisibilityRefresher(
        SearchService<FundingIndex> searchService, FundingRepository fundingRepository,
        FundingIndexRepository fundingIndexRepository, FundingService fundingService,
        PlatformTransactionManager transactionManager,
        ApplicationEventPublisher applicationEventPublisher) {
        return RepositoryClientVisibilityRefresher.<Funding, FundingIndex>builder()
            .indexName("funding")
            .indexClass(FundingIndex.class)
            .organisationUnitFields(List.of("organisation_unit_ids"))
            .searchService(searchService)
            .entityRepository(fundingRepository)
            .indexRepository(fundingIndexRepository)
            .indexLookup(fundingIndexRepository::findFundingIndexByDatabaseId)
            .entityLookup(index -> fundingRepository.findById(index.getDatabaseId()))
            .databaseIdExtractor(FundingIndex::getDatabaseId)
            .scopeIndexer(fundingService::indexFunding)
            .entityTypeExtractor(funding -> EntityType.FUNDING.name())
            .transactionOperations(new TransactionTemplate(transactionManager))
            .applicationEventPublisher(applicationEventPublisher)
            .build();
    }
}
