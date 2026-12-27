package rs.teslaris.project.sdg;

import java.util.Objects;
import org.springframework.util.StringUtils;
import rs.teslaris.core.sdg.SdgClassificationText;
import rs.teslaris.core.sdg.SdgTextBuilders;
import rs.teslaris.project.model.funding.FundingApplication;
import rs.teslaris.project.model.project.Project;

public final class ProjectSdgTextBuilders {

    private ProjectSdgTextBuilders() {
    }

    public static SdgClassificationText forProject(Project project) {
        var name = SdgTextBuilders.preferredContent(project.getName());
        if (!StringUtils.hasText(name)) {
            return null;
        }

        return new SdgClassificationText(name, SdgTextBuilders.paragraphs(
            SdgTextBuilders.preferredContent(project.getDescription()),
            SdgTextBuilders.preferredContent(project.getKeywords())), null);
    }

    public static SdgClassificationText forFundingApplication(
        FundingApplication fundingApplication) {
        var description = SdgTextBuilders.preferredContent(fundingApplication.getDescription());
        if (!StringUtils.hasText(description)) {
            return null;
        }

        var projectName = Objects.nonNull(fundingApplication.getProject())
            ? SdgTextBuilders.preferredContent(fundingApplication.getProject().getName())
            : null;

        return SdgTextBuilders.withFallbackTitle(projectName, SdgTextBuilders.paragraphs(
            description,
            SdgTextBuilders.preferredContent(fundingApplication.getResponseSummary())));
    }
}
