package rs.teslaris.sdg.client;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import rs.teslaris.core.model.commontypes.SDGoal;
import rs.teslaris.core.model.commontypes.SdgGoalScore;
import rs.teslaris.core.sdg.SdgClassificationText;
import rs.teslaris.core.util.session.RestTemplateProvider;
import rs.teslaris.sdg.configuration.SdgClassifierSettings;

@Slf4j
@Component
public class SdgClassifierClient {

    private static final String API_KEY_HEADER = "X-API-Key";

    private static final String HEALTH_PATH = "/health";

    private static final String BATCH_PATH = "/classify/batch";

    private static final int MAX_FIELD_LENGTH = 100_000;

    private static final int MAX_UNAVAILABLE_ATTEMPTS = 3;

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);

    private final SdgClassifierSettings settings;

    private final RestTemplate restTemplate;


    public SdgClassifierClient(SdgClassifierSettings settings,
                               RestTemplateBuilder restTemplateBuilder) {
        this.settings = settings;
        this.restTemplate = restTemplateBuilder
            .requestFactory(() -> createRequestFactory(settings.getReadTimeoutMillis()))
            .build();
    }

    private static ClientHttpRequestFactory createRequestFactory(int readTimeoutMillis) {
        var requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(CONNECT_TIMEOUT);
        requestFactory.setReadTimeout(Duration.ofMillis(readTimeoutMillis));
        return requestFactory;
    }

    private static SdgClassifierMessages.WorkRequest toWorkRequest(SdgClassificationText text) {
        return new SdgClassifierMessages.WorkRequest(limit(text.title()),
            limit(text.abstractText()), limit(text.venue()));
    }

    private static String limit(String value) {
        if (Objects.isNull(value) || value.length() <= MAX_FIELD_LENGTH) {
            return value;
        }

        return value.substring(0, MAX_FIELD_LENGTH);
    }

    private static List<Set<SdgGoalScore>> toGoals(SdgClassifierMessages.BatchResponse response,
                                                   int expectedSize) {
        if (Objects.isNull(response) || Objects.isNull(response.results()) ||
            response.results().size() != expectedSize) {
            throw new SdgClassifierRequestException(
                "SDG classifier returned a malformed batch response.");
        }

        var goals = new ArrayList<Set<SdgGoalScore>>();
        response.results().forEach(result -> {
            var resultGoals = new HashSet<SdgGoalScore>();
            if (Objects.nonNull(result) && Objects.nonNull(result.goals())) {
                result.goals().forEach(goal -> {
                    var sdGoal = parseGoal(goal);
                    if (Objects.nonNull(sdGoal) && Objects.nonNull(goal.score())) {
                        resultGoals.add(new SdgGoalScore(sdGoal, goal.score()));
                    }
                });
            }

            goals.add(resultGoals);
        });

        return goals;
    }

    private static SDGoal parseGoal(SdgClassifierMessages.GoalResponse goal) {
        if (Objects.isNull(goal) || Objects.isNull(goal.id())) {
            return null;
        }

        var id = goal.id().trim();
        var number = id.substring(id.lastIndexOf('/') + 1);

        int index;
        try {
            index = Integer.parseInt(number);
        } catch (NumberFormatException e) {
            index = -1;
        }

        if (index < 1 || index > SDGoal.values().length) {
            log.warn("SDG classifier returned an unknown goal id '{}'.", id);
            return null;
        }

        return SDGoal.values()[index - 1];
    }

    public boolean isHealthy() {
        if (!settings.isConfigured()) {
            return false;
        }

        try {
            return restTemplate.getForEntity(url(HEALTH_PATH), String.class).getStatusCode()
                .is2xxSuccessful();
        } catch (RestClientException e) {
            return false;
        }
    }

    public List<Set<SdgGoalScore>> classify(List<SdgClassificationText> texts) {
        if (Objects.isNull(texts) || texts.isEmpty()) {
            return List.of();
        }

        if (!settings.isConfigured()) {
            throw new SdgClassifierAuthenticationException(
                "SDG classification is enabled but sdg-classifier.api-key or " +
                    "sdg-classifier.base-url is not set.");
        }

        var headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set(API_KEY_HEADER, settings.getApiKey());

        var request = new HttpEntity<>(new SdgClassifierMessages.BatchRequest(
            texts.stream().map(SdgClassifierClient::toWorkRequest).toList()), headers);

        for (var attempt = 1; ; attempt++) {
            try {
                var response = restTemplate.exchange(url(BATCH_PATH), HttpMethod.POST, request,
                    SdgClassifierMessages.BatchResponse.class);
                return toGoals(response.getBody(), texts.size());
            } catch (HttpClientErrorException.Unauthorized e) {
                throw new SdgClassifierAuthenticationException(
                    "SDG classifier rejected the API key; check sdg-classifier.api-key and " +
                        "the service's keys file.");
            } catch (HttpServerErrorException.ServiceUnavailable e) {
                if (attempt >= MAX_UNAVAILABLE_ATTEMPTS) {
                    throw new SdgClassifierUnavailableException(
                        "SDG classifier is unavailable after " + attempt + " attempts.");
                }

                RestTemplateProvider.sleepBeforeRetry(Objects.nonNull(e.getResponseHeaders())
                    ? e.getResponseHeaders().getFirst(HttpHeaders.RETRY_AFTER) : null);
            } catch (HttpStatusCodeException e) {
                throw new SdgClassifierRequestException(
                    "SDG classifier answered with status " + e.getStatusCode().value() + ".");
            } catch (ResourceAccessException e) {
                throw new SdgClassifierUnavailableException(
                    "SDG classifier can't be reached: " + e.getClass().getSimpleName() + ".");
            }
        }
    }

    private String url(String path) {
        var baseUrl = settings.getBaseUrl().trim();
        return (baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl) +
            path;
    }
}
