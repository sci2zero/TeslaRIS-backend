package rs.teslaris.researchinfrastructure.integration;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.integration.BaseTest;
import rs.teslaris.researchinfrastructure.dto.PersonResearchInfrastructureContributionDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureDTO;
import rs.teslaris.researchinfrastructure.model.PersonResearchInfrastructureContributionType;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;

// Seeded: research infrastructure 1 (EQUIPMENT, type 3 SEM); type 4 Laboratory is FACILITY;
// the researcher author2 is person 2
@SpringBootTest
public class ResearchInfrastructureControllerTest extends BaseTest {

    private static final String BASE_URL = "http://localhost:8081/api/research-infrastructure";

    @Autowired
    private ObjectMapper objectMapper;


    private static ResearchInfrastructureDTO getTestPayload(Set<Integer> typeIds) {
        var dto = new ResearchInfrastructureDTO();
        dto.setName(List.of(new MultilingualContentDTO(1, "EN", "Test microscope", 1)));
        dto.setKind(ResearchInfrastructureKind.EQUIPMENT);
        dto.setTypeIds(typeIds);
        return dto;
    }

    private static ResearchInfrastructureDTO getTestPayloadWithPerson(Integer personId) {
        var contribution = new PersonResearchInfrastructureContributionDTO();
        contribution.setPersonId(personId);
        contribution.setOrderNumber(1);
        contribution.setContributionType(PersonResearchInfrastructureContributionType.USER);
        contribution.setContributionDescription(List.of());
        contribution.setDisplayAffiliationStatement(List.of());

        var dto = getTestPayload(Set.of(3));
        dto.getPersons().add(contribution);
        return dto;
    }

    @Test
    public void testReadResearchInfrastructureIsPublic() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.get(BASE_URL + "/{researchInfrastructureId}", 1)
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.kind").value("EQUIPMENT"))
            .andExpect(jsonPath("$.typeIds", hasItem(3)));
    }

    @Test
    public void testSearchResearchInfrastructuresIsPublic() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.get(
                    BASE_URL + "/simple-search?tokens=microscope&kinds=EQUIPMENT&typeIds=3")
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "test.researcher@test.com", password = "testResearcher")
    public void testResearcherCanCreateResearchInfrastructure() throws Exception {
        String jwtToken = authenticateResearcherAndGetToken();

        mockMvc.perform(MockMvcRequestBuilders.post(BASE_URL)
                .content(objectMapper.writeValueAsString(getTestPayloadWithPerson(2)))
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
                .header("Idempotency-Key", "MOCK_KEY_RI_RESEARCHER_CREATE"))
            .andExpect(status().isCreated());
    }

    @Test
    @WithMockUser(username = "test.researcher@test.com", password = "testResearcher")
    public void testResearcherCannotCreateResearchInfrastructureWithoutThemselves()
        throws Exception {
        String jwtToken = authenticateResearcherAndGetToken();

        mockMvc.perform(MockMvcRequestBuilders.post(BASE_URL)
                .content(objectMapper.writeValueAsString(getTestPayloadWithPerson(1)))
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
                .header("Idempotency-Key", "MOCK_KEY_RI_RESEARCHER_CREATE_WITHOUT_SELF"))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testCreateResearchInfrastructure() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();

        mockMvc.perform(MockMvcRequestBuilders.post(BASE_URL)
                .content(objectMapper.writeValueAsString(getTestPayload(Set.of(3))))
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
                .header("Idempotency-Key", "MOCK_KEY_RI_CREATE"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").isNumber())
            .andExpect(jsonPath("$.approveStatus").value("APPROVED"));
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testCreateResearchInfrastructureWithTypeOfOtherKind() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();

        mockMvc.perform(MockMvcRequestBuilders.post(BASE_URL)
                .content(objectMapper.writeValueAsString(getTestPayload(Set.of(4))))
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
                .header("Idempotency-Key", "MOCK_KEY_RI_KIND_MISMATCH"))
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testUpdateResearchInfrastructure() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();

        mockMvc.perform(MockMvcRequestBuilders.put(BASE_URL + "/{researchInfrastructureId}", 1)
                .content(objectMapper.writeValueAsString(getTestPayload(Set.of(2, 3))))
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testAdminCanEditResearchInfrastructure() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();

        mockMvc.perform(
                MockMvcRequestBuilders.get(BASE_URL + "/{researchInfrastructureId}/can-edit", 1)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(content().string("true"));
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testDeleteFileOfAnotherResearchInfrastructure() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();

        mockMvc.perform(MockMvcRequestBuilders.delete(
                    BASE_URL + "/{researchInfrastructureId}/{documentFileId}", 1, 9999)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testDeleteResearchInfrastructure() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();

        var response = mockMvc.perform(MockMvcRequestBuilders.post(BASE_URL)
                .content(objectMapper.writeValueAsString(getTestPayload(Set.of(3))))
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
                .header("Idempotency-Key", "MOCK_KEY_RI_TO_DELETE"))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        var createdId = objectMapper.readTree(response).get("id").asInt();

        mockMvc.perform(
                MockMvcRequestBuilders.delete(BASE_URL + "/{researchInfrastructureId}", createdId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isNoContent());

        mockMvc.perform(
                MockMvcRequestBuilders.get(BASE_URL + "/{researchInfrastructureId}", createdId)
                    .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isNotFound());
    }
}
