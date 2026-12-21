package c4f.vannang.vaops.module.iam.internal.repository;

import c4f.vannang.vaops.module.iam.internal.domain.User;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.AccountName;
import c4f.vannang.vaops.shared.repository.BaseSoftDeletableQueryRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserQueryRepository extends BaseSoftDeletableQueryRepository<User, UUID> {

  @Query("SELECT u FROM User u WHERE u.accountName = :accountName AND u.deletedAt IS NULL")
  Optional<User> findByAccountName(@Param("accountName") AccountName accountName);

  @Query("SELECT u FROM User u WHERE u.accountName = :accountName AND u.active = true AND u.deletedAt IS NULL")
  Optional<User> findActiveByAccountName(@Param("accountName") AccountName accountName);

  @Query("SELECT CASE WHEN COUNT(u) > 0 THEN true ELSE false END FROM User u WHERE u.accountName = :accountName AND u.active = true AND u.deletedAt IS NULL")
  boolean existsActiveByAccountName(@Param("accountName") AccountName accountName);

  @Query("SELECT CASE WHEN COUNT(u) > 0 THEN true ELSE false END FROM User u WHERE u.accountName = :accountName AND u.deletedAt IS NULL")
  boolean existsByAccountName(@Param("accountName") AccountName accountName);

  @Query("SELECT COUNT(u) FROM User u WHERE u.deletedAt IS NULL")
  long countNotDeleted();

  @Query("SELECT COUNT(u) FROM User u WHERE u.deletedAt IS NULL AND u.active = true")
  long countActiveNotDeleted();

  @Query("SELECT u FROM User u WHERE u.deletedAt IS NULL ORDER BY u.createdAt DESC, u.accountName ASC")
  List<User> findRecentUsers(Pageable pageable);

  @Query("SELECT u FROM User u WHERE u.deletedAt IS NULL AND u.lastLoginAt IS NOT NULL ORDER BY u.lastLoginAt DESC, u.accountName ASC")
  List<User> findRecentLogins(Pageable pageable);
}
