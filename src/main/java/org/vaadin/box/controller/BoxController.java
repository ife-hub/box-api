package org.vaadin.box.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.vaadin.box.entity.*;
import org.vaadin.box.service.BoxService;
import org.vaadin.box.service.ItemService;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "Box API", description = "Manage delivery boxes, items, batteries, and state transitions")
public class BoxController {

    private final BoxService boxService;
    private final ItemService itemService;

    // ─── BOX ENDPOINTS ───────────────────────────────────────────────

    @Operation(summary = "Create a new box", description = "Creates a new empty box in IDLE state with a fully charged battery and two cameras.")
    @ApiResponse(responseCode = "201", description = "Box created successfully",
            content = @Content(schema = @Schema(implementation = BoxEntity.class)))
    @PostMapping("/boxes")
    public ResponseEntity<BoxEntity> createBox() {
        return ResponseEntity.status(HttpStatus.CREATED).body(boxService.createBox());
    }

    @Operation(summary = "Get all boxes", description = "Returns a list of all boxes regardless of state.")
    @ApiResponse(responseCode = "200", description = "List of boxes returned",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = BoxEntity.class))))
    @GetMapping("/boxes")
    public ResponseEntity<List<BoxEntity>> getAllBoxes() {
        return ResponseEntity.ok(boxService.getAllBoxes());
    }

    @Operation(summary = "Get available boxes", description = "Returns all boxes currently in IDLE state, available for loading.")
    @ApiResponse(responseCode = "200", description = "List of available boxes returned",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = BoxEntity.class))))
    @GetMapping("/boxes/available")
    public ResponseEntity<List<BoxEntity>> getAvailableBoxes() {
        return ResponseEntity.ok(boxService.getAvailableBoxes());
    }

    @Operation(summary = "Get a box", description = "Retrieves a single box by its numeric ID or txref (e.g. BOX-A1B2C3D4).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Box found",
                    content = @Content(schema = @Schema(implementation = BoxEntity.class))),
            @ApiResponse(responseCode = "404", description = "Box not found", content = @Content)
    })
    @GetMapping("/boxes/{identifier}")
    public ResponseEntity<BoxEntity> getBox(
            @Parameter(description = "Numeric box ID or txref string (e.g. BOX-A1B2C3D4)", example = "BOX-A1B2C3D4")
            @PathVariable String identifier) {
        return ResponseEntity.ok(boxService.getBox(identifier));
    }

    @Operation(summary = "Delete a box", description = "Deletes a box. Only boxes in IDLE state can be deleted.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Box deleted successfully", content = @Content),
            @ApiResponse(responseCode = "404", description = "Box not found", content = @Content),
            @ApiResponse(responseCode = "409", description = "Box is not in IDLE state", content = @Content)
    })
    @DeleteMapping("/boxes/{identifier}")
    public ResponseEntity<Void> deleteBox(
            @Parameter(description = "Numeric box ID or txref string", example = "BOX-A1B2C3D4")
            @PathVariable String identifier) {
        boxService.deleteBox(identifier);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Get box state", description = "Returns the current state of a box.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "State returned",
                    content = @Content(schema = @Schema(implementation = BoxState.class))),
            @ApiResponse(responseCode = "404", description = "Box not found", content = @Content)
    })
    @GetMapping("/boxes/{identifier}/state")
    public ResponseEntity<BoxState> getBoxState(
            @Parameter(description = "Numeric box ID or txref string", example = "BOX-A1B2C3D4")
            @PathVariable String identifier) {
        return ResponseEntity.ok(boxService.getBoxState(identifier));
    }

    @Operation(
            summary = "Update box state",
            description = """
                    Transitions the box to a new state. Allowed transitions:
                    - IDLE → LOADING
                    - LOADING → LOADED, IDLE
                    - LOADED → DELIVERING, LOADING, IDLE
                    - DELIVERING → DELIVERED, RETURNING
                    - DELIVERED → RETURNING
                    - RETURNING → IDLE, LOADED
                    
                    Battery must be above 25% to enter LOADING. Delivery and return operations drain the battery.
                    """)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "State updated successfully",
                    content = @Content(schema = @Schema(implementation = BoxEntity.class))),
            @ApiResponse(responseCode = "404", description = "Box not found", content = @Content),
            @ApiResponse(responseCode = "409", description = "Invalid state transition or insufficient battery", content = @Content)
    })
    @PatchMapping("/boxes/{identifier}/state")
    public ResponseEntity<BoxEntity> updateBoxState(
            @Parameter(description = "Numeric box ID or txref string", example = "BOX-A1B2C3D4")
            @PathVariable String identifier,
            @Parameter(description = "Target state to transition to", example = "LOADING")
            @RequestParam BoxState newState) {
        return ResponseEntity.ok(boxService.updateBoxState(identifier, newState));
    }

    @Operation(summary = "Seal a box", description = "Transitions a LOADING box to LOADED. The box must contain at least one item.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Box sealed successfully",
                    content = @Content(schema = @Schema(implementation = BoxEntity.class))),
            @ApiResponse(responseCode = "404", description = "Box not found", content = @Content),
            @ApiResponse(responseCode = "409", description = "Box is not in LOADING state or is empty", content = @Content)
    })
    @PostMapping("/boxes/{identifier}/seal")
    public ResponseEntity<BoxEntity> sealBox(
            @Parameter(description = "Numeric box ID or txref string", example = "BOX-A1B2C3D4")
            @PathVariable String identifier) {
        return ResponseEntity.ok(boxService.sealBox(identifier));
    }

    @Operation(summary = "Unseal a box", description = "Transitions a LOADED box back to LOADING so items can be added or removed.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Box unsealed successfully",
                    content = @Content(schema = @Schema(implementation = BoxEntity.class))),
            @ApiResponse(responseCode = "404", description = "Box not found", content = @Content),
            @ApiResponse(responseCode = "409", description = "Box is not in LOADED state", content = @Content)
    })
    @PostMapping("/boxes/{identifier}/unseal")
    public ResponseEntity<BoxEntity> unsealBox(
            @Parameter(description = "Numeric box ID or txref string", example = "BOX-A1B2C3D4")
            @PathVariable String identifier) {
        return ResponseEntity.ok(boxService.unsealBox(identifier));
    }

    // ─── BATTERY ENDPOINTS ───────────────────────────────────────────

    @Operation(summary = "Get battery level", description = "Returns the current battery percentage (0–100) for the specified box.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Battery level returned",
                    content = @Content(schema = @Schema(implementation = Integer.class))),
            @ApiResponse(responseCode = "404", description = "Box not found", content = @Content)
    })
    @GetMapping("/boxes/{identifier}/battery")
    public ResponseEntity<Integer> getBatteryLevel(
            @Parameter(description = "Numeric box ID or txref string", example = "BOX-A1B2C3D4")
            @PathVariable String identifier) {
        return ResponseEntity.ok(boxService.getBatteryLevel(identifier));
    }

    @Operation(summary = "Charge battery by amount", description = "Increases the battery level by the given amount. Caps at 100%. Amount must be between 1 and 100.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Battery charged",
                    content = @Content(schema = @Schema(implementation = BatteryEntity.class))),
            @ApiResponse(responseCode = "400", description = "Invalid charge amount (must be 1–100)", content = @Content),
            @ApiResponse(responseCode = "404", description = "Box not found", content = @Content)
    })
    @PatchMapping("/boxes/{identifier}/battery/charge")
    public ResponseEntity<BatteryEntity> chargeBattery(
            @Parameter(description = "Numeric box ID or txref string", example = "BOX-A1B2C3D4")
            @PathVariable String identifier,
            @Parameter(description = "Amount to charge (1–100)", example = "25")
            @RequestParam int amount) {
        return ResponseEntity.ok(boxService.chargeBattery(identifier, amount));
    }

    @Operation(summary = "Charge battery to full", description = "Sets the battery level to 100%.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Battery fully charged",
                    content = @Content(schema = @Schema(implementation = BatteryEntity.class))),
            @ApiResponse(responseCode = "404", description = "Box not found", content = @Content)
    })
    @PatchMapping("/boxes/{identifier}/battery/charge/full")
    public ResponseEntity<BatteryEntity> chargeToFull(
            @Parameter(description = "Numeric box ID or txref string", example = "BOX-A1B2C3D4")
            @PathVariable String identifier) {
        return ResponseEntity.ok(boxService.chargeToFull(identifier));
    }

    @Operation(summary = "Drain battery by amount", description = "Decreases the battery level by the given amount. Cannot drain below 0%.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Battery drained",
                    content = @Content(schema = @Schema(implementation = BatteryEntity.class))),
            @ApiResponse(responseCode = "400", description = "Drain amount must be positive", content = @Content),
            @ApiResponse(responseCode = "409", description = "Drain amount exceeds current battery level", content = @Content),
            @ApiResponse(responseCode = "404", description = "Box not found", content = @Content)
    })
    @PatchMapping("/boxes/{identifier}/battery/drain")
    public ResponseEntity<BatteryEntity> drainBattery(
            @Parameter(description = "Numeric box ID or txref string", example = "BOX-A1B2C3D4")
            @PathVariable String identifier,
            @Parameter(description = "Amount to drain (must be positive)", example = "20")
            @RequestParam int amount) {
        return ResponseEntity.ok(boxService.drainBattery(identifier, amount));
    }

    // ─── BOX ITEMS ENDPOINTS ─────────────────────────────────────────

    @Operation(summary = "Get items in a box", description = "Returns all items currently loaded in the specified box.")
    @ApiResponse(responseCode = "200", description = "Items returned",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = ItemEntity.class))))
    @GetMapping("/boxes/{identifier}/items")
    public ResponseEntity<List<ItemEntity>> getItemsByBox(
            @Parameter(description = "Numeric box ID or txref string", example = "BOX-A1B2C3D4")
            @PathVariable String identifier) {
        return ResponseEntity.ok(boxService.getItemsByBox(identifier));
    }

    @Operation(summary = "Count items in a box", description = "Returns the number of items currently in the specified box.")
    @ApiResponse(responseCode = "200", description = "Item count returned",
            content = @Content(schema = @Schema(implementation = Integer.class)))
    @GetMapping("/boxes/{identifier}/items/count")
    public ResponseEntity<Integer> getItemCount(
            @Parameter(description = "Numeric box ID or txref string", example = "BOX-A1B2C3D4")
            @PathVariable String identifier) {
        return ResponseEntity.ok(boxService.getItemCount(identifier));
    }

    @Operation(summary = "Get total item weight", description = "Returns the combined weight (in grams) of all items in the box.")
    @ApiResponse(responseCode = "200", description = "Total weight returned",
            content = @Content(schema = @Schema(implementation = Double.class)))
    @GetMapping("/boxes/{identifier}/items/weight")
    public ResponseEntity<Double> getTotalItemWeight(
            @Parameter(description = "Numeric box ID or txref string", example = "BOX-A1B2C3D4")
            @PathVariable String identifier) {
        return ResponseEntity.ok(boxService.getTotalItemWeight(identifier));
    }

    @Operation(summary = "Add an existing item to a box", description = "Assigns an existing item to a box. The box must be in LOADING state and have sufficient battery and remaining weight capacity.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Item added successfully",
                    content = @Content(schema = @Schema(implementation = BoxEntity.class))),
            @ApiResponse(responseCode = "404", description = "Box or item not found", content = @Content),
            @ApiResponse(responseCode = "409", description = "Box not in LOADING state, low battery, or weight limit exceeded", content = @Content)
    })
    @PostMapping("/boxes/{identifier}/items/{itemIdentifier}")
    public ResponseEntity<BoxEntity> addItem(
            @Parameter(description = "Numeric box ID or txref string", example = "BOX-A1B2C3D4")
            @PathVariable String identifier,
            @Parameter(description = "Numeric item ID, item code, or item name", example = "ITEM-001")
            @PathVariable String itemIdentifier) {
        return ResponseEntity.ok(boxService.addItem(identifier, itemIdentifier));
    }

    @Operation(summary = "Add multiple existing items to a box", description = "Assigns multiple existing items to a box in a single request. The box must be in LOADING state.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Items added successfully",
                    content = @Content(schema = @Schema(implementation = BoxEntity.class))),
            @ApiResponse(responseCode = "404", description = "Box or one or more items not found", content = @Content),
            @ApiResponse(responseCode = "409", description = "Box not in LOADING state, low battery, or weight limit exceeded", content = @Content)
    })
    @PostMapping("/boxes/{identifier}/items")
    public ResponseEntity<BoxEntity> addMultipleItems(
            @Parameter(description = "Numeric box ID or txref string", example = "BOX-A1B2C3D4")
            @PathVariable String identifier,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "List of item identifiers (numeric ID, code, or name)",
                    content = @Content(array = @ArraySchema(schema = @Schema(example = "ITEM-001"))))
            @RequestBody List<String> itemIds) {
        return ResponseEntity.ok(boxService.addMultipleItems(identifier, itemIds));
    }

    @Operation(summary = "Remove an item from a box", description = "Unloads an item from a box. The box must be in LOADING state.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Item removed successfully",
                    content = @Content(schema = @Schema(implementation = BoxEntity.class))),
            @ApiResponse(responseCode = "404", description = "Box or item not found", content = @Content),
            @ApiResponse(responseCode = "409", description = "Box is not in LOADING state or item does not belong to this box", content = @Content)
    })
    @DeleteMapping("/boxes/{identifier}/items/{itemIdentifier}")
    public ResponseEntity<BoxEntity> removeItem(
            @Parameter(description = "Numeric box ID or txref string", example = "BOX-A1B2C3D4")
            @PathVariable String identifier,
            @Parameter(description = "Numeric item ID, item code, or item name", example = "ITEM-001")
            @PathVariable String itemIdentifier) {
        return ResponseEntity.ok(boxService.removeItem(identifier, itemIdentifier));
    }

    @Operation(summary = "Create and add a new item to a box", description = "Creates a new item and immediately loads it into the specified box. The box must be in LOADING state.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Item created and added",
                    content = @Content(schema = @Schema(implementation = BoxEntity.class))),
            @ApiResponse(responseCode = "404", description = "Box not found", content = @Content),
            @ApiResponse(responseCode = "409", description = "Duplicate item code, box not in LOADING state, or weight limit exceeded", content = @Content)
    })
    @PostMapping("/boxes/{identifier}/items/create")
    public ResponseEntity<BoxEntity> createAndAddItem(
            @Parameter(description = "Numeric box ID or txref string", example = "BOX-A1B2C3D4")
            @PathVariable String identifier,
            @Parameter(description = "Item name", example = "Laptop") @RequestParam String name,
            @Parameter(description = "Item weight in grams", example = "120.5") @RequestParam Double weight,
            @Parameter(description = "Unique item code", example = "ITEM-001") @RequestParam String code) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(boxService.createAndAddItem(identifier, name, weight, code));
    }

    @Operation(summary = "Create and add multiple new items to a box", description = "Creates multiple items and loads them all into the specified box. The box must be in LOADING state.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Items created and added",
                    content = @Content(schema = @Schema(implementation = BoxEntity.class))),
            @ApiResponse(responseCode = "404", description = "Box not found", content = @Content),
            @ApiResponse(responseCode = "409", description = "Duplicate code, box not in LOADING state, or weight limit exceeded", content = @Content)
    })
    @PostMapping("/boxes/{identifier}/items/create/batch")
    public ResponseEntity<BoxEntity> createAndAddMultipleItems(
            @Parameter(description = "Numeric box ID or txref string", example = "BOX-A1B2C3D4")
            @PathVariable String identifier,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "List of items to create and load",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = ItemRequest.class))))
            @RequestBody List<ItemRequest> itemRequests) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(boxService.createAndAddMultipleItems(identifier, itemRequests));
    }

    @Operation(summary = "Auto-select a box and add a new item", description = "Randomly selects an available (IDLE) box, transitions it to LOADING, then creates and loads the item.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Item created and added to auto-selected box",
                    content = @Content(schema = @Schema(implementation = BoxEntity.class))),
            @ApiResponse(responseCode = "409", description = "No available boxes, duplicate item code, or weight limit exceeded", content = @Content)
    })
    @PostMapping("/boxes/auto/items/create")
    public ResponseEntity<BoxEntity> autoCreateAndAddItem(
            @Parameter(description = "Item name", example = "Laptop") @RequestParam String name,
            @Parameter(description = "Item weight in grams", example = "120.5") @RequestParam Double weight,
            @Parameter(description = "Unique item code", example = "ITEM-001") @RequestParam String code) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(boxService.autoCreateAndAddItem(name, weight, code));
    }

    @Operation(summary = "Auto-select a box and add multiple new items", description = "Randomly selects an available (IDLE) box, transitions it to LOADING, then creates and loads all items. Total weight must not exceed 500g.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Items created and added to auto-selected box",
                    content = @Content(schema = @Schema(implementation = BoxEntity.class))),
            @ApiResponse(responseCode = "409", description = "No available boxes, duplicate code, or total weight exceeds 500g", content = @Content)
    })
    @PostMapping("/boxes/auto/items/create/batch")
    public ResponseEntity<BoxEntity> autoCreateAndAddMultipleItems(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "List of items to create and load into an auto-selected box",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = ItemRequest.class))))
            @RequestBody List<ItemRequest> itemRequests) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(boxService.autoCreateAndAddMultipleItems(itemRequests));
    }

    // ─── ITEM ENDPOINTS ──────────────────────────────────────────────

    @Operation(summary = "Create a standalone item", description = "Creates a new item not yet assigned to any box. The item code must be unique.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Item created",
                    content = @Content(schema = @Schema(implementation = ItemEntity.class))),
            @ApiResponse(responseCode = "409", description = "Item with this code already exists", content = @Content)
    })
    @PostMapping("/items")
    public ResponseEntity<ItemEntity> createItem(
            @Parameter(description = "Item name", example = "Laptop") @RequestParam String name,
            @Parameter(description = "Item weight in grams", example = "120.5") @RequestParam Double weight,
            @Parameter(description = "Unique item code", example = "ITEM-001") @RequestParam String code) {
        return ResponseEntity.status(HttpStatus.CREATED).body(itemService.createItem(name, weight, code));
    }

    @Operation(summary = "Get all items", description = "Returns a list of all items, whether loaded in a box or not.")
    @ApiResponse(responseCode = "200", description = "Items returned",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = ItemEntity.class))))
    @GetMapping("/items")
    public ResponseEntity<List<ItemEntity>> getAllItems() {
        return ResponseEntity.ok(itemService.getAllItems());
    }

    @Operation(summary = "Get an item", description = "Retrieves a single item by its numeric ID, unique code, or name.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Item found",
                    content = @Content(schema = @Schema(implementation = ItemEntity.class))),
            @ApiResponse(responseCode = "404", description = "Item not found", content = @Content)
    })
    @GetMapping("/items/{identifier}")
    public ResponseEntity<ItemEntity> getItem(
            @Parameter(description = "Numeric item ID, item code (uppercase + underscores), or item name", example = "ITEM-001")
            @PathVariable String identifier) {
        return ResponseEntity.ok(itemService.getItem(identifier));
    }

    @Operation(summary = "Search items by name", description = "Returns all items whose name exactly matches the given value.")
    @ApiResponse(responseCode = "200", description = "Matching items returned",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = ItemEntity.class))))
    @GetMapping("/items/search")
    public ResponseEntity<List<ItemEntity>> getItemsByName(
            @Parameter(description = "Item name to search for", example = "Laptop")
            @RequestParam String name) {
        return ResponseEntity.ok(itemService.getItemsByName(name));
    }

    @Operation(summary = "Update item name", description = "Changes the name of an existing item.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Name updated",
                    content = @Content(schema = @Schema(implementation = ItemEntity.class))),
            @ApiResponse(responseCode = "404", description = "Item not found", content = @Content)
    })
    @PatchMapping("/items/{identifier}/name")
    public ResponseEntity<ItemEntity> updateItemName(
            @Parameter(description = "Numeric item ID, item code, or item name", example = "ITEM-001")
            @PathVariable String identifier,
            @Parameter(description = "New name for the item", example = "Gaming Laptop")
            @RequestParam String newName) {
        return ResponseEntity.ok(itemService.updateItemName(identifier, newName));
    }

    @Operation(summary = "Update item weight", description = "Updates the weight of an item. If the item is inside a box, the new total box weight must not exceed 500g.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Weight updated",
                    content = @Content(schema = @Schema(implementation = ItemEntity.class))),
            @ApiResponse(responseCode = "404", description = "Item not found", content = @Content),
            @ApiResponse(responseCode = "409", description = "New weight would exceed the box's 500g limit", content = @Content)
    })
    @PatchMapping("/items/{identifier}/weight")
    public ResponseEntity<ItemEntity> updateItemWeight(
            @Parameter(description = "Numeric item ID, item code, or item name", example = "ITEM-001")
            @PathVariable String identifier,
            @Parameter(description = "New weight in grams", example = "85.0")
            @RequestParam Double newWeight) {
        return ResponseEntity.ok(itemService.updateItemWeight(identifier, newWeight));
    }

    @Operation(summary = "Update item code", description = "Changes the unique code of an item. The new code must not already be in use.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Code updated",
                    content = @Content(schema = @Schema(implementation = ItemEntity.class))),
            @ApiResponse(responseCode = "404", description = "Item not found", content = @Content),
            @ApiResponse(responseCode = "409", description = "New code is already taken by another item", content = @Content)
    })
    @PatchMapping("/items/{identifier}/code")
    public ResponseEntity<ItemEntity> updateItemCode(
            @Parameter(description = "Numeric item ID, item code, or item name", example = "ITEM-001")
            @PathVariable String identifier,
            @Parameter(description = "New unique code for the item", example = "ITEM-002")
            @RequestParam String newCode) {
        return ResponseEntity.ok(itemService.updateItemCode(identifier, newCode));
    }

    @Operation(summary = "Delete an item", description = "Permanently deletes an item. Items currently loaded in a box must be removed first.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Item deleted", content = @Content),
            @ApiResponse(responseCode = "404", description = "Item not found", content = @Content),
            @ApiResponse(responseCode = "409", description = "Item is currently loaded in a box", content = @Content)
    })
    @DeleteMapping("/items/{identifier}")
    public ResponseEntity<Void> deleteItem(
            @Parameter(description = "Numeric item ID, item code, or item name", example = "ITEM-001")
            @PathVariable String identifier) {
        itemService.deleteItem(identifier);
        return ResponseEntity.noContent().build();
    }
}