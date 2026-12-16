package rs.teslaris.exporter.model.common;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "commonExportStates")
public class CommonExportState {

    @Id
    private String entityType;

    @Field("last_successful_run")
    private Date lastSuccessfulRun;

    @Field("failed_ids")
    private List<Integer> failedIds = new ArrayList<>();
}
