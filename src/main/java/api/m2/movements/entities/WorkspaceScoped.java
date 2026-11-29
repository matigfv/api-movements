package api.m2.movements.entities;

/**
 * Entidad que pertenece a un workspace. Es lo único que necesita
 * {@code WorkspaceIdResolverRegistry} para autorizar una operación sobre ella por id: sumar un
 * dominio de membership es implementar esto y agregar un valor a {@code MembershipDomain}.
 */
public interface WorkspaceScoped {

    Long getWorkspaceId();
}
