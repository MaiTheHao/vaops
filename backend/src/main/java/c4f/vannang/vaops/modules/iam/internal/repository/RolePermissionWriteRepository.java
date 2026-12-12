package c4f.vannang.vaops.modules.iam.internal.repository;

import c4f.vannang.vaops.modules.iam.internal.domain.RolePermission;
import c4f.vannang.vaops.modules.iam.internal.domain.id.RolePermissionId;
import c4f.vannang.vaops.shared.repository.BaseWriteRepository;
import java.util.Collection;
import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RolePermissionWriteRepository extends BaseWriteRepository<RolePermission, RolePermissionId> {

  @Modifying
  @Query("DELETE FROM RolePermission rp WHERE rp.id.roleId = :roleId AND rp.id.permissionId IN :permissionIds")
  void deleteByRoleIdAndPermissionIdIn(@Param("roleId") UUID roleId, @Param("permissionIds") Collection<UUID> permissionIds);
}
