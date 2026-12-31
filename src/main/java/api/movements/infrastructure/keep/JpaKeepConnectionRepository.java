package api.movements.infrastructure.keep;

import api.movements.domain.keep.KeepConnection;
import api.movements.domain.keep.KeepConnectionRepository;
import api.movements.infrastructure.keep.datasource.jpa.KeepConnectionJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JpaKeepConnectionRepository implements KeepConnectionRepository {

    private final KeepConnectionJpaRepository jpa;

    @Override
    public Optional<KeepConnection> findById(Long workspaceId) {
        return this.jpa.findById(workspaceId);
    }

    @Override
    public KeepConnection save(KeepConnection connection) {
        return this.jpa.save(connection);
    }

    @Override
    public void delete(KeepConnection connection) {
        this.jpa.delete(connection);
    }
}
