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
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.integration.BaseTest;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureDocumentDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureDocumentType;

// Seeded: research infrastructure 1 and document 5
@SpringBootTest
public class ResearchInfrastructureDocumentControllerTest extends BaseTest {

    private static final String BASE_URL =
        "http://localhost:8081/api/research-infrastructure/{researchInfrastructureId}/document";

    @Autowired
    private ObjectMapper objectMapper;


    private static ResearchInfrastructureDocumentDTO getTestPayload(
        ResearchInfrastructureDocumentType type) {
        return new ResearchInfrastructureDocumentDTO(5, null, type,
            List.of(new MultilingualContentDTO(1, "EN", "Test description", 1)));
    }

    private ResultActions addDocument(String jwtToken, ResearchInfrastructureDocumentDTO dto,
                                      String idempotencyKey) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.post(BASE_URL, 1)
            .content(objectMapper.writeValueAsString(dto))
            .contentType(MediaType.APPLICATION_JSON)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
            .header("Idempotency-Key", idempotencyKey));
    }

    @Test
    @WithMockUser(username = "test.researcher@test.com", password = "testResearcher")
    public void testAddDocumentWithoutResearchInfrastructureRole() throws Exception {
        addDocument(authenticateResearcherAndGetToken(),
            getTestPayload(ResearchInfrastructureDocumentType.GENERATED),
            "MOCK_KEY_RI_DOCUMENT_FORBIDDEN")
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testAddDocumentWithoutType() throws Exception {
        addDocument(authenticateAdminAndGetToken(), getTestPayload(null),
            "MOCK_KEY_RI_DOCUMENT_NO_TYPE")
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testAddReadUpdateAndDeleteDocument() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();
        var response = addDocument(jwtToken,
            getTestPayload(ResearchInfrastructureDocumentType.USED_IN_RESEARCH),
            "MOCK_KEY_RI_DOCUMENT_CREATE")
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        var linkId = objectMapper.readTree(response).get("id").asInt();

        mockMvc.perform(MockMvcRequestBuilders.put(BASE_URL + "/{linkId}", 1, linkId)
                .content(objectMapper.writeValueAsString(
                    getTestPayload(ResearchInfrastructureDocumentType.DESCRIBED_IN)))
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isNoContent());
        mockMvc.perform(MockMvcRequestBuilders.get(BASE_URL, 1))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.id == %d)].documentId", linkId).value(5))
            .andExpect(
                jsonPath("$[?(@.id == %d)].relationType", linkId).value("DESCRIBED_IN"));
        mockMvc.perform(MockMvcRequestBuilders.delete(BASE_URL + "/{linkId}", 1, linkId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isNoContent());
        mockMvc.perform(MockMvcRequestBuilders.get(BASE_URL, 1))
            .andExpect(jsonPath("$[?(@.id == %d)]", linkId).isEmpty());
    }
}
