package rs.teslaris.core.util.visibility;

public record VisibilityFilter(Boolean showPublic, Boolean showHidden) {

    public static final VisibilityFilter ALL = new VisibilityFilter(true, true);

    public boolean includesPublic() {
        return !Boolean.FALSE.equals(showPublic);
    }

    public boolean includesHidden() {
        return !Boolean.FALSE.equals(showHidden);
    }

    public boolean isUnrestricted() {
        return includesPublic() && includesHidden();
    }
}
