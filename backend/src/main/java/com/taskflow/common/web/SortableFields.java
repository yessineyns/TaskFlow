package com.taskflow.common.web;

import com.taskflow.common.exception.BadRequestException;
import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * Whitelist of the properties a list endpoint can be sorted by.
 * Without it, clients could sort by any entity field, including internal ones.
 */
public final class SortableFields {

    private final Set<String> allowed;

    private SortableFields(Set<String> allowed) {
        this.allowed = allowed;
    }

    public static SortableFields of(String... fields) {
        return new SortableFields(Set.of(fields));
    }

    /** Returns the pageable unchanged, or throws 400 naming the first property that is not allowed. */
    public Pageable validate(Pageable pageable) {
        for (Sort.Order order : pageable.getSort()) {
            if (!allowed.contains(order.getProperty())) {
                throw new BadRequestException("Cannot sort by '" + order.getProperty()
                        + "'. Allowed: " + String.join(", ", allowed.stream().sorted().toList()));
            }
        }
        return pageable;
    }
}
