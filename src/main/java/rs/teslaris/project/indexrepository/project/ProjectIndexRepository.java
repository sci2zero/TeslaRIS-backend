package rs.teslaris.project.indexrepository.project;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.elasticsearch.annotations.Query;
import org.springframework.data.elasticsearch.repository.ElasticsearchRepository;
import org.springframework.stereotype.Repository;
import rs.teslaris.project.indexmodel.project.ProjectIndex;

@Repository
public interface ProjectIndexRepository extends ElasticsearchRepository<ProjectIndex, String> {

    Optional<ProjectIndex> findProjectIndexByDatabaseId(Integer databaseId);

    long countByIsPubliclyVisibleTrue();

    @Query("""
        { "term": { "organisation_unit_ids": "?0" } }
        """)
    Page<ProjectIndex> findByOrganisationUnitId(Integer organisationUnitId, Pageable pageable);

    @Query("""
        { "term": { "person_ids": "?0" } }
        """)
    Page<ProjectIndex> findByPersonId(Integer personId, Pageable pageable);
}
