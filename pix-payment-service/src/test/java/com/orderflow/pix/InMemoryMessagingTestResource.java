package com.orderflow.pix;

import io.quarkus.test.common.QuarkusTestResourceLifecycleManager;
import io.smallrye.reactive.messaging.memory.InMemoryConnector;

import java.util.HashMap;
import java.util.Map;

public class InMemoryMessagingTestResource implements QuarkusTestResourceLifecycleManager {

    @Override
    public Map<String, String> start() {
        Map<String, String> props = new HashMap<>();
        props.putAll(InMemoryConnector.switchIncomingChannelsToInMemory("order-created-in"));
        props.putAll(InMemoryConnector.switchOutgoingChannelsToInMemory("payment-results-out"));
        return props;
    }

    @Override
    public void stop() {
        InMemoryConnector.clear();
    }
}
