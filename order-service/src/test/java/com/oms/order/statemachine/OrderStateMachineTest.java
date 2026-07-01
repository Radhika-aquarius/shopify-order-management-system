package com.oms.order.statemachine;

import com.oms.order.entity.OrderStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OrderStateMachineTest {

    private final OrderStateMachine sm = new OrderStateMachine();

    @Test
    void allowsCreatedToProcessing() {
        assertTrue(sm.canTransition(OrderStatus.CREATED, OrderStatus.PROCESSING));
    }

    @Test
    void rejectsDeliveredToProcessing() {
        assertFalse(sm.canTransition(OrderStatus.DELIVERED, OrderStatus.PROCESSING));
    }

    @Test
    void rejectsCreatedToDeliveredSkippingShipment() {
        assertFalse(sm.canTransition(OrderStatus.CREATED, OrderStatus.DELIVERED));
    }

    @Test
    void assertTransitionThrowsOnIllegal() {
        assertThrows(IllegalStateException.class,
                () -> sm.assertTransition(OrderStatus.CANCELLED, OrderStatus.PROCESSING));
    }
}
