package ca.yorku.greendriveev.repository;

import ca.yorku.greendriveev.model.AccountProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface AccountProfileRepository extends JpaRepository<AccountProfile, Long> {
    Optional<AccountProfile> findByUserId(Long userId);
}
