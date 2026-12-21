package c4f.vannang.vaops.module.iam.internal.util;

import c4f.vannang.vaops.module.iam.internal.domain.valueobject.AvatarUrl;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.DisplayName;

public final class UserProfileUtils {

  private UserProfileUtils() {}

  public static DisplayName toDisplayName(String rawDisplayName) {
    if (rawDisplayName == null || rawDisplayName.isBlank()) {
      return null;
    }
    return new DisplayName(rawDisplayName.strip());
  }

  public static AvatarUrl toAvatarUrl(String rawAvatarUrl) {
    if (rawAvatarUrl == null || rawAvatarUrl.isBlank()) {
      return null;
    }
    return new AvatarUrl(rawAvatarUrl.strip());
  }
}
