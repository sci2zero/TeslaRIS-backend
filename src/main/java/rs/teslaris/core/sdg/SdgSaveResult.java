package rs.teslaris.core.sdg;

public record SdgSaveResult(int written, int unchanged, int stale) {

    public static SdgSaveResult empty() {
        return new SdgSaveResult(0, 0, 0);
    }

    public SdgSaveResult plus(SdgSaveResult other) {
        return new SdgSaveResult(written + other.written, unchanged + other.unchanged,
            stale + other.stale);
    }
}
