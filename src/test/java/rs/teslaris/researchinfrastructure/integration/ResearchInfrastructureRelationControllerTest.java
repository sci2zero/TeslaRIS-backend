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
import rs.teslaris.core.integration.BaseTest;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureRelationDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureRelationType;

// Seeded: research infrastructure 1 (EQUIPMENT)
@SpringBootTest
public class ResearchInfrastructureRelationControllerTest extends BaseTest {

    private static final String RESEARCH_INFRASTRUCTURE_URL =
        "http://localhost:8081/api/research-infrastructure";

    private static final String BASE_URL =
        RESEARCH_INFRASTRUCTURE_URL + "/{researchInfrastructureId}/relation";

    @Autowired
    private ObjectMapper objectMapper;


    private static ResearchInfrastructureRelationDTO getTestPayload(
        ResearchInfrastructureRelationType type, Integer targetId) {
        var dto = new ResearchInfrastructureRelationDTO();
        dto.setRelationType(type);
        dto.setTargetResearchInfrastructureId(targetId);
        dto.setDateFrom(new FlexibleDateDTO(2022, null, null, null));
        dto.setRelationDescription(
            List.of(new MultilingualContentDTO(1, "EN", "Test relation", 1)));
        return dto;
    }

    private Integer addResearchInfrastructure(String jwtToken, ResearchInfrastructureKind kind,
                                              String idempotencyKey) throws Exception {
        var dto = new ResearchInfrastructureDTO();
        dto.setName(List.of(new MultilingualContentDTO(1, "EN", "Related resource", 1)));
        dto.setKind(kind);

        return readId(mockMvc.perform(MockMvcRequestBuilders.post(RESEARCH_INFRASTRUCTURE_URL)
            .content(objectMapper.writeValueAsString(dto))
            .contentType(MediaType.APPLICATION_JSON)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
            .header("Idempotency-Key", idempotencyKey)));
    }

    private ResultActions addRelation(String jwtToken, Integer sourceId,
                                      ResearchInfrastructureRelationDTO dto,
                                      String idempotencyKey) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.post(BASE_URL, sourceId)
            .content(objectMapper.writeValueAsString(dto))
            .contentType(MediaType.APPLICATION_JSON)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
            .header("Idempotency-Key", idempotencyKey));
    }

    private Integer readId(ResultActions result) throws Exception {
        var response = result.andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asInt();
    }

    @Test
    @WithMockUser(username = "test.researcher@test.com", password = "testResearcher")
    public void testAddRelationWithoutResearchInfrastructureRole() throws Exception {
        addRelation(authenticateResearcherAndGetToken(), 1,
            getTestPayload(ResearchInfrastructureRelationType.RELATED_TO, 2),
            "MOCK_KEY_RI_RELATION_FORBIDDEN")
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testRelationIsPubliclyVisibleFromBothSides() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();
        var facilityId = addResearchInfrastructure(jwtToken, ResearchInfrastructureKind.FACILITY,
            "MOCK_KEY_RI_RELATION_FACILITY");
        var relationId = readId(addRelation(jwtToken, 1,
            getTestPayload(ResearchInfrastructureRelationType.PART_OF, facilityId),
            "MOCK_KEY_RI_RELATION_CREATE"));

        mockMvc.perform(MockMvcRequestBuilders.get(BASE_URL, 1))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.id == %d)].incoming", relationId).value(false))
            .andExpect(jsonPath("$[?(@.id == %d)].relatedResearchInfrastructureId", relationId)
                .value(facilityId));
        mockMvc.perform(MockMvcRequestBuilders.get(BASE_URL, facilityId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].incoming").value(true))
            .andExpect(jsonPath("$[0].relatedResearchInfrastructureId").value(1));
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testAddPartOfCycle() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();
        var firstId = addResearchInfrastructure(jwtToken, ResearchInfrastructureKind.EQUIPMENT,
            "MOCK_KEY_RI_RELATION_CYCLE_FIRST");
        var secondId = addResearchInfrastructure(jwtToken, ResearchInfrastructureKind.EQUIPMENT,
            "MOCK_KEY_RI_RELATION_CYCLE_SECOND");
        readId(addRelation(jwtToken, firstId,
            getTestPayload(ResearchInfrastructureRelationType.PART_OF, secondId),
            "MOCK_KEY_RI_RELATION_CYCLE_FORWARD"));

        addRelation(jwtToken, secondId,
            getTestPayload(ResearchInfrastructureRelationType.PART_OF, firstId),
            "MOCK_KEY_RI_RELATION_CYCLE_BACK")
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testUpdateAndDeleteRelationOnlyFromSource() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();
        var targetId = addResearchInfrastructure(jwtToken, ResearchInfrastructureKind.EQUIPMENT,
            "MOCK_KEY_RI_RELATION_UPDATE_TARGET");
        var relationId = readId(addRelation(jwtToken, 1,
            getTestPayload(ResearchInfrastructureRelationType.RELATED_TO, targetId),
            "MOCK_KEY_RI_RELATION_TO_UPDATE"));

        mockMvc.perform(MockMvcRequestBuilders.put(BASE_URL + "/{relationId}", 1, relationId)
                .content(objectMapper.writeValueAsString(
                    getTestPayload(ResearchInfrastructureRelationType.REPLACES, targetId)))
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isNoContent());
        mockMvc.perform(
                MockMvcRequestBuilders.delete(BASE_URL + "/{relationId}", targetId, relationId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isNotFound());
        mockMvc.perform(MockMvcRequestBuilders.delete(BASE_URL + "/{relationId}", 1, relationId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isNoContent());
    }
}
