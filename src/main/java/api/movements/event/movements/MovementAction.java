package api.movements.event.movements;

public enum MovementAction {
    CREATED("created"),
    UPDATED("updated"),
    DELETED("deleted");

    private final String routingSuffix;

    MovementAction(String routingSuffix) {
        this.routingSuffix = routingSuffix;
    }

    public String routingKey() {
        return "movement." + routingSuffix;
    }
}
