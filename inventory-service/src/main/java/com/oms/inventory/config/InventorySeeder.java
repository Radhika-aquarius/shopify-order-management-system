package com.oms.inventory.config;

import com.oms.inventory.entity.Inventory;
import com.oms.inventory.repository.InventoryRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class InventorySeeder {

    @Bean
    CommandLineRunner seed(InventoryRepository repo) {
        return args -> {
            if (repo.findBySku("DEMO-SKU").isEmpty()) {
                Inventory inv = new Inventory();
                inv.setSku("DEMO-SKU");
                inv.setOnHand(100);
                inv.setReserved(0);
                repo.save(inv);
            }
        };
    }
}
