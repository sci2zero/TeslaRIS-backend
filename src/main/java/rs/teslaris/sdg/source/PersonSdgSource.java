package rs.teslaris.sdg.source;

import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.indexrepository.PersonIndexRepository;
import rs.teslaris.core.model.commontypes.SdgClassificationTarget;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.sdg.AbstractSdgClassifiableSource;
import rs.teslaris.core.sdg.SdgClassificationText;
import rs.teslaris.core.sdg.SdgTextBuilders;
import rs.teslaris.core.util.sdg.SdgGoalScoreUtil;
import rs.teslaris.sdg.repository.SdgPersonRepository;

@Component
@RequiredArgsConstructor
public class PersonSdgSource extends AbstractSdgClassifiableSource<Person> {

    private final SdgPersonRepository repository;

    private final PersonIndexRepository personIndexRepository;


    @Override
    public SdgClassificationTarget target() {
        return SdgClassificationTarget.PERSON;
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
    protected List<Person> findAllByIds(Collection<Integer> ids) {
        return repository.findAllById(ids);
    }

    @Override
    protected SdgClassificationText buildText(Person entity) {
        return SdgTextBuilders.forPerson(entity);
    }

    @Override
    protected void persist(Person entity) {
        repository.save(entity);
    }

    @Override
    protected void reindex(Collection<Person> entities) {
        entities.forEach(person -> personIndexRepository.findByDatabaseId(person.getId())
            .ifPresent(index -> {
                index.setSdgs(SdgGoalScoreUtil.goalNames(person.getSdgs()));
                personIndexRepository.save(index);
            }));
    }
}
