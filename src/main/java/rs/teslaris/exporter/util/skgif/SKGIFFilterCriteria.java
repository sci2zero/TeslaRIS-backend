package rs.teslaris.exporter.util.skgif;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import lombok.Getter;
import rs.teslaris.core.util.persistence.IdentifierUtil;
import rs.teslaris.core.util.search.StringUtil;

@Getter
public class SKGIFFilterCriteria {

    // Values reach Mongo as typed criteria, or quoted at the regex sites, so only control
    // characters are refused.
    private static final Pattern SAFE_VALUE_PATTERN =
        Pattern.compile("^[^\\p{Cntrl}]{1,512}$");
    private final List<String> filterKeys = new ArrayList<>();
    private final List<String> filterValues = new ArrayList<>();
    private final Map<String, String> filters = new HashMap<>();


    public SKGIFFilterCriteria(String filterQuery) {
        var queryTokens = filterQuery.trim().split(",");

        Arrays.asList(queryTokens).forEach(filterExpression -> {
            var keyValue = filterExpression.trim().split(":", 2);

            if (keyValue.length != 2) {
                return;
            }

            var sanitizedValue = sanitizeValue(stripIdentifierPrefixes(keyValue[1]));
            if (Objects.nonNull(sanitizedValue)) {
                filters.put(keyValue[0], sanitizedValue);
                filterKeys.add(keyValue[0]);
                filterValues.add(sanitizedValue);
            }
        });
    }

    /**
     * Criteria built in code rather than parsed from a query string. The values are already
     * sanitized, because they come from a request that was parsed by the constructor.
     */
    public static SKGIFFilterCriteria forFilters(Map<String, String> filters) {
        var criteria = new SKGIFFilterCriteria("");

        filters.forEach((key, value) -> {
            criteria.filters.put(key, value);
            criteria.filterKeys.add(key);
            criteria.filterValues.add(value);
        });

        return criteria;
    }

    private String stripIdentifierPrefixes(String value) {
        var stripped = value.trim();

        for (var prefix : List.of(IdentifierUtil.identifierPrefix,
            IdentifierUtil.legacyIdentifierPrefix)) {
            if (StringUtil.valueExists(prefix)) {
                stripped = stripped.replace(prefix, "");
            }
        }

        return stripped;
    }

    private String sanitizeValue(String value) {
        if (!StringUtil.valueExists(value)) {
            return null;
        }

        if (!SAFE_VALUE_PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid filter value: " + value);
        }

        return value.trim();
    }

    public boolean containsTypeFilter() {
        return filterKeys.contains("type");
    }

    public boolean containsLastUpdatedFilter() {
        return filterKeys.contains("manifestations.dates.modified");
    }
}
