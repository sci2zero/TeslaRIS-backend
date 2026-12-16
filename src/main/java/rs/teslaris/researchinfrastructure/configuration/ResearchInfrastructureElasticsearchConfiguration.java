package rs.teslaris.researchinfrastructure.configuration;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.elasticsearch.repository.config.EnableElasticsearchRepositories;

@Configuration
@EnableElasticsearchRepositories(
    basePackages = "rs.teslaris.researchinfrastructure.indexrepository")
public class ResearchInfrastructureElasticsearchConfiguration {
}
