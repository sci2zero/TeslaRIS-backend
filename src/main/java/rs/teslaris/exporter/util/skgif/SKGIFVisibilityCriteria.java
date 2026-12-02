package rs.teslaris.exporter.util.skgif;

import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import rs.teslaris.exporter.model.common.ExportDocument;

public class SKGIFVisibilityCriteria {

    // A null value also matches a snapshot that has no substituted_by field.
    public static void addVisibilityCriteria(Query query, Class<?> entityClass) {
        query.addCriteria(Criteria.where("deleted").is(false));

        if (entityClass.equals(ExportDocument.class)) {
            query.addCriteria(Criteria.where("substituted_by").is(null));
        }
    }
}
