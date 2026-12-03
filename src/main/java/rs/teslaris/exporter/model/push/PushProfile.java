package rs.teslaris.exporter.model.push;

import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import rs.teslaris.core.util.persistence.IdentifierUtil;

@Getter
@RequiredArgsConstructor
public enum PushProfile {

    // VIVO resolves this path for a local name of every namespace it holds.
    VIVO("vivo", "/display/" + IdentifierUtil.ID_PLACEHOLDER);

    private final String code;

    private final String navigationPath;

    public static Optional<PushProfile> fromCode(String code) {
        if (Objects.isNull(code)) {
            return Optional.empty();
        }

        var trimmedCode = code.trim().toLowerCase(Locale.ROOT);
        return Arrays.stream(values()).filter(profile -> profile.code.equals(trimmedCode))
            .findFirst();
    }

    // A profile that is not known uses the local name as the path.
    public static String navigationPathOf(String code) {
        return fromCode(code).map(PushProfile::getNavigationPath)
            .orElse("/" + IdentifierUtil.ID_PLACEHOLDER);
    }
}
