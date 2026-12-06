package com.taskflow.project;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ProjectRepository extends JpaRepository<Project, Long>, JpaSpecificationExecutor<Project> {

    /** Loads the owner in the same query, since every response shows it. */
    @EntityGraph(attributePaths = "owner")
    Optional<Project> findWithOwnerById(Long id);

    @Override
    @EntityGraph(attributePaths = "owner")
    Page<Project> findAll(Specification<Project> spec, Pageable pageable);
}
