package com.monitoring.role;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ManagedPgRoleRepository extends JpaRepository<ManagedPgRole, Long> {

    Optional<ManagedPgRole> findByRoleName(String roleName);

    boolean existsByRoleName(String roleName);
}