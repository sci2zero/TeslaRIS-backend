package rs.teslaris.researchinfrastructure.integration;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.integration.BaseTest;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureOperationalPeriodDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureOperationalStatus;

// Seeded: research infrastructure 1 (EQUIPMENT)
@SpringBootTest
public class ResearchInfrastructureOperationalPeriodControllerTest extends BaseTest {

    private static final String BASE_URL =
        "http://localhost:8081/api/research-infrastructure/{researchInfrastructureId}/operational-period";

    @Autowired
    private ObjectMapper objectMapper;


    private static ResearchInfrastructureOperationalPeriodDTO getTestPayload(
        ResearchInfrastructureOperationalStatus status, FlexibleDateDTO dateFrom,
        FlexibleDateDTO dateTo) {
        var dto = new ResearchInfrastructureOperationalPeriodDTO();
        dto.setStatus(status);
        dto.setDateFrom(dateFrom);
        dto.setDateTo(dateTo);
        dto.setDescription(List.of(new MultilingualContentDTO(1, "EN", "Test period", 1)));
        return dto;
    }

    private Integer addPeriod(String jwtToken, Integer researchInfrastructureId,
                              String idempotencyKey) throws Exception {
        var response = mockMvc.perform(
                MockMvcRequestBuilders.post(BASE_URL, researchInfrastructureId)
                    .content(objectMapper.writeValueAsString(
                        getTestPayload(ResearchInfrastructureOperationalStatus.OPERATIONAL,
                            new FlexibleDateDTO(2022, 2, 1, null), null)))
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
                    .header("Idempotency-Key", idempotencyKey))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();

        return objectMapper.readTree(response).get("id").asInt();
    }

    @Test
    public void testReadOperationalPeriodsIsPublic() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.get(BASE_URL, 1)
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$").isArray());
    }

    @Test
    @WithMockUser(username = "test.researcher@test.com", password = "testResearcher")
    public void testAddOperationalPeriodWithoutResearchInfrastructureRole() throws Exception {
        String jwtToken = authenticateResearcherAndGetToken();

        mockMvc.perform(MockMvcRequestBuilders.post(BASE_URL, 1)
                .content(objectMapper.writeValueAsString(
                    getTestPayload(ResearchInfrastructureOperationalStatus.OPERATIONAL, null,
                        null)))
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
                .header("Idempotency-Key", "MOCK_KEY_RI_PERIOD_FORBIDDEN"))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testAddOperationalPeriod() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();

        mockMvc.perform(MockMvcRequestBuilders.post(BASE_URL, 1)
                .content(objectMapper.writeValueAsString(
                    getTestPayload(ResearchInfrastructureOperationalStatus.UNDER_MAINTENANCE,
                        new FlexibleDateDTO(2024, 3, null, null),
                        new FlexibleDateDTO(2024, 5, null, null))))
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
                .header("Idempotency-Key", "MOCK_KEY_RI_PERIOD_CREATE"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").isNumber())
            .andExpect(jsonPath("$.status").value("UNDER_MAINTENANCE"))
            .andExpect(jsonPath("$.dateFrom.year").value(2024));
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testAddOperationalPeriodWithStatusNotAllowedForKind() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();

        mockMvc.perform(MockMvcRequestBuilders.post(BASE_URL, 1)
                .content(objectMapper.writeValueAsString(
                    getTestPayload(ResearchInfrastructureOperationalStatus.AVAILABLE, null,
                        null)))
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
                .header("Idempotency-Key", "MOCK_KEY_RI_PERIOD_STATUS"))
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testAddOperationalPeriodEndingBeforeStart() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();

        mockMvc.perform(MockMvcRequestBuilders.post(BASE_URL, 1)
                .content(objectMapper.writeValueAsString(
                    getTestPayload(ResearchInfrastructureOperationalStatus.OPERATIONAL,
                        new FlexibleDateDTO(2024, 6, null, null),
                        new FlexibleDateDTO(2024, 3, null, null))))
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
                .header("Idempotency-Key", "MOCK_KEY_RI_PERIOD_RANGE"))
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testUpdateOperationalPeriod() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();
        var periodId = addPeriod(jwtToken, 1, "MOCK_KEY_RI_PERIOD_TO_UPDATE");

        mockMvc.perform(MockMvcRequestBuilders.put(BASE_URL + "/{periodId}", 1, periodId)
                .content(objectMapper.writeValueAsString(
                    getTestPayload(ResearchInfrastructureOperationalStatus.OUT_OF_SERVICE,
                        new FlexibleDateDTO(2022, 2, 1, null),
                        new FlexibleDateDTO(2023, null, null, null))))
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testDeleteOperationalPeriod() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();
        var periodId = addPeriod(jwtToken, 1, "MOCK_KEY_RI_PERIOD_TO_DELETE");

        mockMvc.perform(MockMvcRequestBuilders.delete(BASE_URL + "/{periodId}", 1, periodId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testDeleteOperationalPeriodOfAnotherResearchInfrastructure() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();
        var periodId = addPeriod(jwtToken, 1, "MOCK_KEY_RI_PERIOD_FOREIGN");

        var researchInfrastructure = new ResearchInfrastructureDTO();
        researchInfrastructure.setName(
            List.of(new MultilingualContentDTO(1, "EN", "Other microscope", 1)));
        researchInfrastructure.setKind(ResearchInfrastructureKind.EQUIPMENT);
        var response = mockMvc.perform(
                MockMvcRequestBuilders.post("http://localhost:8081/api/research-infrastructure")
                    .content(objectMapper.writeValueAsString(researchInfrastructure))
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
                    .header("Idempotency-Key", "MOCK_KEY_RI_PERIOD_OTHER_RI"))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        var otherId = objectMapper.readTree(response).get("id").asInt();

        mockMvc.perform(MockMvcRequestBuilders.delete(BASE_URL + "/{periodId}", otherId, periodId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isNotFound());
    }
}
