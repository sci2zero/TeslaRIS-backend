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
public class DocumentResearchInfrastructureControllerTest extends BaseTest {

    private static final String BASE_URL =
        "http://localhost:8081/api/document/{documentId}/research-infrastructure";

    @Autowired
    private ObjectMapper objectMapper;


    private static ResearchInfrastructureDocumentDTO getTestPayload(
        Integer researchInfrastructureId, ResearchInfrastructureDocumentType type) {
        return new ResearchInfrastructureDocumentDTO(5, researchInfrastructureId, type,
            List.of(new MultilingualContentDTO(1, "EN", "Test description", 1)));
    }

    private ResultActions addResearchInfrastructure(String jwtToken,
                                                    ResearchInfrastructureDocumentDTO dto,
                                                    String idempotencyKey) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.post(BASE_URL, 5)
            .content(objectMapper.writeValueAsString(dto))
            .contentType(MediaType.APPLICATION_JSON)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
            .header("Idempotency-Key", idempotencyKey));
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testAddWithoutResearchInfrastructure() throws Exception {
        addResearchInfrastructure(authenticateAdminAndGetToken(),
            getTestPayload(null, ResearchInfrastructureDocumentType.GENERATED),
            "MOCK_KEY_DOCUMENT_RI_NO_RI")
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testAddReadUpdateAndDeleteResearchInfrastructure() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();
        var response = addResearchInfrastructure(jwtToken,
            getTestPayload(1, ResearchInfrastructureDocumentType.USED_IN_RESEARCH),
            "MOCK_KEY_DOCUMENT_RI_CREATE")
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        var linkId = objectMapper.readTree(response).get("id").asInt();

        mockMvc.perform(MockMvcRequestBuilders.put(BASE_URL + "/{linkId}", 5, linkId)
                .content(objectMapper.writeValueAsString(
                    getTestPayload(1, ResearchInfrastructureDocumentType.DESCRIBED_IN)))
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isNoContent());
        mockMvc.perform(MockMvcRequestBuilders.get(BASE_URL, 5))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.id == %d)].researchInfrastructureId", linkId).value(1))
            .andExpect(
                jsonPath("$[?(@.id == %d)].relationType", linkId).value("DESCRIBED_IN"));
        mockMvc.perform(MockMvcRequestBuilders.delete(BASE_URL + "/{linkId}", 5, linkId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isNoContent());
        mockMvc.perform(MockMvcRequestBuilders.get(BASE_URL, 5))
            .andExpect(jsonPath("$[?(@.id == %d)]", linkId).isEmpty());
    }
}
