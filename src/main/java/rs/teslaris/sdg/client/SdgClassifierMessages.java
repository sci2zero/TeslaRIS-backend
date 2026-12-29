package rs.teslaris.sdg.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public final class SdgClassifierMessages {

    private SdgClassifierMessages() {
    }

    public record WorkRequest(
        String title,
        @JsonProperty("abstract") String abstractText,
        String venue
    ) {
    }

    public record BatchRequest(List<WorkRequest> items) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record GoalResponse(String id, Double score) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ClassificationResponse(
        @JsonProperty("model_version") String modelVersion,
        String status,
        List<GoalResponse> goals
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record BatchResponse(List<ClassificationResponse> results) {
    }
}
