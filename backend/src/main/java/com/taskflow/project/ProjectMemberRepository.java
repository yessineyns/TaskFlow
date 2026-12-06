package com.taskflow.project;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember, Long> {

    boolean existsByProjectIdAndUserId(Long projectId, Long userId);

    Optional<ProjectMember> findByProjectIdAndUserId(Long projectId, Long userId);

    @Query("select m from ProjectMember m join fetch m.user where m.project.id = :projectId order by m.joinedAt")
    List<ProjectMember> findAllWithUserByProjectId(Long projectId);

    long countByProjectId(Long projectId);

    long countByUserId(Long userId);

    /** Member counts for a page of projects in one query, instead of one query per project. */
    @Query("select m.project.id as projectId, count(m) as members from ProjectMember m "
            + "where m.project.id in :projectIds group by m.project.id")
    List<MemberCount> countByProjectIds(Collection<Long> projectIds);

    interface MemberCount {
        Long getProjectId();

        long getMembers();
    }
}
