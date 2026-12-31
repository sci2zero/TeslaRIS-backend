package rs.teslaris.core.revision;

import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.json.JsonData;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Function;
import lombok.Builder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.CrudRepository;
import org.springframework.transaction.support.TransactionOperations;
import rs.teslaris.core.applicationevent.PublicVisibilityChangedEvent;
import rs.teslaris.core.indexmodel.PubliclyVisibleIndex;
import rs.teslaris.core.model.commontypes.BaseEntity;
import rs.teslaris.core.service.interfaces.commontypes.SearchService;
import rs.teslaris.core.util.visibility.ClientVisibility;

@Slf4j
@Builder
public class RepositoryClientVisibilityRefresher<E extends BaseEntity,
    I extends PubliclyVisibleIndex> implements ClientVisibilityRefresher {

    private static final int CHUNK_SIZE = 500;

    private static final String ID_FIELD = "databaseId";

    private final String indexName;

    private final Class<I> indexClass;

    private final List<String> organisationUnitFields;

    private final SearchService<I> searchService;

    private final CrudRepository<E, Integer> entityRepository;

    private final CrudRepository<I, String> indexRepository;

    private final Function<Integer, Optional<I>> indexLookup;

    private final Function<I, Optional<E>> entityLookup;

    private final Function<I, Integer> databaseIdExtractor;

    private final BiConsumer<E, I> scopeIndexer;

    private final Function<E, String> entityTypeExtractor;

    private final TransactionOperations transactionOperations;

    private final ApplicationEventPublisher applicationEventPublisher;


    @Override
    public void refresh(Collection<Integer> organisationUnitIds) {
        if (organisationUnitIds.isEmpty()) {
            return;
        }

        var lastId = 0;
        List<Integer> recordIds;

        do {
            recordIds = findRecordIds(organisationUnitIds, lastId);
            recordIds.forEach(this::refreshRecordSafely);

            if (!recordIds.isEmpty()) {
                lastId = recordIds.getLast();
            }
        } while (recordIds.size() == CHUNK_SIZE);
    }

    private List<Integer> findRecordIds(Collection<Integer> organisationUnitIds, int lastId) {
        return searchService.runQueryWithoutTotal(buildQuery(organisationUnitIds, lastId),
                PageRequest.of(0, CHUNK_SIZE, Sort.by(Sort.Direction.ASC, ID_FIELD)), indexClass,
                indexName, List.of(ID_FIELD))
            .getContent().stream()
            .map(databaseIdExtractor)
            .filter(Objects::nonNull)
            .toList();
    }

    private Query buildQuery(Collection<Integer> organisationUnitIds, int lastId) {
        var values = organisationUnitIds.stream().map(FieldValue::of).toList();

        return BoolQuery.of(b -> {
            organisationUnitFields.forEach(field ->
                b.should(s -> s.terms(t -> t.field(field).terms(v -> v.value(values)))));
            return b.minimumShouldMatch("1")
                .filter(f -> f.range(r -> r.field(ID_FIELD).gt(JsonData.of(lastId))));
        })._toQuery();
    }

    private void refreshRecordSafely(Integer recordId) {
        try {
            transactionOperations.executeWithoutResult(status -> refreshRecord(recordId));
        } catch (RuntimeException e) {
            log.error("Unable to refresh client visibility of {} with ID {}. Reason: {}",
                indexName, recordId, e.getMessage(), e);
        }
    }

    private void refreshRecord(Integer recordId) {
        var existingIndex = indexLookup.apply(recordId);
        var entity = existingIndex.flatMap(entityLookup);

        if (entity.isEmpty() || existingIndex.isEmpty()) {
            return;
        }

        var record = entity.get();
        var index = existingIndex.get();
        var wasVisible = index.getIsPubliclyVisible();
        var wasReadable = ClientVisibility.isReadableIndex(index);

        scopeIndexer.accept(record, index);
        indexRepository.save(index);

        if (Objects.equals(wasVisible, index.getIsPubliclyVisible()) &&
            wasReadable == ClientVisibility.isReadableIndex(index)) {
            return;
        }

        record.setLastModification(new Date());
        entityRepository.save(record);

        applicationEventPublisher.publishEvent(new PublicVisibilityChangedEvent(
            entityTypeExtractor.apply(record), recordId, index.getIsPubliclyVisible()));
    }
}
