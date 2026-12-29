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
import rs.teslaris.researchinfrastructure.dto.OrganisationUnitResearchInfrastructureContributionDTO;
import rs.teslaris.researchinfrastructure.model.OrganisationUnitResearchInfrastructureContributionType;

// Seeded: research infrastructures 1-3, organisation units 1 (editor's institution) and 2
@SpringBootTest
public class OrganisationUnitResearchInfrastructureContributionControllerTest extends BaseTest {

    private static final String BASE_URL =
        "http://localhost:8081/api/research-infrastructure/{researchInfrastructureId}" +
            "/organisation-unit-contribution";

    @Autowired
    private ObjectMapper objectMapper;


    private static OrganisationUnitResearchInfrastructureContributionDTO getTestPayload(
        Integer organisationUnitId, OrganisationUnitResearchInfrastructureContributionType type) {
        var dto = new OrganisationUnitResearchInfrastructureContributionDTO();
        dto.setOrganisationUnitId(organisationUnitId);
        dto.setOrderNumber(1);
        dto.setContributionType(type);
        dto.setContributionDescription(
            List.of(new MultilingualContentDTO(1, "EN", "Hosts the instrument", 1)));
        dto.setDateFrom(new FlexibleDateDTO(2016, 1, 1, null));
        dto.setDateTo(new FlexibleDateDTO(2018, 12, 31, null));
        return dto;
    }

    private ResultActions addContribution(String jwtToken, Integer researchInfrastructureId,
                                          OrganisationUnitResearchInfrastructureContributionDTO dto,
                                          String idempotencyKey) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.post(BASE_URL, researchInfrastructureId)
            .content(objectMapper.writeValueAsString(dto))
            .contentType(MediaType.APPLICATION_JSON)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
            .header("Idempotency-Key", idempotencyKey));
    }

    private Integer addContributionAndGetId(
        String jwtToken, Integer researchInfrastructureId,
        OrganisationUnitResearchInfrastructureContributionDTO dto, String idempotencyKey)
        throws Exception {
        var response = addContribution(jwtToken, researchInfrastructureId, dto, idempotencyKey)
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asInt();
    }

    private void deleteContribution(String jwtToken, Integer researchInfrastructureId,
                                    Integer contributionId) throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.delete(BASE_URL + "/{contributionId}",
                    researchInfrastructureId, contributionId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(username = "test.researcher@test.com", password = "testResearcher")
    public void testAddContributionWithoutResearchInfrastructureRole() throws Exception {
        addContribution(authenticateResearcherAndGetToken(), 1,
            getTestPayload(1, OrganisationUnitResearchInfrastructureContributionType.OWNER),
            "MOCK_KEY_RI_OU_CONTRIBUTION_FORBIDDEN")
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testAddContributionWithoutType() throws Exception {
        addContribution(authenticateAdminAndGetToken(), 1, getTestPayload(1, null),
            "MOCK_KEY_RI_OU_CONTRIBUTION_NO_TYPE")
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testAddContributionWithoutOrganisation() throws Exception {
        addContribution(authenticateAdminAndGetToken(), 1,
            getTestPayload(null, OrganisationUnitResearchInfrastructureContributionType.HOST),
            "MOCK_KEY_RI_OU_CONTRIBUTION_NO_ORGANISATION")
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testAddContributionEndingBeforeItStarts() throws Exception {
        var dto = getTestPayload(1, OrganisationUnitResearchInfrastructureContributionType.HOST);
        dto.setDateFrom(new FlexibleDateDTO(2020, 1, 1, null));
        dto.setDateTo(new FlexibleDateDTO(2019, 1, 1, null));

        addContribution(authenticateAdminAndGetToken(), 1, dto,
            "MOCK_KEY_RI_OU_CONTRIBUTION_BAD_DATES")
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testAddReadUpdateAndDeleteContribution() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();
        var contributionId = addContributionAndGetId(jwtToken, 1,
            getTestPayload(1, OrganisationUnitResearchInfrastructureContributionType.OWNER),
            "MOCK_KEY_RI_OU_CONTRIBUTION_CREATE");

        mockMvc.perform(MockMvcRequestBuilders.get(BASE_URL, 1))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.id == %d)].organisationUnitId", contributionId).value(1))
            .andExpect(jsonPath("$[?(@.id == %d)].contributionType", contributionId)
                .value("OWNER"));

        mockMvc.perform(MockMvcRequestBuilders.put(BASE_URL + "/{contributionId}", 1,
                    contributionId)
                .content(objectMapper.writeValueAsString(getTestPayload(1,
                    OrganisationUnitResearchInfrastructureContributionType.MAINTAINER)))
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isNoContent());
        mockMvc.perform(MockMvcRequestBuilders.get(BASE_URL, 1))
            .andExpect(jsonPath("$[?(@.id == %d)].contributionType", contributionId)
                .value("MAINTAINER"));

        deleteContribution(jwtToken, 1, contributionId);
        mockMvc.perform(MockMvcRequestBuilders.get(BASE_URL, 1))
            .andExpect(jsonPath("$[?(@.id == %d)]", contributionId).isEmpty());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testUpdateContributionThroughAnotherResearchInfrastructure() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();
        var contributionId = addContributionAndGetId(jwtToken, 1,
            getTestPayload(1, OrganisationUnitResearchInfrastructureContributionType.HOST),
            "MOCK_KEY_RI_OU_CONTRIBUTION_OTHER_RI");

        mockMvc.perform(MockMvcRequestBuilders.put(BASE_URL + "/{contributionId}", 2,
                    contributionId)
                .content(objectMapper.writeValueAsString(
                    getTestPayload(1, OrganisationUnitResearchInfrastructureContributionType.HOST)))
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isNotFound());

        deleteContribution(jwtToken, 1, contributionId);
    }

    @Test
    @WithMockUser(username = "test.editor@test.com", password = "testEditor")
    public void testInstitutionalEditorCanEditOnceInstitutionIsAdded() throws Exception {
        String editorToken = authenticateInstitutionalEditorAndGetToken();
        var editorPayload =
            getTestPayload(2, OrganisationUnitResearchInfrastructureContributionType.HOST);

        addContribution(editorToken, 3, editorPayload,
            "MOCK_KEY_RI_OU_CONTRIBUTION_EDITOR_BEFORE")
            .andExpect(status().isForbidden());

        String adminToken = authenticateAdminAndGetToken();
        var ownerId = addContributionAndGetId(adminToken, 3,
            getTestPayload(1, OrganisationUnitResearchInfrastructureContributionType.OWNER),
            "MOCK_KEY_RI_OU_CONTRIBUTION_EDITOR_OWNER");

        var hostId = addContributionAndGetId(editorToken, 3, editorPayload,
            "MOCK_KEY_RI_OU_CONTRIBUTION_EDITOR_AFTER");

        deleteContribution(adminToken, 3, hostId);
        deleteContribution(adminToken, 3, ownerId);
    }
}
