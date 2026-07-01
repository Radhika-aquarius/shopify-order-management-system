package com.oms.analytics.repository;

import com.oms.analytics.entity.SalesRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface SalesRecordRepository extends JpaRepository<SalesRecord, Long> {

    boolean existsByShopifyOrderId(String shopifyOrderId);

    List<SalesRecord> findByOccurredAtBetween(Instant from, Instant to);

    @Query("select count(s), coalesce(sum(s.amount),0) from SalesRecord s " +
           "where s.occurredAt between :from and :to")
    Object[] summarize(@Param("from") Instant from, @Param("to") Instant to);
}
