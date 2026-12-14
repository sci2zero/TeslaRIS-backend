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
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.integration.BaseTest;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureTypeDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;

// Seeded types: 1 Microscope <- 2 Electron microscope <- 3 SEM (EQUIPMENT),
// 4 Laboratory (FACILITY), 5 Material analysis (SERVICE)
@SpringBootTest
public class ResearchInfrastructureTypeControllerTest extends BaseTest {

    private static final String BASE_URL = "http://localhost:8081/api/research-infrastructure-type";

    @Autowired
    private ObjectMapper objectMapper;


    private static ResearchInfrastructureTypeDTO getTestPayload(String code,
                                                                ResearchInfrastructureKind kind,
                                                                Integer superTypeId) {
        var dto = new ResearchInfrastructureTypeDTO();
        dto.setCode(code);
        dto.setName(List.of(new MultilingualContentDTO(1, "EN", "Test type", 1)));
        dto.setKind(kind);
        dto.setSuperResearchInfrastructureTypeId(superTypeId);
        return dto;
    }

    @Test
    public void testSearchTypesIsPublic() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.get(
                    BASE_URL + "/search?tokens=microscope&lang=en&kind=EQUIPMENT")
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].kind").value("EQUIPMENT"));
    }

    @Test
    public void testReadType() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.get(BASE_URL + "/{typeId}", 2)
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("ELECTRON_MICROSCOPE"))
            .andExpect(jsonPath("$.superResearchInfrastructureTypeId").value(1));
    }

    @Test
    public void testGetTopLevelTypesOfKind() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.get(BASE_URL + "/children/{parentId}?kind=FACILITY",
                    0)
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.id == 4)]").exists())
            .andExpect(jsonPath("$[?(@.id == 1)]").doesNotExist());
    }

    @Test
    public void testGetChildTypes() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.get(BASE_URL + "/children/{parentId}", 1)
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.id == 2)]").exists())
            .andExpect(jsonPath("$[?(@.id == 3)]").doesNotExist());
    }

    @Test
    public void testCreateTypeRequiresPrivilege() throws Exception {
        String jwtToken = authenticateInstitutionalEditorAndGetToken();

        mockMvc.perform(MockMvcRequestBuilders.post(BASE_URL)
                .content(objectMapper.writeValueAsString(
                    getTestPayload("FORBIDDEN", ResearchInfrastructureKind.EQUIPMENT, null)))
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
                .header("Idempotency-Key", "MOCK_KEY_RI_TYPE_FORBIDDEN"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testCreateType() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();

        mockMvc.perform(MockMvcRequestBuilders.post(BASE_URL)
                .content(objectMapper.writeValueAsString(
                    getTestPayload("OPTICAL_MICROSCOPE", ResearchInfrastructureKind.EQUIPMENT,
                        1)))
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
                .header("Idempotency-Key", "MOCK_KEY_RI_TYPE_CREATE"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.code").value("OPTICAL_MICROSCOPE"))
            .andExpect(jsonPath("$.superResearchInfrastructureTypeId").value(1));
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testCreateTypeWithTakenCodeInSameScheme() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();

        mockMvc.perform(MockMvcRequestBuilders.post(BASE_URL)
                .content(objectMapper.writeValueAsString(
                    getTestPayload("microscope", ResearchInfrastructureKind.EQUIPMENT, null)))
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
                .header("Idempotency-Key", "MOCK_KEY_RI_TYPE_TAKEN_CODE"))
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testCreateTypeUnderParentOfOtherKind() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();

        mockMvc.perform(MockMvcRequestBuilders.post(BASE_URL)
                .content(objectMapper.writeValueAsString(
                    getTestPayload("CLEANROOM_DEVICE", ResearchInfrastructureKind.EQUIPMENT, 4)))
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
                .header("Idempotency-Key", "MOCK_KEY_RI_TYPE_KIND_MISMATCH"))
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testUpdateTypeIntoCycle() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();

        mockMvc.perform(MockMvcRequestBuilders.put(BASE_URL + "/{typeId}", 1)
                .content(objectMapper.writeValueAsString(
                    getTestPayload("MICROSCOPE", ResearchInfrastructureKind.EQUIPMENT, 3)))
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testUpdateTypeAsItsOwnParent() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();

        mockMvc.perform(MockMvcRequestBuilders.put(BASE_URL + "/{typeId}", 1)
                .content(objectMapper.writeValueAsString(
                    getTestPayload("MICROSCOPE", ResearchInfrastructureKind.EQUIPMENT, 1)))
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isConflict());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testDeleteTypeWithChildren() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();

        mockMvc.perform(MockMvcRequestBuilders.delete(BASE_URL + "/{typeId}", 1)
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isConflict());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testDeleteLeafType() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();

        var response = mockMvc.perform(MockMvcRequestBuilders.post(BASE_URL)
                .content(objectMapper.writeValueAsString(
                    getTestPayload("TO_BE_DELETED", ResearchInfrastructureKind.SERVICE, null)))
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
                .header("Idempotency-Key", "MOCK_KEY_RI_TYPE_TO_DELETE"))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        var createdId = objectMapper.readTree(response).get("id").asInt();

        mockMvc.perform(MockMvcRequestBuilders.delete(BASE_URL + "/{typeId}", createdId)
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isNoContent());

        mockMvc.perform(MockMvcRequestBuilders.get(BASE_URL + "/{typeId}", createdId)
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isNotFound());
    }
}
