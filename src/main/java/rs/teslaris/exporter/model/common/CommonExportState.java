package rs.teslaris.exporter.model.common;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

@Getter
@Setter
@NoArgsConstructor
@Document(collection = "commonExportStates")
public class CommonExportState {

    @Id
    private String entityType;

    @Field("last_successful_run")
    private Date lastSuccessfulRun;

    @Field("failed_ids")
    private List<Integer> failedIds = new ArrayList<>();

    @Field("status")
    private CommonExportStatus status;

    @Field("started_at")
    private Date startedAt;

    @Field("finished_at")
    private Date finishedAt;

    @Field("full_export")
    private boolean fullExport;

    @Field("exported_count")
    private int exportedCount;

    @Field("failed_count")
    private int failedCount;

    @Field("run_error")
    private String runError;

    @Field("failures")
    private List<CommonExportFailure> failures = new ArrayList<>();


    public CommonExportState(String entityType, Date lastSuccessfulRun, List<Integer> failedIds) {
        this.entityType = entityType;
        this.lastSuccessfulRun = lastSuccessfulRun;
        this.failedIds = failedIds;
    }
}
