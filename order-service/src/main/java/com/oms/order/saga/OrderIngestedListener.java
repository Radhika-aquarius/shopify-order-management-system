package com.oms.order.saga;

import com.oms.order.service.OrderService.OrderIngested;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Kicks off the fulfillment saga only AFTER the order-ingest transaction commits, so the saga
 * never reads an uncommitted order. Lives in its own bean (not OrderService) to keep the
 * dependency one-directional: saga -> OrderService, never back. Avoids a constructor cycle.
 */
@Component
public class OrderIngestedListener {

    private final FulfillmentSaga saga;

    public OrderIngestedListener(FulfillmentSaga saga) {
        this.saga = saga;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOrderIngested(OrderIngested event) {
        saga.start(event.orderId());
    }
}
