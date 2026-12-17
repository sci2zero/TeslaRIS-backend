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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.project.ProjectResearchInfrastructureDTO;
import rs.teslaris.core.integration.BaseTest;
import rs.teslaris.core.model.project.ProjectResearchInfrastructureType;

// Seeded: research infrastructures 1-3, projects 1-3
@SpringBootTest
public class ResearchInfrastructureProjectControllerTest extends BaseTest {

    private static final String BASE_URL =
        "http://localhost:8081/api/research-infrastructure/{researchInfrastructureId}/project";

    @Autowired
    private ObjectMapper objectMapper;


    private static ProjectResearchInfrastructureDTO getTestPayload(
        Integer projectId, ProjectResearchInfrastructureType type) {
        var dto = new ProjectResearchInfrastructureDTO();
        dto.setProjectId(projectId);
        dto.setRelationType(type);
        dto.setDateFrom(new FlexibleDateDTO(2016, 3, null, null));
        dto.setDateTo(new FlexibleDateDTO(2018, null, null, null));
        dto.setRelationDescription(
            List.of(new MultilingualContentDTO(1, "EN", "Bought from project funds", 1)));
        return dto;
    }

    private ResultActions addLink(String jwtToken, Integer researchInfrastructureId,
                                  ProjectResearchInfrastructureDTO dto, String idempotencyKey)
        throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.post(BASE_URL, researchInfrastructureId)
            .content(objectMapper.writeValueAsString(dto))
            .contentType(MediaType.APPLICATION_JSON)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
            .header("Idempotency-Key", idempotencyKey));
    }

    private Integer addLinkAndGetId(String jwtToken, Integer researchInfrastructureId,
                                    ProjectResearchInfrastructureDTO dto, String idempotencyKey)
        throws Exception {
        var response = addLink(jwtToken, researchInfrastructureId, dto, idempotencyKey)
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asInt();
    }

    private void deleteLink(String jwtToken, Integer researchInfrastructureId, Integer linkId)
        throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.delete(BASE_URL + "/{linkId}",
                    researchInfrastructureId, linkId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(username = "test.researcher@test.com", password = "testResearcher")
    public void testAddLinkWithoutResearchInfrastructureRole() throws Exception {
        addLink(authenticateResearcherAndGetToken(), 1,
            getTestPayload(1, ProjectResearchInfrastructureType.USED),
            "MOCK_KEY_RI_PROJECT_FORBIDDEN")
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testAddLinkWithoutType() throws Exception {
        addLink(authenticateAdminAndGetToken(), 1, getTestPayload(1, null),
            "MOCK_KEY_RI_PROJECT_NO_TYPE")
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testAddLinkEndingBeforeItStarts() throws Exception {
        var dto = getTestPayload(1, ProjectResearchInfrastructureType.USED);
        dto.setDateFrom(new FlexibleDateDTO(2020, null, null, null));
        dto.setDateTo(new FlexibleDateDTO(2019, null, null, null));

        addLink(authenticateAdminAndGetToken(), 1, dto, "MOCK_KEY_RI_PROJECT_BAD_DATES")
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testAddLinkToMissingProjectOrResearchInfrastructure() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();

        addLink(jwtToken, 1, getTestPayload(999, ProjectResearchInfrastructureType.USED),
            "MOCK_KEY_RI_PROJECT_NO_PROJECT")
            .andExpect(status().isNotFound());
        addLink(jwtToken, 999, getTestPayload(1, ProjectResearchInfrastructureType.USED),
            "MOCK_KEY_RI_PROJECT_NO_RI")
            .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testAddReadUpdateAndDeleteLink() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();
        var linkId = addLinkAndGetId(jwtToken, 1,
            getTestPayload(1, ProjectResearchInfrastructureType.ACQUIRED_THROUGH_PROJECT),
            "MOCK_KEY_RI_PROJECT_CREATE");

        mockMvc.perform(MockMvcRequestBuilders.get(BASE_URL, 1))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.id == %d)].projectId", linkId).value(1))
            .andExpect(jsonPath("$[?(@.id == %d)].relationType", linkId)
                .value("ACQUIRED_THROUGH_PROJECT"))
            .andExpect(jsonPath("$[?(@.id == %d)].dateFrom.month", linkId).value(3));

        mockMvc.perform(MockMvcRequestBuilders.put(BASE_URL + "/{linkId}", 1, linkId)
                .content(objectMapper.writeValueAsString(
                    getTestPayload(2, ProjectResearchInfrastructureType.USED)))
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isNoContent());
        mockMvc.perform(MockMvcRequestBuilders.get(BASE_URL, 1))
            .andExpect(jsonPath("$[?(@.id == %d)].projectId", linkId).value(2))
            .andExpect(jsonPath("$[?(@.id == %d)].relationType", linkId).value("USED"));

        deleteLink(jwtToken, 1, linkId);
        mockMvc.perform(MockMvcRequestBuilders.get(BASE_URL, 1))
            .andExpect(jsonPath("$[?(@.id == %d)]", linkId).isEmpty());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testUpdateLinkThroughAnotherResearchInfrastructure() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();
        var linkId = addLinkAndGetId(jwtToken, 1,
            getTestPayload(1, ProjectResearchInfrastructureType.USED),
            "MOCK_KEY_RI_PROJECT_OTHER_RI");

        mockMvc.perform(MockMvcRequestBuilders.put(BASE_URL + "/{linkId}", 2, linkId)
                .content(objectMapper.writeValueAsString(
                    getTestPayload(1, ProjectResearchInfrastructureType.USED)))
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isNotFound());

        deleteLink(jwtToken, 1, linkId);
    }
}
