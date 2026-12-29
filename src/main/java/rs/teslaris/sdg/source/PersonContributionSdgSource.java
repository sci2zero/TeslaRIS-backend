package rs.teslaris.sdg.source;

import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.model.commontypes.SdgClassificationTarget;
import rs.teslaris.core.model.document.PersonContribution;
import rs.teslaris.core.sdg.AbstractSdgClassifiableSource;
import rs.teslaris.core.sdg.SdgClassificationText;
import rs.teslaris.core.sdg.SdgTextBuilders;
import rs.teslaris.sdg.repository.SdgPersonContributionRepository;

@Component
@RequiredArgsConstructor
public class PersonContributionSdgSource extends AbstractSdgClassifiableSource<PersonContribution> {

    private final SdgPersonContributionRepository repository;


    @Override
    public SdgClassificationTarget target() {
        return SdgClassificationTarget.PERSON_CONTRIBUTION;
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

    @Transactional(readOnly = true)
    public List<Integer> findDocumentContributionIdsWithoutGoals(Integer documentId) {
        return repository.findDocumentContributionIdsWithoutSdgs(documentId);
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
    protected List<PersonContribution> findAllByIds(Collection<Integer> ids) {
        return repository.findAllById(ids);
    }

    @Override
    protected SdgClassificationText buildText(PersonContribution entity) {
        return SdgTextBuilders.forPersonContribution(entity);
    }

    @Override
    protected void persist(PersonContribution entity) {
        repository.save(entity);
    }

    @Override
    protected void reindex(Collection<PersonContribution> entities) {
    }
}
