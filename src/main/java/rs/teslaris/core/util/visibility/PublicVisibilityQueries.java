package rs.teslaris.core.util.visibility;

import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.MatchNoneQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch._types.query_dsl.TermQuery;
import jakarta.annotation.Nullable;
import java.util.Objects;
import rs.teslaris.core.util.session.SessionUtil;

public final class PublicVisibilityQueries {

    private PublicVisibilityQueries() {
    }

    public static Query publiclyVisible() {
        return TermQuery.of(t -> t.field(PublicVisibility.INDEX_FIELD).value(true))._toQuery();
    }

    public static Query publiclyVisibleInLibrary() {
        if (!ClientVisibility.isAnyClientRequired()) {
            return publiclyVisible();
        }

        return TermQuery.of(t -> t.field(PublicVisibility.DL_INDEX_FIELD).value(true))._toQuery();
    }

    public static Query approved() {
        return TermQuery.of(t -> t.field("is_approved").value(true))._toQuery();
    }

    public static Query restrictForAnonymous(Query query) {
        if (!PublicVisibility.isAnonymousRequest()) {
            return query;
        }

        return BoolQuery.of(b -> b.must(query).filter(publiclyVisible()))._toQuery();
    }

    public static Query restrictForCurrentUser(Query query, VisibilityFilter filter) {
        if (PublicVisibility.isAnonymousRequest()) {
            return restrictForAnonymous(query);
        }

        var visibility = visibilityClause(filter, false);
        if (Objects.isNull(visibility)) {
            return query;
        }

        return BoolQuery.of(b -> b.must(query).filter(visibility))._toQuery();
    }

    // A hidden document must also be approved
    @Nullable
    public static Query documentVisibilityClause(VisibilityFilter filter) {
        return visibilityClause(filter, true);
    }

    @Nullable
    private static Query visibilityClause(VisibilityFilter filter, boolean hiddenMustBeApproved) {
        if (Objects.isNull(filter) || filter.isUnrestricted()) {
            return null;
        }

        if (filter.includesPublic()) {
            return publiclyVisible();
        }

        if (filter.includesHidden()) {
            return BoolQuery.of(b -> {
                b.mustNot(publiclyVisible());

                if (hiddenMustBeApproved) {
                    b.filter(approved());
                }

                return b;
            })._toQuery();
        }

        return MatchNoneQuery.of(m -> m)._toQuery();
    }

    public static Query documentVisibilityForCurrentUser() {
        return SessionUtil.isUserLoggedIn() ? approved() : publiclyVisible();
    }
}
