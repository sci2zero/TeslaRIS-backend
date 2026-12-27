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
import rs.teslaris.project.indexrepository.project.ProjectIndexRepository;
import rs.teslaris.project.model.project.Project;

@Component
@RequiredArgsConstructor
public class ProjectSdgSource extends AbstractSdgClassifiableSource<Project> {

    private final SdgProjectRepository repository;

    private final ProjectIndexRepository indexRepository;


    @Override
    public SdgClassificationTarget target() {
        return SdgClassificationTarget.PROJECT;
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
    protected List<Project> findAllByIds(Collection<Integer> ids) {
        return repository.findAllById(ids);
    }

    @Override
    protected SdgClassificationText buildText(Project entity) {
        return ProjectSdgTextBuilders.forProject(entity);
    }

    @Override
    protected void persist(Project entity) {
        repository.save(entity);
    }

    @Override
    protected void reindex(Collection<Project> entities) {
        entities.forEach(project -> indexRepository.findProjectIndexByDatabaseId(project.getId())
            .ifPresent(index -> {
                index.setSdgs(SdgGoalScoreUtil.goalNames(project.getSdgs()));
                indexRepository.save(index);
            }));
    }
}
