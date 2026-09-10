package romance.planet.project.repository;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import romance.planet.project.domain.user.User;

public interface UserRepository extends JpaRepository<User, UUID> {
    boolean existsByEmail(String email);
}
