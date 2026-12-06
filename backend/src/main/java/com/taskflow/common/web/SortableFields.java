package com.taskflow.common.web;

import com.taskflow.common.exception.BadRequestException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * Whitelist of the properties a list endpoint can be sorted by.
 * Without it, clients could sort by any entity field, including internal ones.
 * An alias maps a public name to a different entity property (for example
 * {@code priority} to the database-computed {@code priorityRank}).
 */
public final class SortableFields {

    private final Set<String> allowed;
    private final Map<String, String> aliases;

    private SortableFields(Set<String> allowed, Map<String, String> aliases) {
        this.allowed = allowed;
        this.aliases = aliases;
    }

    public static SortableFields of(String... fields) {
        return new SortableFields(Set.of(fields), Map.of());
    }

    public SortableFields withAlias(String publicName, String property) {
        Map<String, String> copy = new HashMap<>(aliases);
        copy.put(publicName, property);
        return new SortableFields(allowed, Map.copyOf(copy));
    }

    /** Returns the pageable with aliases applied, or throws 400 naming the first property that is not allowed. */
    public Pageable validate(Pageable pageable) {
        Sort sort = validate(pageable.getSort());
        return pageable.isPaged() ? PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort) : pageable;
    }

    public Sort validate(Sort sort) {
        List<Sort.Order> orders = sort.stream().map(order -> {
            String property = order.getProperty();
            if (!allowed.contains(property)) {
                throw new BadRequestException("Cannot sort by '" + property
                        + "'. Allowed: " + String.join(", ", allowed.stream().sorted().toList()));
            }
            return order.withProperty(aliases.getOrDefault(property, property));
        }).toList();
        return Sort.by(orders);
    }
}
