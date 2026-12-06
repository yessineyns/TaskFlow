package com.taskflow.project;

import com.taskflow.project.dto.MemberResponse;
import com.taskflow.project.dto.ProjectResponse;
import com.taskflow.user.User;
import com.taskflow.user.UserMapper;

public final class ProjectMapper {

    private ProjectMapper() {
    }

    public static ProjectResponse toResponse(Project project, long memberCount) {
        return new ProjectResponse(
                project.getId(),
                project.getName(),
                project.getDescription(),
                UserMapper.toSummary(project.getOwner()),
                memberCount,
                project.getCreatedAt(),
                project.getUpdatedAt());
    }

    public static MemberResponse toMemberResponse(ProjectMember member, Project project) {
        User user = member.getUser();
        return new MemberResponse(
                user.getId(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                user.getRole(),
                project.isOwnedBy(user.getId()),
                member.getJoinedAt());
    }
}
