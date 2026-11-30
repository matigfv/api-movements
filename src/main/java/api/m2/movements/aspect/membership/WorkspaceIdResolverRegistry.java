package api.m2.movements.aspect.membership;

import api.m2.movements.enums.MembershipDomain;
import api.m2.movements.exceptions.EntityNotFoundException;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class WorkspaceIdResolverRegistry {

    private final EntityManager entityManager;

    public Long resolve(MembershipDomain domain, Long entityId) {
        var entity = entityManager.find(domain.entityType(), entityId);
        if (entity == null) {
            throw new EntityNotFoundException(domain.notFoundMessage() + ": " + entityId);
        }
        return entity.getWorkspaceId();
    }
}
