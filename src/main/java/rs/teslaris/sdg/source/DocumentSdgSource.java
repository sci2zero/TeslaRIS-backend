package rs.teslaris.sdg.source;

import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.indexrepository.DocumentPublicationIndexRepository;
import rs.teslaris.core.model.commontypes.SdgClassificationTarget;
import rs.teslaris.core.model.document.Document;
import rs.teslaris.core.sdg.AbstractSdgClassifiableSource;
import rs.teslaris.core.sdg.SdgClassificationText;
import rs.teslaris.core.sdg.SdgTextBuilders;
import rs.teslaris.core.util.sdg.SdgGoalScoreUtil;
import rs.teslaris.sdg.repository.SdgDocumentRepository;

@Component
@RequiredArgsConstructor
public class DocumentSdgSource extends AbstractSdgClassifiableSource<Document> {

    private final SdgDocumentRepository repository;

    private final DocumentPublicationIndexRepository documentPublicationIndexRepository;


    @Override
    public SdgClassificationTarget target() {
        return SdgClassificationTarget.DOCUMENT;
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
    protected List<Document> findAllByIds(Collection<Integer> ids) {
        return repository.findAllById(ids);
    }

    @Override
    protected SdgClassificationText buildText(Document entity) {
        return SdgTextBuilders.forDocument(entity);
    }

    @Override
    protected void persist(Document entity) {
        repository.save(entity);
    }

    @Override
    protected void reindex(Collection<Document> entities) {
        entities.forEach(document -> documentPublicationIndexRepository
            .findDocumentPublicationIndexByDatabaseId(document.getId())
            .ifPresent(index -> {
                index.setSdgs(SdgGoalScoreUtil.goalNames(document.getSdgs()));
                documentPublicationIndexRepository.save(index);
            }));
    }
}
