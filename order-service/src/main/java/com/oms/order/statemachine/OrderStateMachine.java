package com.oms.order.statemachine;

import com.oms.order.entity.OrderStatus;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/**
 * State pattern: encodes the legal order-lifecycle transitions in one place so callers
 * (webhook handlers, the saga, the manual PATCH endpoint) can't drive the order into an
 * invalid state. Payment and fulfillment dimensions have their own rules and are not gated
 * here -- this guards only the lifecycle dimension.
 */
@Component
public class OrderStateMachine {

    private static final Map<OrderStatus, Set<OrderStatus>> TRANSITIONS = new EnumMap<>(OrderStatus.class);

    static {
        TRANSITIONS.put(OrderStatus.CREATED, Set.of(
                OrderStatus.PROCESSING, OrderStatus.ON_HOLD, OrderStatus.CANCELLED));
        TRANSITIONS.put(OrderStatus.PROCESSING, Set.of(
                OrderStatus.PARTIALLY_SHIPPED, OrderStatus.SHIPPED, OrderStatus.ON_HOLD, OrderStatus.CANCELLED));
        TRANSITIONS.put(OrderStatus.PARTIALLY_SHIPPED, Set.of(
                OrderStatus.SHIPPED, OrderStatus.DELIVERED, OrderStatus.RTO));
        TRANSITIONS.put(OrderStatus.SHIPPED, Set.of(
                OrderStatus.DELIVERED, OrderStatus.RTO));
        TRANSITIONS.put(OrderStatus.ON_HOLD, Set.of(
                OrderStatus.PROCESSING, OrderStatus.CANCELLED));
        TRANSITIONS.put(OrderStatus.DELIVERED, Set.of()); // terminal (refunds tracked on payment dim)
        TRANSITIONS.put(OrderStatus.CANCELLED, Set.of());
        TRANSITIONS.put(OrderStatus.RTO, Set.of(OrderStatus.CANCELLED));
    }

    public boolean canTransition(OrderStatus from, OrderStatus to) {
        return TRANSITIONS.getOrDefault(from, Set.of()).contains(to);
    }

    public void assertTransition(OrderStatus from, OrderStatus to) {
        if (!canTransition(from, to)) {
            throw new IllegalStateException("Illegal order transition: " + from + " -> " + to);
        }
    }
}
