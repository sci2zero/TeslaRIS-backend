package rs.teslaris.sdg.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;
import rs.teslaris.core.model.commontypes.SDGoal;
import rs.teslaris.core.model.commontypes.SdgGoalScore;
import rs.teslaris.core.sdg.SdgClassificationText;
import rs.teslaris.sdg.client.SdgClassifierAuthenticationException;
import rs.teslaris.sdg.client.SdgClassifierClient;
import rs.teslaris.sdg.client.SdgClassifierRequestException;
import rs.teslaris.sdg.client.SdgClassifierUnavailableException;
import rs.teslaris.sdg.configuration.SdgClassifierSettings;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class SdgClassifierClientTest {

    private static final String BASE_URL = "http://classifier.local";

    private static final String API_KEY = "secret-key";

    private static final String BATCH_RESPONSE = """
        {"results": [
          {"model_version": "sdg-jev-head-v2", "status": "classified",
           "goals": [{"id": "https://metadata.un.org/sdg/13", "display_name": "Climate action",
                      "score": 0.87},
                     {"id": "https://metadata.un.org/sdg/99", "display_name": "Unknown",
                      "score": 0.5}]},
          {"model_version": "sdg-jev-head-v2", "status": "below_threshold", "goals": []}
        ]}
        """;

    @Mock
    private SdgClassifierSettings settings;

    @Mock
    private RestTemplateBuilder restTemplateBuilder;

    private MockRestServiceServer server;

    private SdgClassifierClient client;

    private static List<SdgClassificationText> twoTexts() {
        return List.of(new SdgClassificationText("Coral reefs", "Warming oceans.", "Ocean"),
            new SdgClassificationText("Compilers", null, null));
    }

    @BeforeEach
    public void setUp() {
        var restTemplate = new RestTemplate();
        server = MockRestServiceServer.bindTo(restTemplate).build();

        when(restTemplateBuilder.requestFactory(
            ArgumentMatchers.<Supplier<ClientHttpRequestFactory>>any()))
            .thenReturn(restTemplateBuilder);
        when(restTemplateBuilder.build()).thenReturn(restTemplate);

        when(settings.getBaseUrl()).thenReturn(BASE_URL + "/");
        when(settings.getApiKey()).thenReturn(API_KEY);
        when(settings.isConfigured()).thenReturn(true);
        when(settings.getReadTimeoutMillis()).thenReturn(60000);

        client = new SdgClassifierClient(settings, restTemplateBuilder);
    }

    @Test
    public void shouldSendKeyAndMapGoalsInOrder() {
        server.expect(once(), requestTo(BASE_URL + "/classify/batch"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header("X-API-Key", API_KEY))
            .andExpect(content().json("""
                {"items": [{"title": "Coral reefs", "abstract": "Warming oceans.",
                            "venue": "Ocean"},
                           {"title": "Compilers", "abstract": null, "venue": null}]}
                """))
            .andRespond(withSuccess(BATCH_RESPONSE, MediaType.APPLICATION_JSON));

        var goals = client.classify(twoTexts());

        assertEquals(List.of(Set.of(new SdgGoalScore(SDGoal.CLIMATE_ACTION, 0.87)), Set.of()),
            goals);
        server.verify();
    }

    @Test
    public void shouldFailOnUnauthorisedWithoutRetrying() {
        server.expect(once(), requestTo(BASE_URL + "/classify/batch"))
            .andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        var exception = assertThrows(SdgClassifierAuthenticationException.class,
            () -> client.classify(twoTexts()));

        assertFalse(exception.getMessage().contains(API_KEY));
        server.verify();
    }

    @Test
    public void shouldRetryUnavailableServiceThenGiveUp() {
        var headers = new HttpHeaders();
        headers.set(HttpHeaders.RETRY_AFTER, "0");
        server.expect(times(3), requestTo(BASE_URL + "/classify/batch"))
            .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE).headers(headers));

        assertThrows(SdgClassifierUnavailableException.class, () -> client.classify(twoTexts()));
        server.verify();
    }

    @Test
    public void shouldReportServerErrorAsRequestFailure() {
        server.expect(once(), requestTo(BASE_URL + "/classify/batch"))
            .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        assertThrows(SdgClassifierRequestException.class, () -> client.classify(twoTexts()));
    }

    @Test
    public void shouldRejectBatchWithWrongNumberOfResults() {
        server.expect(once(), requestTo(BASE_URL + "/classify/batch"))
            .andRespond(withSuccess("{\"results\": []}", MediaType.APPLICATION_JSON));

        assertThrows(SdgClassifierRequestException.class, () -> client.classify(twoTexts()));
    }

    @Test
    public void shouldCheckHealthWithoutKey() {
        server.expect(once(), requestTo(BASE_URL + "/health"))
            .andExpect(method(HttpMethod.GET))
            .andExpect(headerDoesNotExist("X-API-Key"))
            .andRespond(withSuccess("{\"status\": \"ready\"}", MediaType.APPLICATION_JSON));

        assertTrue(client.isHealthy());
        server.verify();
    }

    @Test
    public void shouldReportUnhealthyServiceAsUnhealthy() {
        server.expect(once(), requestTo(BASE_URL + "/health"))
            .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertFalse(client.isHealthy());
    }

    @Test
    public void shouldNotCallServiceWhenNotConfigured() {
        when(settings.isConfigured()).thenReturn(false);

        assertFalse(client.isHealthy());
        assertThrows(SdgClassifierAuthenticationException.class,
            () -> client.classify(twoTexts()));
        server.verify();
    }
}
