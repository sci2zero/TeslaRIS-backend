package rs.teslaris.exporter.model.common;

import java.util.Date;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.mongodb.core.mapping.Field;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CommonExportFailure {

    @Field("database_id")
    private Integer databaseId;

    @Field("reason")
    private String reason;

    @Field("failing_since")
    private Date failingSince;
}
