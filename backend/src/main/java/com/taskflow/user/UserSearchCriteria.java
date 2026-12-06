package com.taskflow.user;

/** Optional filters for the user list; null means "do not filter on this". */
public record UserSearchCriteria(String search, Role role, Boolean enabled) {
}
