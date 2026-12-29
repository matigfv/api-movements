package api.m2.movements.infrastructure.keep.datasource.jpa;

import api.m2.movements.domain.keep.KeepConnection;
import org.springframework.data.jpa.repository.JpaRepository;

public interface KeepConnectionJpaRepository extends JpaRepository<KeepConnection, Long> {
}
