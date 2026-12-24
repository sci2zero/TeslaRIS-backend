package rs.teslaris.researchinfrastructure.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.integration.BaseTest;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureSkillDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureTypeDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureSkillLevel;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureSkillType;

// Seeded: types 1 microscope > 2 electron microscope > 3 SEM; infrastructure 1 is a SEM and
// 2 a microscope. Person 1 is employed at the editor's institution; the researcher is person 2,
// employed nowhere and without a role on any infrastructure.
@SpringBootTest
public class ResearchInfrastructureSkillControllerTest extends BaseTest {

    private static final String BASE_URL =
        "http://localhost:8081/api/person/{personId}/research-infrastructure-skill";

    @Autowired
    private ObjectMapper objectMapper;


    private static ResearchInfrastructureSkillDTO getTestPayload(
        ResearchInfrastructureSkillType skillType, Integer researchInfrastructureId,
        Integer typeId) {
        var dto = new ResearchInfrastructureSkillDTO();
        dto.setSkillType(skillType);
        dto.setSkillLevel(ResearchInfrastructureSkillLevel.INTERMEDIATE);
        dto.setResearchInfrastructureId(researchInfrastructureId);
        dto.setResearchInfrastructureTypeId(typeId);
        dto.setDescription(List.of(new MultilingualContentDTO(1, "EN", "Daily imaging", 1)));
        return dto;
    }

    private ResultActions addSkill(String jwtToken, Integer personId,
                                   ResearchInfrastructureSkillDTO dto, String idempotencyKey)
        throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.post(BASE_URL, personId)
            .content(objectMapper.writeValueAsString(dto))
            .contentType(MediaType.APPLICATION_JSON)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
            .header("Idempotency-Key", idempotencyKey));
    }

    private Integer addSkillAndGetId(String jwtToken, Integer personId,
                                     ResearchInfrastructureSkillDTO dto, String idempotencyKey)
        throws Exception {
        var response = addSkill(jwtToken, personId, dto, idempotencyKey)
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asInt();
    }

    private ResultActions updateSkill(String jwtToken, Integer personId, Integer skillId,
                                      ResearchInfrastructureSkillDTO dto) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.put(BASE_URL + "/{skillId}", personId,
                skillId)
            .content(objectMapper.writeValueAsString(dto))
            .contentType(MediaType.APPLICATION_JSON)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken));
    }

    private ResultActions deleteSkill(String jwtToken, Integer personId, Integer skillId)
        throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.delete(BASE_URL + "/{skillId}", personId,
                skillId)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken));
    }

    private int countExpertisesOrSkills(Integer personId) throws Exception {
        var response = mockMvc.perform(
                MockMvcRequestBuilders.get("http://localhost:8081/api/person/{personId}",
                    personId))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("expertisesOrSkills").size();
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testAdminManagesSkillAndItStaysOutOfExpertisesOrSkills() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();
        var expertisesOrSkillsBefore = countExpertisesOrSkills(1);

        var skillId = addSkillAndGetId(jwtToken, 1,
            getTestPayload(ResearchInfrastructureSkillType.OPERATION, 1, 2),
            "MOCK_KEY_RI_SKILL_ADMIN");

        mockMvc.perform(MockMvcRequestBuilders.get(BASE_URL, 1))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.id == " + skillId + ")].skillType").value("OPERATION"))
            .andExpect(jsonPath("$[?(@.id == " + skillId + ")].researchInfrastructureKind")
                .value("EQUIPMENT"))
            .andExpect(jsonPath("$[?(@.id == " + skillId + ")].researchInfrastructureTypeId")
                .value(2));

        assertEquals(expertisesOrSkillsBefore, countExpertisesOrSkills(1));

        var update = getTestPayload(ResearchInfrastructureSkillType.MAINTENANCE, null, 3);
        update.setSkillLevel(ResearchInfrastructureSkillLevel.EXPERT);
        updateSkill(jwtToken, 1, skillId, update).andExpect(status().isNoContent());

        mockMvc.perform(MockMvcRequestBuilders.get(BASE_URL, 1))
            .andExpect(jsonPath("$[?(@.id == " + skillId + ")].skillLevel").value("EXPERT"))
            .andExpect(jsonPath("$[?(@.id == " + skillId + ")].researchInfrastructureTypeId")
                .value(3));

        deleteSkill(jwtToken, 1, skillId).andExpect(status().isNoContent());

        mockMvc.perform(MockMvcRequestBuilders.get(BASE_URL, 1))
            .andExpect(jsonPath("$[?(@.id == " + skillId + ")]").isEmpty());
    }

    @Test
    @WithMockUser(username = "test.researcher@test.com", password = "testResearcher")
    public void testResearcherManagesOwnSkillsOnly() throws Exception {
        String jwtToken = authenticateResearcherAndGetToken();

        var skillId = addSkillAndGetId(jwtToken, 2,
            getTestPayload(ResearchInfrastructureSkillType.CALIBRATION, 2, null),
            "MOCK_KEY_RI_SKILL_RESEARCHER");

        addSkill(jwtToken, 1, getTestPayload(ResearchInfrastructureSkillType.CALIBRATION, 2,
            null), "MOCK_KEY_RI_SKILL_RESEARCHER_OTHER").andExpect(status().isForbidden());

        mockMvc.perform(MockMvcRequestBuilders.get(
                    "http://localhost:8081/api/research-infrastructure/{id}/can-edit", 2)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isForbidden());

        deleteSkill(jwtToken, 2, skillId).andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(username = "test.editor@test.com", password = "testEditor")
    public void testInstitutionalEditorManagesSkillsOfEmployeesOnly() throws Exception {
        String jwtToken = authenticateInstitutionalEditorAndGetToken();

        var skillId = addSkillAndGetId(jwtToken, 1,
            getTestPayload(ResearchInfrastructureSkillType.TRAINING, 1, null),
            "MOCK_KEY_RI_SKILL_EDITOR");

        addSkill(jwtToken, 2, getTestPayload(ResearchInfrastructureSkillType.TRAINING, 1, null),
            "MOCK_KEY_RI_SKILL_EDITOR_OTHER").andExpect(status().isForbidden());

        deleteSkill(jwtToken, 1, skillId).andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testInvalidSkillsAreRejected() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();

        addSkill(jwtToken, 1, getTestPayload(ResearchInfrastructureSkillType.SERVICE_DELIVERY,
            null, null), "MOCK_KEY_RI_SKILL_NO_TARGET").andExpect(status().isBadRequest());

        addSkill(jwtToken, 1, getTestPayload(ResearchInfrastructureSkillType.SERVICE_DELIVERY,
            2, 3), "MOCK_KEY_RI_SKILL_INCOMPATIBLE").andExpect(status().isBadRequest());

        addSkill(jwtToken, 1, getTestPayload(ResearchInfrastructureSkillType.SERVICE_DELIVERY,
            9999, null), "MOCK_KEY_RI_SKILL_MISSING_RI").andExpect(status().isNotFound());

        addSkill(jwtToken, 1, getTestPayload(ResearchInfrastructureSkillType.SERVICE_DELIVERY,
            null, 9999), "MOCK_KEY_RI_SKILL_MISSING_TYPE").andExpect(status().isNotFound());

        addSkill(jwtToken, 1, getTestPayload(null, 1, null),
            "MOCK_KEY_RI_SKILL_NO_SKILL_TYPE").andExpect(status().isBadRequest());

        var skillId = addSkillAndGetId(jwtToken, 1,
            getTestPayload(ResearchInfrastructureSkillType.SERVICE_DELIVERY, 1, 1),
            "MOCK_KEY_RI_SKILL_ANCESTOR");

        addSkill(jwtToken, 1, getTestPayload(ResearchInfrastructureSkillType.SERVICE_DELIVERY,
            1, 1), "MOCK_KEY_RI_SKILL_DUPLICATE").andExpect(status().isConflict());

        updateSkill(jwtToken, 2, skillId,
            getTestPayload(ResearchInfrastructureSkillType.SERVICE_DELIVERY, 1, null))
            .andExpect(status().isNotFound());

        deleteSkill(jwtToken, 2, skillId).andExpect(status().isNotFound());

        deleteSkill(jwtToken, 1, skillId).andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testDeletingInfrastructureKeepsTypedSkillAndRemovesUntypedSkill()
        throws Exception {
        String jwtToken = authenticateAdminAndGetToken();

        var infrastructure = new ResearchInfrastructureDTO();
        infrastructure.setName(List.of(new MultilingualContentDTO(1, "EN", "Skill SEM", 1)));
        infrastructure.setKind(ResearchInfrastructureKind.EQUIPMENT);
        infrastructure.setTypeIds(Set.of(3));
        var response = mockMvc.perform(
                MockMvcRequestBuilders.post("http://localhost:8081/api/research-infrastructure")
                    .content(objectMapper.writeValueAsString(infrastructure))
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
                    .header("Idempotency-Key", "MOCK_KEY_RI_SKILL_INFRASTRUCTURE"))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        var infrastructureId = objectMapper.readTree(response).get("id").asInt();

        var typedSkillId = addSkillAndGetId(jwtToken, 1,
            getTestPayload(ResearchInfrastructureSkillType.OPERATION, infrastructureId, 3),
            "MOCK_KEY_RI_SKILL_TYPED");
        var untypedSkillId = addSkillAndGetId(jwtToken, 1,
            getTestPayload(ResearchInfrastructureSkillType.OPERATION, infrastructureId, null),
            "MOCK_KEY_RI_SKILL_UNTYPED");

        mockMvc.perform(MockMvcRequestBuilders.delete(
                    "http://localhost:8081/api/research-infrastructure/{id}", infrastructureId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isNoContent());

        var skills = objectMapper.readTree(mockMvc.perform(
                MockMvcRequestBuilders.get(BASE_URL, 1))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString());
        var remainingSkill = skills.findParents("id").stream()
            .filter(skill -> skill.get("id").asInt() == typedSkillId).findFirst();
        assertTrue(remainingSkill.isPresent());
        assertTrue(remainingSkill.get().path("researchInfrastructureId").isMissingNode() ||
            remainingSkill.get().get("researchInfrastructureId").isNull());
        assertEquals(3, remainingSkill.get().get("researchInfrastructureTypeId").asInt());
        assertFalse(skills.findParents("id").stream()
            .anyMatch(skill -> skill.get("id").asInt() == untypedSkillId));

        deleteSkill(jwtToken, 1, typedSkillId).andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testTypeUsedBySkillCannotBeDeleted() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();
        var typeUrl = "http://localhost:8081/api/research-infrastructure-type/{typeId}";

        var type = new ResearchInfrastructureTypeDTO();
        type.setCode("SKILL_ONLY_TYPE");
        type.setName(List.of(new MultilingualContentDTO(1, "EN", "Skill only type", 1)));
        type.setKind(ResearchInfrastructureKind.SERVICE);
        var response = mockMvc.perform(
                MockMvcRequestBuilders.post(
                        "http://localhost:8081/api/research-infrastructure-type")
                    .content(objectMapper.writeValueAsString(type))
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
                    .header("Idempotency-Key", "MOCK_KEY_RI_SKILL_TYPE"))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        var typeId = objectMapper.readTree(response).get("id").asInt();

        var skillId = addSkillAndGetId(jwtToken, 1,
            getTestPayload(ResearchInfrastructureSkillType.TRAINING, null, typeId),
            "MOCK_KEY_RI_SKILL_ON_TYPE");

        mockMvc.perform(MockMvcRequestBuilders.delete(typeUrl, typeId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isConflict());

        deleteSkill(jwtToken, 1, skillId).andExpect(status().isNoContent());

        mockMvc.perform(MockMvcRequestBuilders.delete(typeUrl, typeId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isNoContent());
    }

    @Test
    public void testSkillsArePublic() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.get(BASE_URL, 1))
            .andExpect(status().isOk());
    }
}
