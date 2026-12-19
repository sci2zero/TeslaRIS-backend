package rs.teslaris.revisioner.util;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.deser.std.StdDeserializer;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;

public class LegacyFlexibleDateDeserializer extends StdDeserializer<FlexibleDateDTO> {

    public LegacyFlexibleDateDeserializer() {
        super(FlexibleDateDTO.class);
    }

    @Override
    public FlexibleDateDTO deserialize(JsonParser parser, DeserializationContext context)
        throws IOException {
        if (parser.currentToken() == JsonToken.VALUE_STRING) {
            return fromIsoString(parser.getText().trim(), parser, context);
        }

        JsonNode node = parser.readValueAsTree();

        if (node.isArray()) {
            return new FlexibleDateDTO(intOrNull(node.get(0)), intOrNull(node.get(1)),
                intOrNull(node.get(2)), null);
        }

        if (node.isObject()) {
            return new FlexibleDateDTO(intOrNull(node.get("year")), intOrNull(node.get("month")),
                intOrNull(node.get("day")), textOrNull(node.get("text")));
        }

        return null;
    }

    @Override
    public FlexibleDateDTO getNullValue(DeserializationContext context) {
        return null;
    }

    private FlexibleDateDTO fromIsoString(String value, JsonParser parser,
                                          DeserializationContext context) throws IOException {
        if (value.isEmpty()) {
            return null;
        }

        var datePart = value.contains("T") ? value.substring(0, value.indexOf('T')) : value;
        var tokens = datePart.split("-");

        try {
            return switch (tokens.length) {
                case 1 -> new FlexibleDateDTO(Integer.parseInt(tokens[0]), null, null, null);
                case 2 -> new FlexibleDateDTO(Integer.parseInt(tokens[0]),
                    Integer.parseInt(tokens[1]), null, null);
                default -> {
                    var date = LocalDate.parse(datePart);
                    yield new FlexibleDateDTO(date.getYear(), date.getMonthValue(),
                        date.getDayOfMonth(), null);
                }
            };
        } catch (NumberFormatException | DateTimeParseException e) {
            return (FlexibleDateDTO) context.handleWeirdStringValue(FlexibleDateDTO.class, value,
                "Not an ISO 8601 date: %s", e.getMessage());
        }
    }

    private Integer intOrNull(JsonNode node) {
        return (node == null || node.isNull()) ? null : node.asInt();
    }

    private String textOrNull(JsonNode node) {
        return (node == null || node.isNull()) ? null : node.asText();
    }
}
