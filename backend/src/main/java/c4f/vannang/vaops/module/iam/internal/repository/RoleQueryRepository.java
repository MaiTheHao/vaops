package c4f.vannang.vaops.module.iam.internal.repository;

import c4f.vannang.vaops.module.iam.internal.domain.Role;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.RoleCode;
import c4f.vannang.vaops.shared.repository.BaseSoftDeletableQueryRepository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RoleQueryRepository extends BaseSoftDeletableQueryRepository<Role, UUID> {

  @Query("SELECT r FROM Role r WHERE r.code = :code AND r.deletedAt IS NULL")
  Optional<Role> findByCode(@Param("code") RoleCode code);

  @Query("SELECT r FROM Role r WHERE r.code IN :codes AND r.deletedAt IS NULL")
  List<Role> findAllByCodeIn(@Param("codes") List<RoleCode> codes);

  @Query("SELECT CASE WHEN COUNT(r) > 0 THEN true ELSE false END FROM Role r WHERE r.code = :code AND r.deletedAt IS NULL")
  boolean existsByCode(@Param("code") RoleCode code);

  @Query("SELECT r FROM Role r WHERE r.code = :code AND r.active = true AND r.deletedAt IS NULL")
  Optional<Role> findActiveByCode(@Param("code") RoleCode code);

  @Query(
      "SELECT DISTINCT r FROM UserRole ur JOIN Role r ON ur.id.roleId = r.id WHERE ur.id.userId = :userId"
          + " AND ur.revokedAt IS NULL AND r.active = true AND r.deletedAt IS NULL")
  List<Role> findAllActiveByUserId(@Param("userId") UUID userId);

  @Query(
      "SELECT DISTINCT r.id FROM UserRole ur JOIN Role r ON ur.id.roleId = r.id WHERE ur.id.userId = :userId"
          + " AND ur.revokedAt IS NULL AND r.active = true AND r.deletedAt IS NULL")
  List<UUID> findAllActiveRoleIdsByUserId(@Param("userId") UUID userId);

  @Query("SELECT r FROM Role r WHERE r.deletedAt IS NULL ORDER BY r.code ASC")
  List<Role> findAllNotDeleted();

  @Query("SELECT COUNT(r) FROM Role r WHERE r.deletedAt IS NULL")
  long countNotDeleted();

  @Query("SELECT ur.id.userId, r FROM UserRole ur JOIN Role r ON ur.id.roleId = r.id "
      + "WHERE ur.id.userId IN :userIds AND ur.revokedAt IS NULL "
      + "AND r.active = true AND r.deletedAt IS NULL ORDER BY r.code ASC")
  List<Object[]> findActiveRoleAssignmentsByUserIds(@Param("userIds") Collection<UUID> userIds);

  @Query("SELECT CASE WHEN COUNT(ur) > 0 THEN true ELSE false END FROM UserRole ur "
      + "JOIN Role r ON ur.id.roleId = r.id WHERE ur.id.userId = :userId AND r.code = :code "
      + "AND ur.revokedAt IS NULL AND r.active = true AND r.deletedAt IS NULL")
  boolean existsActiveRoleByUserIdAndCode(@Param("userId") UUID userId, @Param("code") RoleCode code);

  @Query("SELECT COUNT(DISTINCT u.id) FROM User u "
      + "JOIN UserRole ur ON ur.id.userId = u.id JOIN Role r ON r.id = ur.id.roleId "
      + "WHERE r.code = :code AND r.active = true AND r.deletedAt IS NULL "
      + "AND ur.revokedAt IS NULL AND u.deletedAt IS NULL AND u.active = true")
  long countActiveUsersByRoleCode(@Param("code") RoleCode code);

  @Query("SELECT ur.id.roleId, COUNT(DISTINCT u.id) FROM UserRole ur "
      + "JOIN User u ON u.id = ur.id.userId WHERE ur.revokedAt IS NULL "
      + "AND u.deletedAt IS NULL AND u.active = true GROUP BY ur.id.roleId")
  List<Object[]> countActiveUsersByRoleId();
}
