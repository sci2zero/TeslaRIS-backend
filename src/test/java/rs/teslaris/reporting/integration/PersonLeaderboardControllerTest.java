package rs.teslaris.reporting.integration;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import rs.teslaris.core.integration.BaseTest;

@SpringBootTest
public class PersonLeaderboardControllerTest extends BaseTest {

    @Test
    public void testGetTopResearchersByPublicationCount() throws Exception {
        mockMvc.perform(
                MockMvcRequestBuilders.get(
                        "http://localhost:8081/api/leaderboard-data/person/publications?institutionId=1&yearFrom=2000&yearTo=2025")
                    .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk());
    }

    @Test
    public void testGetResearchersWithMostCitations() throws Exception {
        mockMvc.perform(
                MockMvcRequestBuilders.get(
                        "http://localhost:8081/api/leaderboard-data/person/citations?institutionId=1&yearFrom=2000&yearTo=2025")
                    .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk());
    }

    @Test
    public void testGetResearchersWithMostViews() throws Exception {
        mockMvc.perform(
                MockMvcRequestBuilders.get(
                        "http://localhost:8081/api/leaderboard-data/person/views?institutionId=1&from=2000-03-15&to=2025-11-07")
                    .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk());
    }

    @Test
    public void testGetProjectCountLeaderboard() throws Exception {
        mockMvc.perform(
                MockMvcRequestBuilders.get(
                        "http://localhost:8081/api/leaderboard-data/person/projects?institutionId=1&yearFrom=2020&yearTo=2025")
                    .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk());
    }

    @Test
    public void testGetFundingLeaderboard() throws Exception {
        mockMvc.perform(
                MockMvcRequestBuilders.get(
                        "http://localhost:8081/api/leaderboard-data/person/funding?institutionId=1&yearFrom=2020&yearTo=2025")
                    .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk());
    }
}
