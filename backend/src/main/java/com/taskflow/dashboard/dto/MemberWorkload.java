package com.taskflow.dashboard.dto;

import com.taskflow.user.dto.UserSummary;

/** One member's unfinished work in a project. {@code open} is {@code todo + inProgress}. */
public record MemberWorkload(UserSummary user, long todo, long inProgress, long open, long overdue) {

    public static MemberWorkload of(UserSummary user, long todo, long inProgress, long overdue) {
        return new MemberWorkload(user, todo, inProgress, todo + inProgress, overdue);
    }
}
