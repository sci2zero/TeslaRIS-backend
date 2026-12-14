package rs.teslaris.core.util.search;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

public final class IndexSourceReader {

    private IndexSourceReader() {
    }

    public static Integer readInteger(JsonNode node, String field) {
        var value = node.path(field);
        return value.isNumber() ? value.asInt() : null;
    }

    public static Double readDouble(JsonNode node, String field) {
        var value = node.path(field);
        return value.isNumber() ? value.asDouble() : null;
    }

    public static String readText(JsonNode node, String field) {
        var value = node.path(field);
        return value.isTextual() ? value.asText() : null;
    }

    public static LocalDate readDate(JsonNode node, String field) {
        var value = node.path(field);
        if (value.isNumber()) {
            return Instant.ofEpochMilli(value.asLong()).atZone(ZoneOffset.UTC).toLocalDate();
        }

        if (value.isTextual() && value.asText().length() >= 10) {
            return LocalDate.parse(value.asText().substring(0, 10));
        }

        return null;
    }

    public static List<Integer> readIntegers(JsonNode node, String field) {
        var values = new ArrayList<Integer>();
        node.path(field).forEach(value -> {
            if (value.isNumber()) {
                values.add(value.asInt());
            }
        });

        return values;
    }

    public static List<JsonNode> readObjects(JsonNode node, String field) {
        var objects = new ArrayList<JsonNode>();
        node.path(field).forEach(objects::add);

        return objects;
    }
}
