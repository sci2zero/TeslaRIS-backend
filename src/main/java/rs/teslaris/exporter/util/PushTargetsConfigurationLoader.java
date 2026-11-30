package rs.teslaris.exporter.util;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import rs.teslaris.core.util.exceptionhandling.exception.StorageException;
import rs.teslaris.core.util.files.ConfigurationLoaderUtil;
import rs.teslaris.core.util.persistence.IdentifierUtil;
import rs.teslaris.core.util.search.StringUtil;
import rs.teslaris.exporter.model.push.PushProfile;

@Component
@Slf4j
public class PushTargetsConfigurationLoader {

    private static PushTargetsConfiguration pushTargetsConfiguration = null;

    private static String externalOverrideConfiguration;


    public PushTargetsConfigurationLoader(
        @Value("${export.push.configuration}") String externalOverrideConfiguration) {
        PushTargetsConfigurationLoader.externalOverrideConfiguration =
            externalOverrideConfiguration;
        reloadConfiguration();
    }

    @Scheduled(fixedRate = (1000 * 60 * 10)) // 10 minutes
    protected static void reloadConfiguration() {
        try {
            var configuration = ConfigurationLoaderUtil.loadConfiguration(
                PushTargetsConfiguration.class,
                "src/main/resources/export/pushTargetsConfiguration.json",
                externalOverrideConfiguration);

            validateConfiguration(configuration);

            pushTargetsConfiguration = configuration;
        } catch (IOException e) {
            throw new StorageException(
                "Failed to reload push targets configuration: " + e.getMessage());
        }
    }

    // Two targets must not share a namespace, an identifier or a navigation identifier.
    private static void validateConfiguration(PushTargetsConfiguration configuration) {
        var identifiers = new HashSet<String>();
        var namespaces = new HashSet<String>();
        var navigationIdentifiers = new HashSet<String>();

        configuration.targets().forEach(target -> {
            if (!IdentifierUtil.CODE_PATTERN.matcher(target.identifier()).matches()) {
                throw new StorageException("Push target identifier '" + target.identifier() +
                    "' can only have letters, digits, underscores and hyphens.");
            }

            if (!IdentifierUtil.CODE_PATTERN.matcher(target.navigationIdentifierCode()).matches()) {
                throw new StorageException("Navigation identifier '" +
                    target.navigationIdentifierCode() + "' of push target '" +
                    target.identifier() +
                    "' can only have letters, digits, underscores and hyphens.");
            }

            if (!StringUtil.valueExists(target.targetHostUrl())) {
                log.warn("Push target '{}' has no targetHostUrl, therefore the link to an " +
                        "entity in it uses the namespace '{}', which the target rarely resolves.",
                    target.identifier(), target.namespace());
            }

            try {
                IdentifierUtil.validateUrlTemplate(target.navigationUrlTemplate());
            } catch (RuntimeException e) {
                throw new StorageException("Navigation URL template '" +
                    target.navigationUrlTemplate() + "' of push target '" + target.identifier() +
                    "' is not usable. Reason: " + e.getMessage());
            }

            if (!target.namespace().endsWith("/") && !target.namespace().endsWith("#")) {
                throw new StorageException("Namespace '" + target.namespace() +
                    "' of push target '" + target.identifier() + "' has to end with / or #.");
            }

            if (!identifiers.add(target.identifier())) {
                throw new StorageException(
                    "More than one push target with identifier '" + target.identifier() + "'.");
            }

            if (!namespaces.add(target.namespace())) {
                throw new StorageException("More than one push target with namespace '" +
                    target.namespace() + "'.");
            }

            if (!navigationIdentifiers.add(target.navigationIdentifierCode())) {
                throw new StorageException(
                    "More than one push target with navigation identifier '" +
                        target.navigationIdentifierCode() + "'.");
            }
        });
    }

    // Empty before the configuration is loaded, which is before the application is ready.
    public static Set<String> navigationIdentifierCodes() {
        if (Objects.isNull(pushTargetsConfiguration)) {
            return Set.of();
        }

        return pushTargetsConfiguration.targets().stream()
            .map(PushTarget::navigationIdentifierCode).collect(Collectors.toSet());
    }

    public static List<PushTarget> enabledTargets() {
        if (Objects.isNull(pushTargetsConfiguration)) {
            return List.of();
        }

        return pushTargetsConfiguration.targets().stream().filter(PushTarget::enabled).toList();
    }

    public static Optional<PushTarget> getTargetByIdentifier(String identifier) {
        if (Objects.isNull(pushTargetsConfiguration)) {
            reloadConfiguration();
        }

        return pushTargetsConfiguration.targets().stream()
            .filter(target -> target.identifier().equals(identifier))
            .findFirst();
    }

    public enum AuthType {
        VIVO_FORM,
        BASIC,
        NONE
    }

    public record PushTargetsConfiguration(
        @JsonProperty(value = "targets", required = true) List<PushTarget> targets
    ) {
    }

    public record PushTarget(
        @JsonProperty(value = "identifier", required = true) String identifier,
        @JsonProperty(value = "profile", required = true) String profile,
        @JsonProperty(value = "enabled", required = true) boolean enabled,
        @JsonProperty(value = "endpointUrl", required = true) String endpointUrl,
        @JsonProperty(value = "graph") String graph,
        @JsonProperty(value = "namespace", required = true) String namespace,
        @JsonProperty(value = "auth", required = true) Auth auth,
        @JsonProperty(value = "batchSize", required = true) int batchSize,
        @JsonProperty(value = "requestTimeoutSeconds") Integer requestTimeoutSeconds,
        @JsonProperty(value = "supportedLanguages") List<String> supportedLanguages,
        @JsonProperty(value = "entityTypes", required = true) List<String> entityTypes,
        // An output of a project without funding parts is credited to every funding of the
        // project (true, also when missing), or only when the project has exactly one funding.
        @JsonProperty(value = "creditAllFundingsWithoutFundingParts")
        Boolean creditAllFundingsWithoutFundingParts,
        // Missing code means the identifier of the target.
        @JsonProperty(value = "targetNavigationIdentifier") String targetNavigationIdentifier,
        // Host of the web application of this target, to which the profile adds the path.
        @JsonProperty(value = "targetHostUrl") String targetHostUrl
    ) {

        public boolean creditsAllFundingsWithoutFundingParts() {
            return !Boolean.FALSE.equals(creditAllFundingsWithoutFundingParts);
        }

        public String navigationIdentifierCode() {
            return StringUtil.valueExists(targetNavigationIdentifier) ?
                targetNavigationIdentifier.trim() : identifier();
        }

        public String navigationUrlTemplate() {
            if (!StringUtil.valueExists(targetHostUrl)) {
                return namespace() + IdentifierUtil.ID_PLACEHOLDER;
            }

            var host = targetHostUrl.trim();
            while (host.endsWith("/")) {
                host = host.substring(0, host.length() - 1);
            }

            return host + PushProfile.navigationPathOf(profile());
        }
    }

    public record Auth(
        @JsonProperty(value = "type", required = true) AuthType type,
        @JsonProperty(value = "username") String username,
        @JsonProperty(value = "passwordEnv") String passwordEnv
    ) {
    }
}
