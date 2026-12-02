package api.m2.movements.shared.websocket;


public interface MessageInterface {
    void publish(Object result, String topic, EventType eventType);
}
