package com.oms.inventory.controller;

import com.oms.inventory.service.InventoryService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/inventory")
public class InventoryController {

    private final InventoryService inventory;

    public InventoryController(InventoryService inventory) {
        this.inventory = inventory;
    }

    @GetMapping("/{sku}/availability")
    public ResponseEntity<?> availability(@PathVariable String sku) {
        Integer avail = inventory.cachedAvailability(sku);
        if (avail == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(java.util.Map.of("sku", sku, "available", avail));
    }
}
