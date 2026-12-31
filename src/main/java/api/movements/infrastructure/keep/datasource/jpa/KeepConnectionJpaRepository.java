package api.movements.infrastructure.keep.datasource.jpa;

import api.movements.domain.keep.KeepConnection;
import org.springframework.data.jpa.repository.JpaRepository;

public interface KeepConnectionJpaRepository extends JpaRepository<KeepConnection, Long> {
}
