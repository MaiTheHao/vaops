package c4f.vannang.vaops.modules.identity.internal.service.impl;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import c4f.vannang.vaops.modules.identity.internal.domain.User;
import c4f.vannang.vaops.modules.identity.internal.domain.valueobject.AccountName;
import c4f.vannang.vaops.modules.identity.internal.domain.valueobject.AvatarUrl;
import c4f.vannang.vaops.modules.identity.internal.domain.valueobject.DisplayName;
import c4f.vannang.vaops.modules.identity.internal.domain.valueobject.PasswordHash;
import c4f.vannang.vaops.modules.identity.internal.dto.CheckAvailableUserCommand;
import c4f.vannang.vaops.modules.identity.internal.dto.FindByAccountNameCommand;
import c4f.vannang.vaops.modules.identity.internal.dto.FindByIdCommand;
import c4f.vannang.vaops.modules.identity.internal.dto.RecordFailedLoginCommand;
import c4f.vannang.vaops.modules.identity.internal.dto.RecordSuccessfulLoginCommand;
import c4f.vannang.vaops.modules.identity.internal.dto.RegisterCommand;
import c4f.vannang.vaops.modules.identity.internal.dto.SoftDeleteUserCommand;
import c4f.vannang.vaops.modules.identity.internal.dto.ToggleUserStatusCommand;
import c4f.vannang.vaops.modules.identity.internal.dto.UserSearchCriteria;
import c4f.vannang.vaops.modules.identity.internal.repository.UserQueryRepository;
import c4f.vannang.vaops.modules.identity.internal.repository.UserWriteRepository;
import c4f.vannang.vaops.modules.identity.internal.repository.spec.UserSpecification;
import c4f.vannang.vaops.modules.identity.internal.service.UserService;
import c4f.vannang.vaops.shared.exception.AccountLockedException;
import c4f.vannang.vaops.shared.exception.ResourceAlreadyExistsException;
import c4f.vannang.vaops.shared.exception.ResourceNotFoundException;
import c4f.vannang.vaops.shared.exception.UnauthenticatedException;
import c4f.vannang.vaops.shared.exception.ValidationException;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
class UserServiceImpl implements UserService {

    private final UserQueryRepository userQueryRepository;
    private final UserWriteRepository userWriteRepository;
    private final PasswordEncoder passwordEncoder;

    // Prevent timing attacks when account does not exist
    private static final String DUMMY_HASH = "$2a$10$7EqJtq98hPqEX7fNZaFWoOhi8Lh5W4YN8V8k9w9V3d5zP2Vx1bG0y";

    @Override
    public User register(RegisterCommand dto) {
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
    @Transactional(readOnly = true)
    public Page<User> searchUsers(UserSearchCriteria criteria) {
        return userQueryRepository.findAll(
                UserSpecification.search(criteria),
                criteria != null ? criteria.toPageable() : org.springframework.data.domain.Pageable.unpaged()
        );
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
            passwordEncoder.matches(rawPassword, DUMMY_HASH);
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
        User user = userQueryRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        user.softDelete(deletedBy);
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
        User user = userQueryRepository.findById(command.userId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (command.active()) {
            user.activate();
        } else {
            user.deactivate();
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
}
