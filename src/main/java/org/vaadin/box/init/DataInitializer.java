package org.vaadin.box.init;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.vaadin.box.entity.BoxEntity;
import org.vaadin.box.entity.BoxState;
import org.vaadin.box.entity.ItemEntity;
import org.vaadin.box.entity.ItemRequest;
import org.vaadin.box.repository.BoxRepository;
import org.vaadin.box.repository.ItemRepository;
import org.vaadin.box.service.BoxService;
import org.vaadin.box.service.ItemService;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final BoxService boxService;
    private final ItemService itemService;
    private final BoxRepository boxRepository;
    private final ItemRepository itemRepository;

    @Override
    @Transactional
    public void run(String... args) {
        log.info("🚀 Starting data initialization...");

        try {
            // Clear existing data
            clearAllData();

            // Create basic boxes
            createBasicBoxes();

            // Create items with valid names and codes
            createValidItems();

            // Load items into boxes
            loadItemsIntoBoxes();

            // Create complex scenarios (each wrapped in try-catch to prevent transaction rollback)
            createComplexScenarios();

            log.info("✅ Data initialization complete!");
            printStatistics();

        } catch (Exception e) {
            log.error("Fatal error during initialization: {}", e.getMessage(), e);
            throw e;
        }
    }

    private void clearAllData() {
        log.info("🧹 Clearing existing data...");
        itemRepository.deleteAll();
        boxRepository.deleteAll();
    }

    private void createBasicBoxes() {
        log.info("📦 Creating basic boxes...");

        // Create 5 boxes in IDLE state
        for (int i = 1; i <= 5; i++) {
            try {
                BoxEntity box = boxService.createBox();
                log.debug("Created box {}: {}", i, box.getTxref());
            } catch (Exception e) {
                log.error("Failed to create box {}: {}", i, e.getMessage());
            }
        }
    }

    private void createValidItems() {
        log.info("📦 Creating items with valid names and codes...");

        // Item data with VALID names (no spaces, only letters/numbers/hyphens/underscores)
        // and VALID codes (only uppercase, numbers, underscores)
        String[][] itemsData = {
                {"Laptop", "150.0", "ELEC_LPT_001"},
                {"Mouse", "85.0", "ELEC_MSE_002"},
                {"Keyboard", "95.5", "ELEC_KBD_003"},
                {"Monitor", "120.0", "ELEC_MON_004"},
                {"Headphones", "45.0", "ELEC_HDP_005"},
                {"USB-Cable", "20.0", "ELEC_USB_006"},
                {"Phone", "180.0", "ELEC_PHN_007"},
                {"Tablet", "250.0", "ELEC_TAB_008"},
                {"Charger", "60.0", "ELEC_CHG_009"},
                {"Power-Bank", "100.0", "ELEC_PWB_010"},
                {"Book", "300.0", "BOOK_001"},
                {"Notebook", "150.0", "STNRY_NB_001"},
                {"Pen-Set", "50.0", "STNRY_PEN_001"},
                {"Desk-Lamp", "200.0", "HOME_LMP_001"},
                {"Coffee-Mug", "100.0", "HOME_MUG_001"},
                {"Water-Bottle", "120.0", "HOME_WTR_001"},
                {"Backpack", "400.0", "BAG_BKP_001"},
                {"T-Shirt", "80.0", "CLOTH_TSH_001"},
                {"Jeans", "250.0", "CLOTH_JNS_001"},
                {"Shoes", "350.0", "CLOTH_SHO_001"},
                {"Watch", "45.0", "ACC_WTC_001"},
                {"Sunglasses", "35.0", "ACC_SUN_001"},
                {"Wallet", "60.0", "ACC_WLT_001"},
                {"Gloves", "40.0", "ACC_GLV_001"},
                {"Scarf", "30.0", "ACC_SCF_001"}
        };

        for (String[] itemData : itemsData) {
            try {
                itemService.createItem(
                        itemData[0],
                        Double.parseDouble(itemData[1]),
                        itemData[2]
                );
                log.debug("Created item: {} ({})", itemData[0], itemData[2]);
            } catch (Exception e) {
                log.warn("Could not create item {}: {}", itemData[0], e.getMessage());
            }
        }
    }

    private void loadItemsIntoBoxes() {
        log.info("📦 Loading items into boxes...");

        List<BoxEntity> allBoxes = boxRepository.findAll();
        List<ItemEntity> allItems = itemRepository.findAll();

        if (allBoxes.isEmpty() || allItems.isEmpty()) {
            log.warn("No boxes or items available to load");
            return;
        }

        // Add items to first box
        if (!allBoxes.isEmpty()) {
            BoxEntity firstBox = allBoxes.get(0);
            try {
                // Transition to LOADING first
                boxService.updateBoxState(firstBox.getTxref(), BoxState.LOADING);

                // Add first 3 items
                int itemsToAdd = Math.min(3, allItems.size());
                for (int i = 0; i < itemsToAdd; i++) {
                    try {
                        boxService.addItem(firstBox.getTxref(), String.valueOf(allItems.get(i).getItemId()));
                        log.debug("Added item {} to box {}", allItems.get(i).getCode(), firstBox.getTxref());
                    } catch (Exception e) {
                        log.warn("Could not add item: {}", e.getMessage());
                    }
                }
            } catch (Exception e) {
                log.warn("Could not load items into first box: {}", e.getMessage());
            }
        }

        // Add items to second box if exists
        if (allBoxes.size() > 1) {
            BoxEntity secondBox = allBoxes.get(1);
            try {
                boxService.updateBoxState(secondBox.getTxref(), BoxState.LOADING);

                int startIndex = Math.min(3, allItems.size());
                int endIndex = Math.min(6, allItems.size());
                for (int i = startIndex; i < endIndex; i++) {
                    try {
                        boxService.addItem(secondBox.getTxref(), String.valueOf(allItems.get(i).getItemId()));
                        log.debug("Added item {} to box {}", allItems.get(i).getCode(), secondBox.getTxref());
                    } catch (Exception e) {
                        log.warn("Could not add item: {}", e.getMessage());
                    }
                }
            } catch (Exception e) {
                log.warn("Could not load items into second box: {}", e.getMessage());
            }
        }
    }

    private void createComplexScenarios() {
        log.info("🎭 Creating complex scenarios...");

        List<ItemEntity> allItems = itemRepository.findAll();

        // Scenario 1: Create a box and seal it
        try {
            BoxEntity box = boxService.createBox();
            boxService.updateBoxState(box.getTxref(), BoxState.LOADING);

            if (!allItems.isEmpty()) {
                boxService.addItem(box.getTxref(), String.valueOf(allItems.get(0).getItemId()));
                boxService.sealBox(box.getTxref());
                log.info("Created and sealed box: {}", box.getTxref());
            } else {
                log.warn("No items available to seal box");
            }
        } catch (Exception e) {
            log.warn("Could not create sealed box: {}", e.getMessage());
        }

        // Scenario 2: Create a box in DELIVERING state
        try {
            BoxEntity box = boxService.createBox();
            boxService.updateBoxState(box.getTxref(), BoxState.LOADING);

            if (allItems.size() > 1) {
                boxService.addItem(box.getTxref(), String.valueOf(allItems.get(1).getItemId()));
                boxService.sealBox(box.getTxref());
                boxService.updateBoxState(box.getTxref(), BoxState.DELIVERING);
                log.info("Created delivering box: {}", box.getTxref());
            } else {
                log.warn("Not enough items for delivering box");
            }
        } catch (Exception e) {
            log.warn("Could not create delivering box: {}", e.getMessage());
        }

        // Scenario 3: Create a box with multiple items using batch operation
        try {
            List<ItemRequest> items = new ArrayList<>();
            items.add(new ItemRequest("Gaming-Mouse", 85.0, "GAME_MSE_001"));
            items.add(new ItemRequest("Mech-Keyboard", 95.0, "GAME_KBD_001"));
            items.add(new ItemRequest("Gaming-Headset", 120.0, "GAME_HDP_001"));

            // First create a box and transition to LOADING
            BoxEntity box = boxService.createBox();
            boxService.updateBoxState(box.getTxref(), BoxState.LOADING);

            // Then add items using the existing method
            for (ItemRequest item : items) {
                boxService.createAndAddItem(box.getTxref(), item.getName(), item.getWeight(), item.getCode());
            }

            log.info("Created box with multiple items: {}", box.getTxref());
        } catch (Exception e) {
            log.warn("Could not create batch items box: {}", e.getMessage());
        }

        // Scenario 4: Auto-create and add item to random box
        try {
            BoxEntity box = boxService.autoCreateAndAddItem("Smart-Watch", 55.0, "AUTO_WTC_001");
            log.info("Auto-created item in box: {}", box.getTxref());
        } catch (Exception e) {
            log.warn("Could not auto-create item: {}", e.getMessage());
        }

        // Scenario 5: Box with battery management
        try {
            BoxEntity box = boxService.createBox();
            boxService.drainBattery(box.getTxref(), 30);
            boxService.chargeBattery(box.getTxref(), 15);
            log.info("Box with managed battery: {} ({}%)",
                    box.getTxref(), boxService.getBatteryLevel(box.getTxref()));
        } catch (Exception e) {
            log.warn("Could not create battery scenario: {}", e.getMessage());
        }
    }

    private void printStatistics() {
        log.info("📊 Final Statistics:");

        long boxCount = boxRepository.count();
        long itemCount = itemRepository.count();

        log.info("   Total Boxes: {}", boxCount);
        log.info("   Total Items: {}", itemCount);

        if (boxCount > 0) {
            // State distribution
            for (BoxState state : BoxState.values()) {
                long count = boxRepository.findByBoxState(state).size();
                if (count > 0) {
                    log.info("   Boxes in {}: {}", state, count);
                }
            }

            // Items in boxes vs standalone
            List<ItemEntity> allItems = itemRepository.findAll();
            long itemsInBoxes = allItems.stream()
                    .filter(item -> item.getBox() != null)
                    .count();
            log.info("   Items in boxes: {}", itemsInBoxes);
            log.info("   Standalone items: {}", itemCount - itemsInBoxes);

            // Weight statistics
            double totalWeight = boxRepository.findAll().stream()
                    .mapToDouble(BoxEntity::getBoxWeight)
                    .sum();
            log.info("   Total weight across all boxes: {}g", String.format("%.2f", totalWeight));

            // Battery statistics
            double avgBattery = boxRepository.findAll().stream()
                    .mapToDouble(box -> box.getBattery().getBatteryLevel())
                    .average()
                    .orElse(0);
            log.info("   Average battery level: {}%", String.format("%.1f", avgBattery));
        }
    }
}