package rs.teslaris.exporter.util.skgif;

import static java.util.regex.Pattern.quote;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

public class TopicFilteringUtil {

    public static final List<String> SUPPORTED_FILTERS = Arrays.asList(
        "identifiers.scheme", "identifiers.value", "cf.search.labels", "cf.search.language"
    );


    public static void addQueryFilters(SKGIFFilterCriteria criteria, Query query) {
        var criteriaList = new ArrayList<Criteria>();

        criteria.getFilters().forEach((key, value) -> {
            switch (key) {
                case "identifiers.scheme":
                    criteriaList.add(Criteria.where("scheme_name").is(value));
                    break;
                case "identifiers.value":
                    criteriaList.add(Criteria.where("processed_name").is(value));
                    break;
                case "cf.search.labels":
                    criteriaList.add(Criteria.where("name")
                        .elemMatch(Criteria.where("content").regex(quote(value), "i")));
                    break;
                case "cf.search.language":
                    criteriaList.add(Criteria.where("name")
                        .elemMatch(Criteria.where("language_tag").is(value.toUpperCase())));
                    break;
            }
        });

        if (!criteriaList.isEmpty()) {
            query.addCriteria(
                new Criteria().andOperator(criteriaList.toArray(new Criteria[0]))
            );
        }
    }
}
