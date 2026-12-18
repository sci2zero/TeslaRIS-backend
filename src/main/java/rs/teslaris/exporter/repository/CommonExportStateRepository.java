package rs.teslaris.exporter.repository;

import java.util.Date;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;
import rs.teslaris.exporter.model.common.CommonExportState;
import rs.teslaris.exporter.model.common.CommonExportStatus;

@Repository
@RequiredArgsConstructor
public class CommonExportStateRepository {

    private final MongoTemplate mongoTemplate;


    public List<CommonExportState> findAllWithoutFailures() {
        var query = new Query();
        query.fields().exclude("failures", "failed_ids");

        return mongoTemplate.find(query, CommonExportState.class);
    }

    public Optional<CommonExportState> findByEntityType(String entityType) {
        return Optional.ofNullable(mongoTemplate.findById(entityType, CommonExportState.class));
    }

    public long failRunningExports(String reason) {
        var query = new Query();
        query.addCriteria(Criteria.where("status").is(CommonExportStatus.RUNNING.name()));

        var update = new Update()
            .set("status", CommonExportStatus.FAILED.name())
            .set("finished_at", new Date())
            .set("run_error", reason);

        return mongoTemplate.updateMulti(query, update, CommonExportState.class)
            .getModifiedCount();
    }
}
