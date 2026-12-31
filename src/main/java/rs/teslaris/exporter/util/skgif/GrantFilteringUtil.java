package rs.teslaris.exporter.util.skgif;

import static java.util.regex.Pattern.quote;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.regex.Pattern;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.util.search.StringUtil;

public class GrantFilteringUtil {

    public static final List<String> SUPPORTED_FILTERS = Arrays.asList(
        "identifiers.scheme", "identifiers.value", "grant_number", "titles", "abstracts",
        "acronym", "keywords", "funding_agency", "funding_stream", "currency",
        "cf.duration.start.from", "cf.duration.start.to", "cf.duration.end.from",
        "contributions.by", "beneficiaries"
    );
    private static final Pattern ISO_DATE_PREFIX = Pattern.compile("\\d{4}(-\\d{2}(-\\d{2})?)?");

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
                case "cf.duration.start.from":
                    criteriaList.add(withProjectFallback("date_from",
                        field -> endsOnOrAfter(field,
                            FlexibleDate.toLocalDate(parseDate(value)))));
                    break;
                case "cf.duration.start.to":
                    criteriaList.add(withProjectFallback("date_from",
                        field -> startsOnOrBefore(field,
                            FlexibleDate.toLocalDateEnd(parseDate(value)))));
                    break;
                case "cf.duration.end.from":
                    criteriaList.add(withProjectFallback("date_to",
                        field -> endsOnOrAfter(field,
                            FlexibleDate.toLocalDate(parseDate(value)))));
                    break;
                case "contributions.by":
                    criteriaList.add(Criteria.where("project.persons")
                        .elemMatch(Criteria.where("person.database_id")
                            .is(parseLocalIdentifier(value, SKGIFLocalIdentifier.PERSON))
                            .and("person.deleted").ne(true)));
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

    private static Criteria withProjectFallback(String field,
                                                Function<String, Criteria> condition) {
        return new Criteria().orOperator(
            condition.apply(field),
            new Criteria().andOperator(
                Criteria.where(field + ".year").is(null),
                condition.apply("project." + field)
            ));
    }

    private static Criteria endsOnOrAfter(String field, LocalDate bound) {
        return new Criteria().orOperator(
            Criteria.where(field + ".year").gt(bound.getYear()),
            new Criteria().andOperator(
                Criteria.where(field + ".year").is(bound.getYear()),
                new Criteria().orOperator(
                    Criteria.where(field + ".month").is(null),
                    Criteria.where(field + ".month").gt(bound.getMonthValue()),
                    new Criteria().andOperator(
                        Criteria.where(field + ".month").is(bound.getMonthValue()),
                        new Criteria().orOperator(
                            Criteria.where(field + ".day").is(null),
                            Criteria.where(field + ".day").gte(bound.getDayOfMonth())
                        )))));
    }

    private static Criteria startsOnOrBefore(String field, LocalDate bound) {
        return new Criteria().orOperator(
            Criteria.where(field + ".year").lt(bound.getYear()),
            new Criteria().andOperator(
                Criteria.where(field + ".year").is(bound.getYear()),
                new Criteria().orOperator(
                    Criteria.where(field + ".month").is(null),
                    Criteria.where(field + ".month").lt(bound.getMonthValue()),
                    new Criteria().andOperator(
                        Criteria.where(field + ".month").is(bound.getMonthValue()),
                        new Criteria().orOperator(
                            Criteria.where(field + ".day").is(null),
                            Criteria.where(field + ".day").lte(bound.getDayOfMonth())
                        )))));
    }

    private static FlexibleDate parseDate(String value) {
        var datePart = value.trim().split("T", 2)[0];
        if (!ISO_DATE_PREFIX.matcher(datePart).matches()) {
            throw new IllegalArgumentException("Invalid date value: " + value);
        }

        var components = datePart.split("-");
        var date = new FlexibleDate(Integer.parseInt(components[0]),
            components.length > 1 ? Integer.parseInt(components[1]) : null,
            components.length > 2 ? Integer.parseInt(components[2]) : null);

        if (Objects.isNull(FlexibleDate.toLocalDate(date))) {
            throw new IllegalArgumentException("Invalid date value: " + value);
        }

        return date;
    }
}
