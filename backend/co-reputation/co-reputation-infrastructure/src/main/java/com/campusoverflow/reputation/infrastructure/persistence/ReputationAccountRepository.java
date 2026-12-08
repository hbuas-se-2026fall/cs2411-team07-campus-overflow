package com.campusoverflow.reputation.infrastructure.persistence;

import com.campusoverflow.reputation.domain.ReputationAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface ReputationAccountRepository extends JpaRepository<ReputationAccount, Long> {
    Optional<ReputationAccount> findByUserId(Long userId);
}
