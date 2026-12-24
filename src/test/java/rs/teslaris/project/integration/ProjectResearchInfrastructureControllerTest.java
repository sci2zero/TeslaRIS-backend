package rs.teslaris.project.integration;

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
import rs.teslaris.core.dto.commontypes.MonetaryAmountDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.funding.FundingPartDTO;
import rs.teslaris.core.dto.project.PersonProjectContributionDTO;
import rs.teslaris.core.dto.project.ProjectResearchInfrastructureDTO;
import rs.teslaris.core.integration.BaseTest;
import rs.teslaris.core.model.project.PersonProjectContributionType;
import rs.teslaris.core.model.project.ProjectResearchInfrastructureType;

// Seeded: research infrastructures 1-3, projects 1-3, fundings 1 and 3 of project 1, 2 of
// project 2; the researcher (person 2) has no role on projects 2 and 3 or on any infrastructure.
@SpringBootTest
public class ProjectResearchInfrastructureControllerTest extends BaseTest {

    private static final String BASE_URL =
        "http://localhost:8081/api/project/{projectId}/research-infrastructure";

    private static final String INFRASTRUCTURE_SIDE_URL =
        "http://localhost:8081/api/research-infrastructure/{researchInfrastructureId}/project";

    @Autowired
    private ObjectMapper objectMapper;


    private static ProjectResearchInfrastructureDTO getTestPayload(
        Integer projectId, Integer researchInfrastructureId,
        ProjectResearchInfrastructureType type) {
        var dto = new ProjectResearchInfrastructureDTO();
        dto.setProjectId(projectId);
        dto.setResearchInfrastructureId(researchInfrastructureId);
        dto.setRelationType(type);
        dto.setDateFrom(new FlexibleDateDTO(2023, 2, null, null));
        dto.setDateTo(new FlexibleDateDTO(2024, null, null, null));
        dto.setRelationDescription(
            List.of(new MultilingualContentDTO(1, "EN", "Used for measurements", 1)));
        return dto;
    }

    private ResultActions addLink(String jwtToken, Integer projectId,
                                  ProjectResearchInfrastructureDTO dto, String idempotencyKey)
        throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.post(BASE_URL, projectId)
            .content(objectMapper.writeValueAsString(dto))
            .contentType(MediaType.APPLICATION_JSON)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
            .header("Idempotency-Key", idempotencyKey));
    }

    private Integer addLinkAndGetId(String jwtToken, Integer projectId,
                                    ProjectResearchInfrastructureDTO dto, String idempotencyKey)
        throws Exception {
        var response = addLink(jwtToken, projectId, dto, idempotencyKey)
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asInt();
    }

    private ResultActions updateLink(String jwtToken, Integer projectId, Integer linkId,
                                     ProjectResearchInfrastructureDTO dto) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.put(BASE_URL + "/{linkId}", projectId, linkId)
            .content(objectMapper.writeValueAsString(dto))
            .contentType(MediaType.APPLICATION_JSON)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken));
    }

    private void deleteLink(String jwtToken, Integer projectId, Integer linkId)
        throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.delete(BASE_URL + "/{linkId}", projectId, linkId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isNoContent());
    }

    // A free part of the given funding; seeded parts are changed by other tests.
    private Integer createFundingPart(String jwtToken, Integer fundingId, String idempotencyKey)
        throws Exception {
        var dto = new FundingPartDTO();
        dto.setFundingId(fundingId);
        dto.setDescription(List.of(new MultilingualContentDTO(1, "EN", "Access fee", 1)));
        var amount = new MonetaryAmountDTO();
        amount.setAmount(1200);
        amount.setCurrencyId(1);
        dto.setAmount(amount);

        var response = mockMvc.perform(
                MockMvcRequestBuilders.post("http://localhost:8081/api/funding-part")
                    .content(objectMapper.writeValueAsString(dto))
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
                    .header("Idempotency-Key", idempotencyKey))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asInt();
    }

    private Integer addResearcherToProject(String jwtToken, Integer projectId,
                                           String idempotencyKey) throws Exception {
        var contribution = new PersonProjectContributionDTO();
        contribution.setPersonId(2);
        contribution.setOrderNumber(10);
        contribution.setContributionType(PersonProjectContributionType.TEAM_MEMBER);
        contribution.setContributionDescription(
            List.of(new MultilingualContentDTO(1, "EN", "Measurements", 1)));
        contribution.setDisplayAffiliationStatement(
            List.of(new MultilingualContentDTO(1, "EN", "Faculty of Sciences", 1)));

        var response = mockMvc.perform(MockMvcRequestBuilders.post(
                    "http://localhost:8081/api/project/{projectId}/add-person", projectId)
                .content(objectMapper.writeValueAsString(contribution))
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
                .header("Idempotency-Key", idempotencyKey))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asInt();
    }

    private ResultActions readAvailableFundingParts(String jwtToken, Integer projectId,
                                                    Integer linkId) throws Exception {
        var request = MockMvcRequestBuilders.get(BASE_URL + "/funding-parts", projectId)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken);
        if (linkId != null) {
            request.param("linkId", linkId.toString());
        }
        return mockMvc.perform(request);
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testAddReadUpdateAndDeleteLink() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();
        var linkId = addLinkAndGetId(jwtToken, 1,
            getTestPayload(1, 1, ProjectResearchInfrastructureType.USED),
            "MOCK_KEY_PROJECT_RI_CREATE");

        mockMvc.perform(MockMvcRequestBuilders.get(BASE_URL, 1))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.id == %d)].researchInfrastructureId", linkId).value(1))
            .andExpect(jsonPath("$[?(@.id == %d)].researchInfrastructureName", linkId)
                .isNotEmpty())
            .andExpect(jsonPath("$[?(@.id == %d)].researchInfrastructureKind", linkId)
                .isNotEmpty())
            .andExpect(jsonPath("$[?(@.id == %d)].relationType", linkId).value("USED"))
            .andExpect(jsonPath("$[?(@.id == %d)].dateFrom.month", linkId).value(2));

        updateLink(jwtToken, 1, linkId,
            getTestPayload(1, 2, ProjectResearchInfrastructureType.DEVELOPED_IN_PROJECT))
            .andExpect(status().isNoContent());
        mockMvc.perform(MockMvcRequestBuilders.get(BASE_URL, 1))
            .andExpect(jsonPath("$[?(@.id == %d)].researchInfrastructureId", linkId).value(2))
            .andExpect(jsonPath("$[?(@.id == %d)].relationType", linkId)
                .value("DEVELOPED_IN_PROJECT"));

        deleteLink(jwtToken, 1, linkId);
        mockMvc.perform(MockMvcRequestBuilders.get(BASE_URL, 1))
            .andExpect(jsonPath("$[?(@.id == %d)]", linkId).isEmpty());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testLinkIsSameRecordOnBothSides() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();
        var linkId = addLinkAndGetId(jwtToken, 1,
            getTestPayload(1, 3, ProjectResearchInfrastructureType.PROVIDED_FOR_USE),
            "MOCK_KEY_PROJECT_RI_BOTH_SIDES");

        mockMvc.perform(MockMvcRequestBuilders.get(INFRASTRUCTURE_SIDE_URL, 3))
            .andExpect(jsonPath("$[?(@.id == %d)].projectId", linkId).value(1))
            .andExpect(jsonPath("$[?(@.id == %d)].relationType", linkId)
                .value("PROVIDED_FOR_USE"))
            .andExpect(jsonPath("$[?(@.id == %d)].researchInfrastructureName", linkId)
                .isNotEmpty());

        var infrastructureSideUpdate =
            getTestPayload(1, null, ProjectResearchInfrastructureType.USED);
        mockMvc.perform(MockMvcRequestBuilders.put(INFRASTRUCTURE_SIDE_URL + "/{linkId}", 3,
                    linkId)
                .content(objectMapper.writeValueAsString(infrastructureSideUpdate))
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isNoContent());
        mockMvc.perform(MockMvcRequestBuilders.get(BASE_URL, 1))
            .andExpect(jsonPath("$[?(@.id == %d)].relationType", linkId).value("USED"));

        deleteLink(jwtToken, 1, linkId);
        mockMvc.perform(MockMvcRequestBuilders.get(INFRASTRUCTURE_SIDE_URL, 3))
            .andExpect(jsonPath("$[?(@.id == %d)]", linkId).isEmpty());
    }

    @Test
    @WithMockUser(username = "test.researcher@test.com", password = "testResearcher")
    public void testResearcherOfProjectCanLinkInfrastructureWithoutRoleOnIt() throws Exception {
        var contributionId = addResearcherToProject(authenticateAdminAndGetToken(), 3,
            "MOCK_KEY_PROJECT_RI_RESEARCHER_MEMBER");

        String jwtToken = authenticateResearcherAndGetToken();
        var linkId = addLinkAndGetId(jwtToken, 3,
            getTestPayload(3, 1, ProjectResearchInfrastructureType.USED),
            "MOCK_KEY_PROJECT_RI_RESEARCHER");
        deleteLink(jwtToken, 3, linkId);

        String adminToken = authenticateAdminAndGetToken();
        mockMvc.perform(MockMvcRequestBuilders.delete(
                    "http://localhost:8081/api/project/{projectId}/remove-person/{contributionId}",
                    3, contributionId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
            .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(username = "test.researcher@test.com", password = "testResearcher")
    public void testAddLinkToProjectWithoutProjectRole() throws Exception {
        addLink(authenticateResearcherAndGetToken(), 2,
            getTestPayload(2, 1, ProjectResearchInfrastructureType.USED),
            "MOCK_KEY_PROJECT_RI_FORBIDDEN")
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testAddLinkWithoutTypeOrInfrastructure() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();

        addLink(jwtToken, 1, getTestPayload(1, 1, null), "MOCK_KEY_PROJECT_RI_NO_TYPE")
            .andExpect(status().isBadRequest());
        addLink(jwtToken, 1, getTestPayload(1, null, ProjectResearchInfrastructureType.USED),
            "MOCK_KEY_PROJECT_RI_NO_RI")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("researchInfrastructureRequiredMessage"));
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testAddLinkEndingBeforeItStarts() throws Exception {
        var dto = getTestPayload(1, 1, ProjectResearchInfrastructureType.USED);
        dto.setDateFrom(new FlexibleDateDTO(2020, null, null, null));
        dto.setDateTo(new FlexibleDateDTO(2019, null, null, null));

        addLink(authenticateAdminAndGetToken(), 1, dto, "MOCK_KEY_PROJECT_RI_BAD_DATES")
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testAddLinkToMissingInfrastructureOrProject() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();

        addLink(jwtToken, 1, getTestPayload(1, 999, ProjectResearchInfrastructureType.USED),
            "MOCK_KEY_PROJECT_RI_MISSING_RI")
            .andExpect(status().isNotFound());
        addLink(jwtToken, 999, getTestPayload(999, 1, ProjectResearchInfrastructureType.USED),
            "MOCK_KEY_PROJECT_RI_MISSING_PROJECT")
            .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testChangeLinkThroughAnotherProject() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();
        var linkId = addLinkAndGetId(jwtToken, 1,
            getTestPayload(1, 1, ProjectResearchInfrastructureType.USED),
            "MOCK_KEY_PROJECT_RI_OTHER_PROJECT");

        updateLink(jwtToken, 2, linkId,
            getTestPayload(2, 1, ProjectResearchInfrastructureType.USED))
            .andExpect(status().isNotFound());
        mockMvc.perform(MockMvcRequestBuilders.delete(BASE_URL + "/{linkId}", 2, linkId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isNotFound());

        deleteLink(jwtToken, 1, linkId);
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testLinkProviderAndFundingPart() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();
        var fundingPartId = createFundingPart(jwtToken, 1, "MOCK_KEY_PROJECT_RI_PART_FREE");

        readAvailableFundingParts(jwtToken, 1, null)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.id == %d)]", fundingPartId).isNotEmpty());

        var dto = getTestPayload(1, 1, ProjectResearchInfrastructureType.PROVIDED_FOR_USE);
        dto.setProvidedById(1);
        dto.setFundingPartIds(List.of(fundingPartId));
        var linkId = addLinkAndGetId(jwtToken, 1, dto, "MOCK_KEY_PROJECT_RI_PART_LINK");

        mockMvc.perform(MockMvcRequestBuilders.get(BASE_URL, 1))
            .andExpect(jsonPath("$[?(@.id == %d)].providedById", linkId).value(1))
            .andExpect(jsonPath("$[?(@.id == %d)].fundingParts[0].id", linkId)
                .value(fundingPartId));

        readAvailableFundingParts(jwtToken, 1, null)
            .andExpect(jsonPath("$[?(@.id == %d)]", fundingPartId).isEmpty());
        readAvailableFundingParts(jwtToken, 1, linkId)
            .andExpect(jsonPath("$[?(@.id == %d)]", fundingPartId).isNotEmpty());

        deleteLink(jwtToken, 1, linkId);
        readAvailableFundingParts(jwtToken, 1, null)
            .andExpect(jsonPath("$[?(@.id == %d)]", fundingPartId).isNotEmpty());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testAddLinkWithFundingPartOfAnotherProject() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();
        var fundingPartId = createFundingPart(jwtToken, 2, "MOCK_KEY_PROJECT_RI_PART_OTHER");

        var dto = getTestPayload(1, 1, ProjectResearchInfrastructureType.USED);
        dto.setFundingPartIds(List.of(fundingPartId));

        addLink(jwtToken, 1, dto, "MOCK_KEY_PROJECT_RI_PART_OTHER_LINK")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("fundingPartNotFromProjectMessage"));
    }

    @Test
    @WithMockUser(username = "test.researcher@test.com", password = "testResearcher")
    public void testReadAvailableFundingPartsWithoutProjectRole() throws Exception {
        readAvailableFundingParts(authenticateResearcherAndGetToken(), 2, null)
            .andExpect(status().isForbidden());
    }
}
