package com.oms.order.repository;

import com.oms.order.entity.InboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InboxEventRepository extends JpaRepository<InboxEvent, Long> {
    boolean existsBySourceAndEventId(String source, String eventId);
}
