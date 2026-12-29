package rs.teslaris.revisioner.model;

import jakarta.annotation.Nullable;

/**
 * @param profileName the only profile to assess, or {@code null} to assess against every configured
 *                    profile
 * @param onlyMissing whether to pass over a profile whose latest version already assessed the
 *                    revision
 */
public record DataQualityAssessmentEvent(
    EntityRevision entityRevision,
    String json,

    @Nullable
    String profileName,

    @Nullable
    String chainId,

    boolean onlyMissing
) {

    public DataQualityAssessmentEvent(EntityRevision entityRevision, String json) {
        this(entityRevision, json, null, null, false);
    }

    public DataQualityAssessmentEvent(EntityRevision entityRevision, String json,
                                      @Nullable String profileName) {
        this(entityRevision, json, profileName, null, false);
    }

    public DataQualityAssessmentEvent(EntityRevision entityRevision, String json,
                                      @Nullable String profileName, @Nullable String chainId) {
        this(entityRevision, json, profileName, chainId, false);
    }
}
