package api.m2.movements.domain.keep;

import java.util.Optional;

public interface KeepConnectionRepository {

    Optional<KeepConnection> findById(Long workspaceId);

    KeepConnection save(KeepConnection connection);

    void delete(KeepConnection connection);
}
