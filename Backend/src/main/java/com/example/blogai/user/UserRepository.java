package com.example.blogai.user;

import com.example.blogai.user.entity.AccountStatus;
import com.example.blogai.user.entity.AuthProvider;
import com.example.blogai.user.entity.User;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmail(String email);

    Optional<User> findByProviderIdAndProvider(String providerId, AuthProvider provider);

    /** Admin user list: name or email contains {@code q} (lower case, "" = all), newest first. */
    @Query("""
            SELECT u FROM User u
            WHERE u.status IN :statuses
              AND (LOWER(u.fullName) LIKE CONCAT('%', :q, '%') OR LOWER(u.email) LIKE CONCAT('%', :q, '%'))
            ORDER BY u.createdAt DESC
            """)
    Page<User> searchForAdmin(@Param("q") String q,
                              @Param("statuses") Collection<AccountStatus> statuses,
                              Pageable pageable);

    long countByCreatedAtAfter(Instant after);

    long countByStatus(AccountStatus status);

    /**
     * Tìm kiếm user theo fullName (case-insensitive, partial match). Không tìm theo email,
     * vì như vậy dò được email của người khác (audit 28/11 S-1).
     * Loại trừ chính user đang tìm kiếm khỏi kết quả.
     */
    @Query("""
            SELECT u FROM User u
            WHERE u.id != :excludeId
              AND LOWER(u.fullName) LIKE LOWER(CONCAT('%', :keyword, '%'))
            ORDER BY u.fullName ASC
            """)
    Page<User> searchByKeyword(
            @Param("keyword") String keyword,
            @Param("excludeId") UUID excludeId,
            Pageable pageable
    );
}

