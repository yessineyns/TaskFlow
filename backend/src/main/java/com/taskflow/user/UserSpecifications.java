package com.taskflow.user;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

/**
 * Composable filters for the user list. Each filter is optional; only the ones
 * the client sent are combined with AND, so one query method serves every combination.
 */
public final class UserSpecifications {

    private UserSpecifications() {
    }

    public static Specification<User> matching(UserSearchCriteria criteria) {
        List<Specification<User>> filters = new ArrayList<>();
        if (criteria.search() != null && !criteria.search().isBlank()) {
            filters.add(textContains(criteria.search()));
        }
        if (criteria.role() != null) {
            filters.add(hasRole(criteria.role()));
        }
        if (criteria.enabled() != null) {
            filters.add(isEnabled(criteria.enabled()));
        }
        return Specification.allOf(filters);
    }

    /** Case-insensitive match on email, first name or last name. */
    static Specification<User> textContains(String text) {
        String pattern = "%" + escapeLike(text.trim().toLowerCase(Locale.ROOT)) + "%";
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("email")), pattern, '\\'),
                cb.like(cb.lower(root.get("firstName")), pattern, '\\'),
                cb.like(cb.lower(root.get("lastName")), pattern, '\\'));
    }

    static Specification<User> hasRole(Role role) {
        return (root, query, cb) -> cb.equal(root.get("role"), role);
    }

    static Specification<User> isEnabled(boolean enabled) {
        return (root, query, cb) -> cb.equal(root.get("enabled"), enabled);
    }

    /** So that a search for "100%" or "a_b" matches those characters literally. */
    private static String escapeLike(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
