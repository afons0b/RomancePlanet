package romance.planet.project.repository;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import romance.planet.project.domain.auth.RefreshSession;

public interface RefreshSessionRepository extends JpaRepository<RefreshSession, UUID> {
}
