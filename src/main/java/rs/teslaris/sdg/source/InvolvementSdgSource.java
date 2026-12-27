package rs.teslaris.sdg.source;

import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.model.commontypes.SdgClassificationTarget;
import rs.teslaris.core.model.person.Involvement;
import rs.teslaris.core.sdg.AbstractSdgClassifiableSource;
import rs.teslaris.core.sdg.SdgClassificationText;
import rs.teslaris.core.sdg.SdgTextBuilders;
import rs.teslaris.sdg.repository.SdgInvolvementRepository;

@Component
@RequiredArgsConstructor
public class InvolvementSdgSource extends AbstractSdgClassifiableSource<Involvement> {

    private final SdgInvolvementRepository repository;


    @Override
    public SdgClassificationTarget target() {
        return SdgClassificationTarget.INVOLVEMENT;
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
    protected List<Involvement> findAllByIds(Collection<Integer> ids) {
        return repository.findAllById(ids);
    }

    @Override
    protected SdgClassificationText buildText(Involvement entity) {
        return SdgTextBuilders.forInvolvement(entity);
    }

    @Override
    protected void persist(Involvement entity) {
        repository.save(entity);
    }

    @Override
    protected void reindex(Collection<Involvement> entities) {
    }
}
