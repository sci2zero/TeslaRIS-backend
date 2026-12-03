package rs.teslaris.exporter.util.skgif;

import static java.util.regex.Pattern.quote;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import rs.teslaris.core.util.search.StringUtil;

public class GrantFilteringUtil {

    public static final List<String> SUPPORTED_FILTERS = Arrays.asList(
        "identifiers.scheme", "identifiers.value", "grant_number", "titles", "abstracts",
        "acronym", "keywords", "funding_agency", "funding_stream", "currency", "duration.start",
        "duration.end", "contributions.by", "beneficiaries"
    );


    public static void addQueryFilters(SKGIFFilterCriteria criteria, Query query) {
        var criteriaList = new ArrayList<Criteria>();

        criteria.getFilters().forEach((key, value) -> {
            switch (key) {
                case "identifiers.scheme":
                    criteriaList.add(Criteria.where(getIdentifierFieldName(value)).exists(true));
                    break;
                case "identifiers.value":
                    criteriaList.add(
                        new Criteria().orOperator(
                            Criteria.where("doi").is(StringUtil.normalizeIdentifier(value)),
                            Criteria.where("project.raid").is(value),
                            Criteria.where("project.national_id").is(value),
                            Criteria.where("identifiers")
                                .elemMatch(Criteria.where("value").is(value)),
                            Criteria.where("project.identifiers")
                                .elemMatch(Criteria.where("value").is(value))
                        ));
                    break;
                case "grant_number":
                    criteriaList.add(Criteria.where("grant_agreement_id").is(value));
                    break;
                case "titles":
                    criteriaList.add(
                        new Criteria().orOperator(
                            Criteria.where("name").elemMatch(Criteria.where("content").is(value)),
                            Criteria.where("project.name")
                                .elemMatch(Criteria.where("content").is(value))
                        ));
                    break;
                case "abstracts":
                    criteriaList.add(
                        new Criteria().orOperator(
                            Criteria.where("description")
                                .elemMatch(Criteria.where("content").regex(quote(value), "i")),
                            Criteria.where("project.description")
                                .elemMatch(Criteria.where("content").regex(quote(value), "i"))
                        ));
                    break;
                case "acronym":
                    criteriaList.add(
                        new Criteria().orOperator(
                            Criteria.where("name_abbreviation")
                                .elemMatch(Criteria.where("content").is(value)),
                            Criteria.where("project.name_abbreviation")
                                .elemMatch(Criteria.where("content").is(value))
                        ));
                    break;
                case "keywords":
                    criteriaList.add(
                        new Criteria().orOperator(
                            Criteria.where("keywords")
                                .elemMatch(Criteria.where("content").regex(quote(value), "i")),
                            Criteria.where("project.keywords")
                                .elemMatch(Criteria.where("content").regex(quote(value), "i"))
                        ));
                    break;
                case "funding_agency":
                    criteriaList.add(Criteria.where("funder.database_id")
                        .is(parseLocalIdentifier(value, SKGIFLocalIdentifier.ORGANISATION)));
                    break;
                case "funding_stream":
                    criteriaList.add(
                        new Criteria().orOperator(
                            Criteria.where("funding_program_name")
                                .elemMatch(Criteria.where("content").regex(quote(value), "i")),
                            Criteria.where("funding_call_name")
                                .elemMatch(Criteria.where("content").regex(quote(value), "i")),
                            Criteria.where("display_program")
                                .elemMatch(Criteria.where("content").regex(quote(value), "i")),
                            Criteria.where("display_call")
                                .elemMatch(Criteria.where("content").regex(quote(value), "i"))
                        ));
                    break;
                case "currency":
                    criteriaList.add(Criteria.where("amount.currency_code").is(value));
                    break;
                case "duration.start":
                    criteriaList.add(Criteria.where("date_from").is(parseDate(value)));
                    break;
                case "duration.end":
                    criteriaList.add(Criteria.where("date_to").is(parseDate(value)));
                    break;
                case "contributions.by":
                    criteriaList.add(Criteria.where("project.persons")
                        .elemMatch(Criteria.where("person.database_id")
                            .is(parseLocalIdentifier(value, SKGIFLocalIdentifier.PERSON))));
                    break;
                case "beneficiaries":
                    criteriaList.add(Criteria.where("project.organisations")
                        .elemMatch(Criteria.where("organisation_unit.database_id")
                            .is(parseLocalIdentifier(value, SKGIFLocalIdentifier.ORGANISATION))));
                    break;
            }
        });

        if (!criteriaList.isEmpty()) {
            query.addCriteria(
                new Criteria().andOperator(criteriaList.toArray(new Criteria[0]))
            );
        }
    }

    private static String getIdentifierFieldName(String skgifFieldName) {
        return switch (skgifFieldName) {
            case "doi" -> "doi";
            case "raid" -> "project.raid";
            case "national_id" -> "project.national_id";
            default -> "IGNORED";
        };
    }

    private static Integer parseLocalIdentifier(String value, String entityType) {
        return SKGIFLocalIdentifier.parse(value, entityType);
    }

    private static LocalDate parseDate(String value) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid date value: " + value);
        }
    }
}
