package rs.teslaris.project.sdg;

import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.project.model.funding.FundingApplication;

@Repository
public interface SdgFundingApplicationRepository
    extends JpaRepository<FundingApplication, Integer> {

    String CLASSIFIABLE =
        "EXISTS (SELECT t.id FROM f.description t " +
            "WHERE LENGTH(TRIM(t.content)) > 0)";

    @Query("SELECT f.id FROM FundingApplication f " +
        "WHERE f.id > :afterId AND f.sdgs IS NULL AND " + CLASSIFIABLE +
        " ORDER BY f.id")
    List<Integer> findIdsWithoutSdgs(Integer afterId, Pageable pageable);

    @Query("SELECT f.id FROM FundingApplication f " +
        "WHERE f.id IN :ids AND f.sdgs IS NULL AND " + CLASSIFIABLE +
        " ORDER BY f.id")
    List<Integer> findIdsWithoutSdgsIn(Collection<Integer> ids);

    @Query("SELECT f.id FROM FundingApplication f " +
        "WHERE f.id > :afterId AND " + CLASSIFIABLE +
        " ORDER BY f.id")
    List<Integer> findClassifiableIds(Integer afterId, Pageable pageable);
}
