package c4f.vannang.vaops.module.iam.internal.service.impl;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import c4f.vannang.vaops.core.env.AuthProperties;
import c4f.vannang.vaops.module.iam.internal.domain.Role;
import c4f.vannang.vaops.module.iam.internal.domain.User;
import c4f.vannang.vaops.module.iam.internal.domain.UserRole;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.AccountName;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.AvatarUrl;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.DisplayName;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.PasswordHash;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.RoleCode;
import c4f.vannang.vaops.module.iam.internal.dto.CheckAvailableUserCommand;
import c4f.vannang.vaops.module.iam.internal.dto.CreateUserCommand;
import c4f.vannang.vaops.module.iam.internal.dto.FindByAccountNameCommand;
import c4f.vannang.vaops.module.iam.internal.dto.FindByIdCommand;
import c4f.vannang.vaops.module.iam.internal.dto.RecordFailedLoginCommand;
import c4f.vannang.vaops.module.iam.internal.dto.RecordSuccessfulLoginCommand;
import c4f.vannang.vaops.module.iam.internal.dto.RegisterUserCommand;
import c4f.vannang.vaops.module.iam.internal.dto.SoftDeleteUserCommand;
import c4f.vannang.vaops.module.iam.internal.dto.ToggleUserStatusCommand;
import c4f.vannang.vaops.module.iam.internal.dto.UpdateUserCommand;
import c4f.vannang.vaops.module.iam.internal.dto.UserSearchCriteria;
import c4f.vannang.vaops.module.iam.internal.dto.UserWithRoles;
import c4f.vannang.vaops.module.iam.internal.repository.RoleQueryRepository;
import c4f.vannang.vaops.module.iam.internal.repository.UserQueryRepository;
import c4f.vannang.vaops.module.iam.internal.repository.UserRoleWriteRepository;
import c4f.vannang.vaops.module.iam.internal.repository.UserWriteRepository;
import c4f.vannang.vaops.module.iam.internal.repository.spec.UserSpecification;
import c4f.vannang.vaops.module.iam.internal.service.UserService;
import c4f.vannang.vaops.module.iam.internal.util.UserProfileUtils;
import c4f.vannang.vaops.shared.exception.AccountLockedException;
import c4f.vannang.vaops.shared.exception.BusinessRuleViolationException;
import c4f.vannang.vaops.shared.exception.ResourceAlreadyExistsException;
import c4f.vannang.vaops.shared.exception.ResourceNotFoundException;
import c4f.vannang.vaops.shared.exception.UnauthenticatedException;
import c4f.vannang.vaops.shared.exception.ValidationException;

@Service
@Transactional
class UserServiceImpl implements UserService {

    private final UserQueryRepository userQueryRepository;
    private final UserWriteRepository userWriteRepository;
    private final PasswordEncoder passwordEncoder;
    private final RoleQueryRepository roleQueryRepository;
    private final UserRoleWriteRepository userRoleWriteRepository;
    private final AuthProperties authProperties;
    private final SuperAdminGuard superAdminGuard;
    private final String dummyHash;

    UserServiceImpl(
            UserQueryRepository userQueryRepository,
            UserWriteRepository userWriteRepository,
            PasswordEncoder passwordEncoder,
            RoleQueryRepository roleQueryRepository,
            UserRoleWriteRepository userRoleWriteRepository,
            AuthProperties authProperties,
            SuperAdminGuard superAdminGuard) {
        this.userQueryRepository = userQueryRepository;
        this.userWriteRepository = userWriteRepository;
        this.passwordEncoder = passwordEncoder;
        this.roleQueryRepository = roleQueryRepository;
        this.userRoleWriteRepository = userRoleWriteRepository;
        this.authProperties = authProperties;
        this.superAdminGuard = superAdminGuard;
        // Prevent timing attacks when account does not exist
        this.dummyHash = passwordEncoder.encode("vaops-timing-dummy-password");
    }

    @Override
    public User register(RegisterUserCommand dto) {
        User.validatePasswordStrength(dto.rawPassword());

        AccountName accountName = new AccountName(dto.accountName());

        if (userQueryRepository.existsByAccountName(accountName)) {
            throw new ResourceAlreadyExistsException(
                    "Account name already exists", Map.of("reason", "DUPLICATE_ACCOUNT_NAME"));
        }

        String passwordHash = passwordEncoder.encode(dto.rawPassword());
        DisplayName displayName = dto.displayName() != null ? new DisplayName(dto.displayName()) : null;
        AvatarUrl avatarUrl = dto.avatarUrl() != null ? new AvatarUrl(dto.avatarUrl()) : null;

        User user = User.register(accountName, new PasswordHash(passwordHash), displayName, avatarUrl);

        return userWriteRepository.save(user);
    }

    @Override
    public UserWithRoles createUser(CreateUserCommand command) {
        if (command == null) {
            throw new ValidationException("Command must not be null");
        }
        User.validatePasswordStrength(command.rawPassword());

        AccountName accountName = new AccountName(command.accountName());
        if (userQueryRepository.existsByAccountName(accountName)) {
            throw new ResourceAlreadyExistsException(
                    "Account name already exists", Map.of("reason", "DUPLICATE_ACCOUNT_NAME"));
        }

        PasswordHash passwordHash = new PasswordHash(passwordEncoder.encode(command.rawPassword()));
        DisplayName displayName = UserProfileUtils.toDisplayName(command.displayName());
        AvatarUrl avatarUrl = UserProfileUtils.toAvatarUrl(command.avatarUrl());

        User user = User.register(accountName, passwordHash, displayName, avatarUrl);
        if (Boolean.FALSE.equals(command.active())) {
            user.deactivate();
        }
        User saved = userWriteRepository.save(user);

        List<Role> roles = resolveRolesForCreate(command.roleIds());
        if (!roles.isEmpty()) {
            List<UserRole> assignments = roles.stream()
                    .map(role -> UserRole.create(saved.getId(), role, command.actorId()))
                    .toList();
            userRoleWriteRepository.saveAll(assignments);
        }
        return new UserWithRoles(saved, roles);
    }

    @Override
    public UserWithRoles updateUser(UpdateUserCommand command) {
        if (command == null || command.userId() == null) {
            throw new ValidationException("User ID must not be null");
        }
        User user = userQueryRepository.findById(command.userId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        DisplayName newDisplayName = command.displayName() != null
                ? UserProfileUtils.toDisplayName(command.displayName())
                : user.getDisplayName();
        AvatarUrl newAvatarUrl = command.avatarUrl() != null
                ? UserProfileUtils.toAvatarUrl(command.avatarUrl())
                : user.getAvatarUrl();
        user.updateProfile(newDisplayName, newAvatarUrl);

        applyStatusChange(user, command.active(), command.actorId());
        List<Role> finalRoles = syncUserRoles(user, command.roleIds(), command.actorId());

        User saved = userWriteRepository.save(user);
        return new UserWithRoles(saved, finalRoles);
    }

    private void applyStatusChange(User user, Boolean active, UUID actorId) {
        if (active == null || active == user.isActive()) {
            return;
        }
        if (active) {
            user.activate();
        } else {
            deactivateWithGuards(user, actorId);
        }
    }

    private void deactivateWithGuards(User user, UUID actorId) {
        if (actorId != null && actorId.equals(user.getId())) {
            throw new BusinessRuleViolationException("You cannot disable your own account");
        }
        superAdminGuard.assertNotLastSuperAdminUser(user.getId());
        user.deactivate();
    }

    private List<Role> syncUserRoles(User user, Set<UUID> roleIds, UUID actorId) {
        if (roleIds == null) {
            return sortByRoleCode(roleQueryRepository.findAllActiveByUserId(user.getId()));
        }
        List<Role> finalRoles = resolveActiveRoles(roleIds);
        Set<UUID> desiredRoleIds = finalRoles.stream()
                .map(Role::getId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        List<UUID> currentRoleIds = roleQueryRepository.findAllActiveRoleIdsByUserId(user.getId());
        List<UUID> roleIdsToRemove = currentRoleIds.stream()
                .filter(roleId -> !desiredRoleIds.contains(roleId))
                .toList();
        if (!roleIdsToRemove.isEmpty()) {
            superAdminGuard.assertNotLastSuperAdminAfterRemovingRoles(user.getId(), roleIdsToRemove);
            userRoleWriteRepository.deleteByUserIdAndRoleIdIn(user.getId(), roleIdsToRemove);
        }
        List<UserRole> toAdd = finalRoles.stream()
                .filter(role -> !currentRoleIds.contains(role.getId()))
                .map(role -> UserRole.create(user.getId(), role, actorId))
                .toList();
        if (!toAdd.isEmpty()) {
            userRoleWriteRepository.saveAll(toAdd);
        }
        return finalRoles;
    }

    @Override
    @Transactional(readOnly = true)
    public UserWithRoles getUserDetails(UUID userId) {
        if (userId == null) {
            throw new ValidationException("User ID must not be null");
        }
        User user = userQueryRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return new UserWithRoles(user, sortByRoleCode(roleQueryRepository.findAllActiveByUserId(userId)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Role> getUserRoles(UUID userId) {
        return getUserDetails(userId).roles();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UserWithRoles> searchUsers(UserSearchCriteria criteria) {
        Page<User> users = userQueryRepository.findAll(
                UserSpecification.search(criteria),
                criteria != null ? criteria.toPageable() : Pageable.unpaged()
        );
        if (users.isEmpty()) {
            return users.map(user -> new UserWithRoles(user, List.of()));
        }
        List<UUID> userIds = users.getContent().stream().map(User::getId).toList();
        Map<UUID, List<Role>> rolesByUser = new HashMap<>();
        for (Object[] row : roleQueryRepository.findActiveRoleAssignmentsByUserIds(userIds)) {
            UUID userId = (UUID) row[0];
            Role role = (Role) row[1];
            rolesByUser.computeIfAbsent(userId, key -> new ArrayList<>()).add(role);
        }
        return users.map(user -> new UserWithRoles(user, rolesByUser.getOrDefault(user.getId(), List.of())));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<User> findUserById(FindByIdCommand command) {
        return userQueryRepository.findById(command.userId());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<User> findUserByAccountName(FindByAccountNameCommand command) {
        if (command.accountName() == null) {
            return Optional.empty();
        }
        return userQueryRepository.findByAccountName(new AccountName(command.accountName()));
    }

    @Override
    @Transactional(
            propagation = Propagation.REQUIRES_NEW,
            noRollbackFor = {UnauthenticatedException.class, AccountLockedException.class}
    )
    // TODO: Tạo một Command DTO riêng cho Function này
    public User verifyCredentials(FindByAccountNameCommand command, String rawPassword) {
        Optional<User> maybeUser = findUserByAccountName(command);

        // Đảm bảo kể cả khi người dùng không tồn tại, thời gian phản hồi vẫn giống nhau để tránh hacker lợi dụng timing attack
        if (maybeUser.isEmpty()) {
            passwordEncoder.matches(rawPassword, dummyHash);
            throw new UnauthenticatedException("Invalid credentials");
        }

        User user = maybeUser.get();
        boolean passwordMatches = passwordEncoder.matches(rawPassword, user.getPasswordHash().value());
        if (user.isLocked()) {
            if (passwordMatches) {
                throw new AccountLockedException("Account is locked");
            }
            throw new UnauthenticatedException("Invalid credentials");
        }
        if (!user.isActive()) {
            throw new UnauthenticatedException("Invalid credentials");
        }
        if (!passwordMatches) {
            user.recordFailedLogin();
            userWriteRepository.save(user);
            throw new UnauthenticatedException("Invalid credentials");
        }
        if (passwordEncoder.upgradeEncoding(user.getPasswordHash().value())) {
            user.changePassword(new PasswordHash(passwordEncoder.encode(rawPassword)));
            userWriteRepository.save(user);
        }
        return user;
    }

    @Override
    @Transactional(readOnly = true)
    public void checkAvailableUser(CheckAvailableUserCommand command) {
        if (command == null || command.userId() == null) {
            throw new UnauthenticatedException("Invalid user identity");
        }

        User user = userQueryRepository
                .findById(command.userId())
                .orElseThrow(() -> new UnauthenticatedException("Invalid credentials"));

        if (!user.isActive()) {
            throw new UnauthenticatedException("Invalid credentials");
        }

        if (user.isLocked()) {
            throw new UnauthenticatedException("Invalid credentials");
        }
    }

    @Override
    public void softDelete(SoftDeleteUserCommand command) {
        softDeleteUser(command.userId(), command.deletedBy());
    }

    @Override
    public void softDeleteUser(UUID userId, UUID deletedBy) {
        if (userId == null) {
            throw new ValidationException("ID must not be null");
        }
        if (deletedBy != null && deletedBy.equals(userId)) {
            throw new BusinessRuleViolationException("You cannot delete your own account");
        }
        User user = userQueryRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        superAdminGuard.assertNotLastSuperAdminUser(userId);
        user.softDelete(deletedBy);
        userWriteRepository.save(user);
    }

    @Override
    public void deleteOwnAccount(UUID userId) {
        if (userId == null) {
            throw new ValidationException("ID must not be null");
        }
        User user = userQueryRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        superAdminGuard.assertNotLastSuperAdminUser(userId);
        user.softDelete(userId);
        userWriteRepository.save(user);
    }

    @Override
    public void hardDeleteUser(UUID userId) {
        if (userId == null) {
            throw new ValidationException("ID must not be null");
        }
        if (!userQueryRepository.existsByIdWithDeleted(userId)) {
            throw new ResourceNotFoundException("User not found");
        }
        userWriteRepository.deleteById(userId);
    }

    @Override
    public void toggleStatus(ToggleUserStatusCommand command) {
        if (command == null || command.userId() == null) {
            throw new ValidationException("User ID must not be null");
        }
        User user = userQueryRepository.findById(command.userId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (command.active()) {
            user.activate();
        } else {
            deactivateWithGuards(user, command.actorId());
        }

        userWriteRepository.save(user);
    }

    @Override
    public void recordSuccessfulLogin(RecordSuccessfulLoginCommand command) {
        User user = userQueryRepository.findById(command.userId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        user.recordSuccessfulLogin();
        userWriteRepository.save(user);
    }

    @Override
    public void recordFailedLogin(RecordFailedLoginCommand command) {
        if (command.accountName() == null) {
            throw new IllegalArgumentException("Account name must not be null");
        }
        User user = userQueryRepository.findByAccountName(new AccountName(command.accountName()))
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        user.recordFailedLogin();
        userWriteRepository.save(user);
    }

    private List<Role> resolveRolesForCreate(Set<UUID> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            Role defaultRole = roleQueryRepository
                    .findActiveByCode(new RoleCode(authProperties.getDefaultRoleCode()))
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Default role not found: " + authProperties.getDefaultRoleCode()));
            return List.of(defaultRole);
        }
        return resolveActiveRoles(roleIds);
    }

    private List<Role> resolveActiveRoles(Set<UUID> roleIds) {
        Set<UUID> uniqueRoleIds = new LinkedHashSet<>(roleIds);
        if (uniqueRoleIds.isEmpty()) {
            return List.of();
        }
        List<Role> roles = roleQueryRepository.findAllActiveByIdIn(new ArrayList<>(uniqueRoleIds));
        if (roles.size() != uniqueRoleIds.size()) {
            throw new ResourceNotFoundException("One or more roles were not found");
        }
        return sortByRoleCode(roles);
    }

    private List<Role> sortByRoleCode(List<Role> roles) {
        if (roles == null) {
            return List.of();
        }
        return roles.stream()
                .sorted(Comparator.comparing(role -> role.getCode() == null ? "" : role.getCode().value()))
                .toList();
    }
}
