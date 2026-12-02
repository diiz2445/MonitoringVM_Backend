package com.monitoring.role;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface UserRoleRepository extends JpaRepository<UserRole, Long> {

    // Eagerly fetch the AppRole so PermissionChecker can read role.system/role.name
    // outside an open Hibernate session without LazyInitializationException.
    @EntityGraph(attributePaths = "role")
    List<UserRole> findByUserId(Long userId);

    void deleteByUserId(Long userId);

    boolean existsByUserIdAndRoleId(Long userId, Long roleId);
}
