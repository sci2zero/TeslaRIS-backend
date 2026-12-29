package rs.teslaris.researchinfrastructure.integration;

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
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.integration.BaseTest;
import rs.teslaris.researchinfrastructure.dto.PersonResearchInfrastructureContributionDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureDTO;
import rs.teslaris.researchinfrastructure.model.PersonResearchInfrastructureContributionType;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;

// Seeded: research infrastructure 1 (EQUIPMENT), type 3, person 1
@SpringBootTest
public class PersonResearchInfrastructureControllerTest extends BaseTest {

    private static final String PERSON_URL =
        "http://localhost:8081/api/person/{personId}/research-infrastructure-contribution";

    private static final String RESEARCH_INFRASTRUCTURE_URL =
        "http://localhost:8081/api/research-infrastructure";

    private static final String CONTRIBUTION_URL =
        RESEARCH_INFRASTRUCTURE_URL + "/{researchInfrastructureId}/person-contribution";

    @Autowired
    private ObjectMapper objectMapper;


    private static PersonResearchInfrastructureContributionDTO getTestPayload(
        PersonResearchInfrastructureContributionType type) {
        var dto = new PersonResearchInfrastructureContributionDTO();
        dto.setPersonId(1);
        dto.setOrderNumber(1);
        dto.setContributionType(type);
        dto.setContributionDescription(List.of());
        dto.setDisplayAffiliationStatement(List.of());
        dto.setDateFrom(new FlexibleDateDTO(2016, 1, 1, null));
        dto.setDateTo(new FlexibleDateDTO(2018, 12, 31, null));
        return dto;
    }

    private Integer addContributionAndGetId(String jwtToken, Integer researchInfrastructureId,
                                            String idempotencyKey) throws Exception {
        var response = mockMvc.perform(
                MockMvcRequestBuilders.post(CONTRIBUTION_URL, researchInfrastructureId)
                    .content(objectMapper.writeValueAsString(
                        getTestPayload(PersonResearchInfrastructureContributionType.OPERATOR)))
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
                    .header("Idempotency-Key", idempotencyKey))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asInt();
    }

    @Test
    public void testReadContributionsOfPersonIsPublic() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.get(PERSON_URL, 1))
            .andExpect(status().isOk());
    }

    @Test
    public void testReadContributionsOfNonExistentPerson() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.get(PERSON_URL, 99999))
            .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testContributionChangesAreVisibleOnPersonSide() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();
        var contributionId =
            addContributionAndGetId(jwtToken, 1, "MOCK_KEY_RI_PERSON_SIDE_CREATE");

        mockMvc.perform(MockMvcRequestBuilders.get(PERSON_URL, 1))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.id == %d)].contributionType", contributionId)
                .value("OPERATOR"))
            .andExpect(jsonPath("$[?(@.id == %d)].researchInfrastructureId", contributionId)
                .value(1))
            .andExpect(jsonPath("$[?(@.id == %d)].researchInfrastructureKind", contributionId)
                .value("EQUIPMENT"))
            .andExpect(jsonPath("$[?(@.id == %d)].researchInfrastructureName", contributionId)
                .isNotEmpty());

        mockMvc.perform(MockMvcRequestBuilders.put(CONTRIBUTION_URL + "/{contributionId}", 1,
                    contributionId)
                .content(objectMapper.writeValueAsString(
                    getTestPayload(PersonResearchInfrastructureContributionType.TRAINER)))
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isNoContent());
        mockMvc.perform(MockMvcRequestBuilders.get(PERSON_URL, 1))
            .andExpect(jsonPath("$[?(@.id == %d)].contributionType", contributionId)
                .value("TRAINER"));

        mockMvc.perform(MockMvcRequestBuilders.delete(CONTRIBUTION_URL + "/{contributionId}", 1,
                    contributionId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isNoContent());
        mockMvc.perform(MockMvcRequestBuilders.get(PERSON_URL, 1))
            .andExpect(jsonPath("$[?(@.id == %d)]", contributionId).isEmpty());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testContributionsOfDeletedResearchInfrastructureAreHidden() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();

        var researchInfrastructure = new ResearchInfrastructureDTO();
        researchInfrastructure.setName(
            List.of(new MultilingualContentDTO(1, "EN", "Person side microscope", 1)));
        researchInfrastructure.setKind(ResearchInfrastructureKind.EQUIPMENT);
        researchInfrastructure.setTypeIds(Set.of(3));
        var response = mockMvc.perform(MockMvcRequestBuilders.post(RESEARCH_INFRASTRUCTURE_URL)
                .content(objectMapper.writeValueAsString(researchInfrastructure))
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
                .header("Idempotency-Key", "MOCK_KEY_RI_PERSON_SIDE_RI"))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        var researchInfrastructureId = objectMapper.readTree(response).get("id").asInt();

        var contributionId = addContributionAndGetId(jwtToken, researchInfrastructureId,
            "MOCK_KEY_RI_PERSON_SIDE_DELETED_RI");
        mockMvc.perform(MockMvcRequestBuilders.get(PERSON_URL, 1))
            .andExpect(jsonPath("$[?(@.id == %d)]", contributionId).isNotEmpty());

        mockMvc.perform(MockMvcRequestBuilders.delete(
                    RESEARCH_INFRASTRUCTURE_URL + "/{researchInfrastructureId}",
                    researchInfrastructureId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isNoContent());
        mockMvc.perform(MockMvcRequestBuilders.get(PERSON_URL, 1))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.id == %d)]", contributionId).isEmpty());
    }
}
