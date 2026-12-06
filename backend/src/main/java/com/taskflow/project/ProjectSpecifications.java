package com.taskflow.project;

import jakarta.persistence.criteria.Subquery;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

public final class ProjectSpecifications {

    private ProjectSpecifications() {
    }

    /**
     * @param memberId restrict to projects this user belongs to; null for Admins, who see everything
     * @param search   optional text in the name or description
     */
    public static Specification<Project> visibleTo(Long memberId, String search) {
        List<Specification<Project>> filters = new ArrayList<>();
        if (memberId != null) {
            filters.add(hasMember(memberId));
        }
        if (search != null && !search.isBlank()) {
            filters.add(textContains(search));
        }
        return Specification.allOf(filters);
    }

    static Specification<Project> hasMember(Long userId) {
        return (root, query, cb) -> {
            Subquery<Long> membership = query.subquery(Long.class);
            var member = membership.from(ProjectMember.class);
            membership.select(member.get("id"))
                    .where(cb.equal(member.get("project"), root), cb.equal(member.get("user").get("id"), userId));
            return cb.exists(membership);
        };
    }

    static Specification<Project> textContains(String text) {
        String pattern = "%" + text.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("name")), pattern, '\\'),
                cb.like(cb.lower(root.get("description")), pattern, '\\'));
    }
}
