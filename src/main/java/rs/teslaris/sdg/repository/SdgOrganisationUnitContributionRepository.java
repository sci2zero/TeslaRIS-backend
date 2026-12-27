package rs.teslaris.sdg.repository;

import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.core.model.document.OrganisationUnitContribution;

@Repository
public interface SdgOrganisationUnitContributionRepository
    extends JpaRepository<OrganisationUnitContribution, Integer> {

    String CLASSIFIABLE =
        "EXISTS (SELECT t.id FROM c.contributionDescription t " +
            "WHERE LENGTH(TRIM(t.content)) > 0)";

    @Query("SELECT c.id FROM OrganisationUnitContribution c " +
        "WHERE c.id > :afterId AND c.sdgs IS NULL AND " + CLASSIFIABLE +
        " ORDER BY c.id")
    List<Integer> findIdsWithoutSdgs(Integer afterId, Pageable pageable);

    @Query("SELECT c.id FROM OrganisationUnitContribution c " +
        "WHERE c.id IN :ids AND c.sdgs IS NULL AND " + CLASSIFIABLE +
        " ORDER BY c.id")
    List<Integer> findIdsWithoutSdgsIn(Collection<Integer> ids);

    @Query("SELECT c.id FROM OrganisationUnitContribution c " +
        "WHERE c.id > :afterId AND " + CLASSIFIABLE +
        " ORDER BY c.id")
    List<Integer> findClassifiableIds(Integer afterId, Pageable pageable);
}
