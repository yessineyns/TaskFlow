package com.taskflow.user;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

    /** Expects an already normalized (lower-case) email. */
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);
}
