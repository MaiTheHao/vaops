package c4f.vannang.vaops.module.iam.internal.dto;

import java.util.Set;
import java.util.UUID;

public record AssignPermissionsToRoleCommand(
    UUID roleId,
    Set<UUID> permissionIds
) {}
