package rs.teslaris.project.sdg;

import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.model.commontypes.SdgClassificationTarget;
import rs.teslaris.core.sdg.AbstractSdgClassifiableSource;
import rs.teslaris.core.sdg.SdgClassificationText;
import rs.teslaris.core.util.sdg.SdgGoalScoreUtil;
import rs.teslaris.project.indexrepository.funding.FundingApplicationIndexRepository;
import rs.teslaris.project.model.funding.FundingApplication;

@Component
@RequiredArgsConstructor
public class FundingApplicationSdgSource extends AbstractSdgClassifiableSource<FundingApplication> {

    private final SdgFundingApplicationRepository repository;

    private final FundingApplicationIndexRepository indexRepository;


    @Override
    public SdgClassificationTarget target() {
        return SdgClassificationTarget.FUNDING_APPLICATION;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Integer> findIdsWithoutGoals(Integer afterId, int limit) {
        return repository.findIdsWithoutSdgs(afterId, PageRequest.of(0, limit));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Integer> findAllIds(Integer afterId, int limit) {
        return repository.findClassifiableIds(afterId, PageRequest.of(0, limit));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Integer> findIdsWithoutGoalsAmong(Collection<Integer> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }

        return repository.findIdsWithoutSdgsIn(ids);
    }

    @Override
    protected List<FundingApplication> findAllByIds(Collection<Integer> ids) {
        return repository.findAllById(ids);
    }

    @Override
    protected SdgClassificationText buildText(FundingApplication entity) {
        return ProjectSdgTextBuilders.forFundingApplication(entity);
    }

    @Override
    protected void persist(FundingApplication entity) {
        repository.save(entity);
    }

    @Override
    protected void reindex(Collection<FundingApplication> entities) {
        entities.forEach(fundingApplication -> indexRepository
            .findFundingApplicationIndexByDatabaseId(fundingApplication.getId())
            .ifPresent(index -> {
                index.setSdgs(SdgGoalScoreUtil.goalNames(fundingApplication.getSdgs()));
                indexRepository.save(index);
            }));
    }
}
