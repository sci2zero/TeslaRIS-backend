package rs.teslaris.researchinfrastructure.indexrepository;

import java.util.Optional;
import org.springframework.data.elasticsearch.repository.ElasticsearchRepository;
import org.springframework.stereotype.Repository;
import rs.teslaris.researchinfrastructure.indexmodel.ResearchInfrastructureIndex;

@Repository
public interface ResearchInfrastructureIndexRepository
    extends ElasticsearchRepository<ResearchInfrastructureIndex, String> {

    Optional<ResearchInfrastructureIndex> findResearchInfrastructureIndexByDatabaseId(
        Integer databaseId);
}
