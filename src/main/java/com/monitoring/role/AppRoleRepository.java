package com.monitoring.role;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AppRoleRepository extends JpaRepository<AppRole, Long> {

    Optional<AppRole> findByName(String name);

    @Query("SELECT rp FROM RolePermission rp JOIN rp.role r JOIN UserRole ur ON ur.role = r WHERE ur.user.id = :userId AND rp.entity = :entity")
    List<RolePermission> findPermissionsByUserIdAndEntity(@Param("userId") Long userId, @Param("entity") String entity);

    @Query("SELECT r FROM AppRole r WHERE r.system = true")
    List<AppRole> findSystemRoles();
}