package rs.teslaris.reporting.integration;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import rs.teslaris.core.integration.BaseTest;

@SpringBootTest
public class OrganisationUnitCollaborationNetworkControllerTest extends BaseTest {

    @Test
    public void testGetOrganisationUnitCollaborationNetwork() throws Exception {
        mockMvc.perform(
                MockMvcRequestBuilders.get(
                        "http://localhost:8081/api/collaboration-network/organisation-unit/{organisationUnitId}?depth=2&yearFrom=2020&yearTo=2026",
                        1)
                    .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk());
    }
}
