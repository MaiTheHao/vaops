package c4f.vannang.vaops.module.iam.internal.service.impl;

import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import c4f.vannang.vaops.module.iam.internal.domain.User;
import c4f.vannang.vaops.module.iam.internal.domain.Permission;
import c4f.vannang.vaops.module.iam.internal.domain.Role;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.PasswordHash;
import c4f.vannang.vaops.module.iam.internal.dto.ChangePasswordCommand;
import c4f.vannang.vaops.module.iam.internal.dto.FindByIdCommand;
import c4f.vannang.vaops.module.iam.internal.dto.ProfileDetails;
import c4f.vannang.vaops.module.iam.internal.dto.UpdateProfileCommand;
import c4f.vannang.vaops.module.iam.internal.repository.PermissionQueryRepository;
import c4f.vannang.vaops.module.iam.internal.repository.RoleQueryRepository;
import c4f.vannang.vaops.module.iam.internal.repository.UserQueryRepository;
import c4f.vannang.vaops.module.iam.internal.repository.UserWriteRepository;
import c4f.vannang.vaops.module.iam.internal.service.UserProfileService;
import c4f.vannang.vaops.module.iam.internal.util.UserProfileUtils;
import c4f.vannang.vaops.shared.exception.BusinessRuleViolationException;
import c4f.vannang.vaops.shared.exception.ResourceNotFoundException;
import c4f.vannang.vaops.shared.feature.token.RefreshTokenRevocationPort;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
class UserProfileServiceImpl implements UserProfileService {

  private final UserQueryRepository userQueryRepository;
  private final UserWriteRepository userWriteRepository;
  private final PasswordEncoder passwordEncoder;
  private final RefreshTokenRevocationPort refreshTokenRevocationPort;
  private final RoleQueryRepository roleQueryRepository;
  private final PermissionQueryRepository permissionQueryRepository;

  @Override
  @Transactional(readOnly = true)
  public ProfileDetails getProfile(FindByIdCommand command) {
    User user = userQueryRepository.findById(command.userId())
        .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    return toProfileDetails(user);
  }

  @Override
  public ProfileDetails updateProfile(UpdateProfileCommand command) {
    User user = userQueryRepository.findById(command.userId())
        .orElseThrow(() -> new ResourceNotFoundException("User not found"));

    user.updateProfile(
        UserProfileUtils.toDisplayName(command.displayName()),
        UserProfileUtils.toAvatarUrl(command.avatarUrl()));
    User saved = userWriteRepository.save(user);
    return toProfileDetails(saved);
  }

  @Override
  public void changePassword(ChangePasswordCommand command) {
    User.validatePasswordStrength(command.newPassword());

    User user = userQueryRepository.findById(command.userId())
        .orElseThrow(() -> new ResourceNotFoundException("User not found"));

    if (!passwordEncoder.matches(command.oldPassword(), user.getPasswordHash().value())) {
      throw new BusinessRuleViolationException("Invalid old password");
    }

    user.changePassword(new PasswordHash(passwordEncoder.encode(command.newPassword())));
    userWriteRepository.save(user);
    refreshTokenRevocationPort.revokeAllForUser(command.userId());
  }

  private ProfileDetails toProfileDetails(User user) {
    List<Role> roles = roleQueryRepository.findAllActiveByUserId(user.getId());
    List<Permission> permissions = permissionQueryRepository.findAllActiveByUserId(user.getId());
    return new ProfileDetails(user, roles, permissions);
  }
}
