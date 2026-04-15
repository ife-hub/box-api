package org.vaadin.box.service;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.vaadin.box.entity.*;
import org.vaadin.box.repository.BatteryRepository;
import org.vaadin.box.repository.BoxRepository;
import org.vaadin.box.repository.ItemRepository;

import java.util.*;

@Service
@RequiredArgsConstructor
public class BoxService {

    private final BoxRepository boxRepository;
    private final BatteryRepository batteryRepository;
    private final ItemRepository itemRepository;
    private final ItemService itemService;

    private static final int LOW_BATTERY_THRESHOLD = 25;
    private static final double MAX_BOX_WEIGHT = 500.0;

    private BoxEntity resolveBox(String identifier){
        try{
            Long id = Long.parseLong(identifier);
            return boxRepository.findById(id)
                    .orElseThrow(() -> new EntityNotFoundException("Box not found"));
        } catch (NumberFormatException e){
            return boxRepository.findByTxref(identifier)
                    .orElseThrow(() -> new EntityNotFoundException("Box not found"));
        }
    }

    private String generateUniqueTxref() {
        for (int attempt = 0; attempt < 10; attempt++) {
            String txref = "BOX-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            if (boxRepository.findByTxref(txref).isEmpty()) {
                return txref;
            }
        }
        throw new IllegalStateException("Failed to generate a unique txref after 10 attempts");
    }

    private static final Map<BoxState, List<BoxState>> ALLOWED_TRANSITIONS = Map.of(
            BoxState.IDLE,       List.of(BoxState.LOADING),
            BoxState.LOADING,    List.of(BoxState.LOADED, BoxState.IDLE),
            BoxState.LOADED,     List.of(BoxState.DELIVERING, BoxState.LOADING, BoxState.IDLE),
            BoxState.DELIVERING, List.of(BoxState.DELIVERED, BoxState.RETURNING),
            BoxState.DELIVERED,  List.of(BoxState.RETURNING),
            BoxState.RETURNING,  List.of(BoxState.IDLE, BoxState.LOADED)
    );

    private void validateStateTransition(BoxState current, BoxState next) {
        List<BoxState> allowed = ALLOWED_TRANSITIONS.getOrDefault(current, List.of());
        if (!allowed.contains(next)) {
            throw new IllegalStateException(
                    String.format("Cannot transition from %s to %s", current, next));
        }
    }

    @Transactional
    public BoxEntity createBox() {
        BoxEntity box = new BoxEntity();
        box.setTxref(generateUniqueTxref());
        box.setBoxWeight(0.0);
        box.setBoxState(BoxState.IDLE);

        BatteryEntity battery = new BatteryEntity();
        battery.setBatteryLevel(100);
        battery.setBox(box);

        List<CameraEntity> cameras = new ArrayList<>();
        CameraEntity camera1 = new CameraEntity();
        camera1.setBox(box);
        CameraEntity camera2 = new CameraEntity();
        camera2.setBox(box);
        cameras.add(camera1);
        cameras.add(camera2);

        box.setBattery(battery);
        box.setCameras(cameras);

        return boxRepository.save(box);
    }

    @Transactional
    public BoxEntity createBoxWithItem(String name, Double weight, String code) {
        BoxEntity box = createBox();
        ItemEntity item = itemService.createItem(name, weight, code);
        return addItem(box.getTxref(), String.valueOf(item.getItemId()));
    }

    @Transactional
    public BoxEntity createBoxWithMultipleItems(List<ItemRequest> itemRequests) {
        BoxEntity box = createBox();
        List<String> itemIds = itemRequests.stream()
                .map(req -> itemService.createItem(req.getName(), req.getWeight(), req.getCode()))
                .map(item -> String.valueOf(item.getItemId()))
                .toList();
        return addMultipleItems(box.getTxref(), itemIds);
    }

    public List<BoxEntity> getAllBoxes() {
        return boxRepository.findAll();
    }

    public BoxEntity getBox(String identifier) {
        return resolveBox(identifier);
    }

    public BoxState getBoxState(String identifier) {
        return resolveBox(identifier).getBoxState();
    }

    public Integer getBatteryLevel(String identifier) {
        return resolveBox(identifier).getBattery().getBatteryLevel();
    }

    public List<ItemEntity> getItemsByBox(String identifier) {
        BoxEntity box = resolveBox(identifier);
        return itemRepository.findByBox_BoxId(box.getBoxId());
    }

    public int getItemCount(String identifier) {
        return getItemsByBox(identifier).size();
    }

    public double getTotalItemWeight(String identifier) {
        return getItemsByBox(identifier).stream()
                .mapToDouble(ItemEntity::getItemWeight)
                .sum();
    }

    @Transactional
    public BoxEntity sealBox(String identifier) {
        BoxEntity box = resolveBox(identifier);

        if (box.getBoxState() != BoxState.LOADING) {
            throw new IllegalStateException("Only boxes in LOADING state can be sealed");
        }
        if (box.getBoxWeight() == 0) {
            throw new IllegalStateException("Cannot seal an empty box");
        }

        box.setBoxState(BoxState.LOADED);
        return boxRepository.save(box);
    }

    @Transactional
    public BoxEntity unsealBox(String identifier) {
        BoxEntity box = resolveBox(identifier);

        if (box.getBoxState() != BoxState.LOADED) {
            throw new IllegalStateException("Only LOADED boxes can be unsealed");
        }

        box.setBoxState(BoxState.LOADING);
        return boxRepository.save(box);
    }

    public List<BoxEntity> getAvailableBoxes() {
        return boxRepository.findByBoxState(BoxState.IDLE);
    }

    private BoxEntity getRandomAvailableBox() {
        List<BoxEntity> available = getAvailableBoxes();
        if (available.isEmpty()) {
            throw new IllegalStateException("No available boxes at the moment");
        }
        return available.get(new Random().nextInt(available.size()));
    }

    @Transactional
    public BoxEntity autoCreateAndAddItem(String name, Double weight, String code) {
        BoxEntity box = getRandomAvailableBox();
        updateBoxState(box.getTxref(), BoxState.LOADING);
        ItemEntity item = itemService.createItem(name, weight, code);
        return addItem(box.getTxref(), String.valueOf(item.getItemId()));
    }

    @Transactional
    public BoxEntity autoCreateAndAddMultipleItems(List<ItemRequest> itemRequests) {
        double totalWeight = itemRequests.stream()
                .mapToDouble(ItemRequest::getWeight)
                .sum();

        if (totalWeight > MAX_BOX_WEIGHT) {
            throw new IllegalStateException(
                    String.format("Total items weight (%.2fg) exceeds maximum box capacity of %.2fg",
                            totalWeight, MAX_BOX_WEIGHT));
        }

        BoxEntity box = getRandomAvailableBox();
        updateBoxState(box.getTxref(), BoxState.LOADING);

        List<String> itemIds = itemRequests.stream()
                .map(req -> itemService.createItem(req.getName(), req.getWeight(), req.getCode()))
                .map(item -> String.valueOf(item.getItemId()))
                .toList();

        return addMultipleItems(box.getTxref(), itemIds);
    }

    @Transactional
    public BatteryEntity chargeBattery(String identifier, int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Charge amount must be positive");
        } else if (amount > 100) {
            throw new IllegalArgumentException("Charge amount cannot exceed 100");
        }

        BoxEntity box = resolveBox(identifier);
        BatteryEntity battery = box.getBattery();

        battery.setBatteryLevel(Math.min(100, battery.getBatteryLevel() + amount));
        return batteryRepository.save(battery);
    }

    @Transactional
    public BatteryEntity drainBattery(String identifier, int amount) {
        if (amount <= 0) throw new IllegalArgumentException("Drain amount must be positive");

        BoxEntity box = resolveBox(identifier);
        BatteryEntity battery = box.getBattery();

        int newLevel = battery.getBatteryLevel() - amount;
        if (newLevel < 0) throw new IllegalStateException("You cannot drain more than battery level");

        battery.setBatteryLevel(newLevel);
        return batteryRepository.save(battery);
    }

    @Transactional
    public BoxEntity updateBoxState(String identifier, BoxState newState) {
        BoxEntity box = resolveBox(identifier);
        validateStateTransition(box.getBoxState(), newState);

        if (newState == BoxState.LOADING) {
            if (box.getBattery().getBatteryLevel() < LOW_BATTERY_THRESHOLD) {
                throw new IllegalStateException(
                        "Battery too low to begin loading. Charge above " + LOW_BATTERY_THRESHOLD + "%");
            }
        }

        if (newState == BoxState.DELIVERING && box.getBoxState() != BoxState.LOADED) {
            throw new IllegalStateException(
                    "Box must be sealed before delivering");
        }

        if (newState == BoxState.DELIVERED) {
            int newLevel = box.getBattery().getBatteryLevel() - 30;
            if (newLevel < 0) throw new IllegalStateException("Insufficient battery to complete delivery");
            box.getBattery().setBatteryLevel(newLevel);
            batteryRepository.save(box.getBattery());
        }

        if (newState == BoxState.RETURNING && box.getBoxState() == BoxState.DELIVERING) {
            int newLevel = box.getBattery().getBatteryLevel() - 20;
            if (newLevel < 0) throw new IllegalStateException("Insufficient battery to begin return journey");
            box.getBattery().setBatteryLevel(newLevel);
            batteryRepository.save(box.getBattery());
        }

        if (newState == BoxState.IDLE && box.getBoxState() == BoxState.RETURNING) {
            int newLevel = box.getBattery().getBatteryLevel() - 30;
            if (newLevel < 0) throw new IllegalStateException("Insufficient battery to complete return");
            box.getBattery().setBatteryLevel(newLevel);
            batteryRepository.save(box.getBattery());
        }

        box.setBoxState(newState);
        return boxRepository.save(box);
    }

    @Transactional
    public BoxEntity addItem(String identifier, String itemIdentifier) {
        BoxEntity box = resolveBox(identifier);
        ItemEntity item = itemService.resolveItem(itemIdentifier);

        if (box.getBoxState() != BoxState.IDLE && box.getBoxState() != BoxState.LOADING) {
            throw new IllegalStateException("Box must be in IDLE or LOADING state to add items");
        }
        if (box.getBattery().getBatteryLevel() < LOW_BATTERY_THRESHOLD) {
            throw new IllegalStateException(
                    "Battery too low to begin loading. Charge above " + LOW_BATTERY_THRESHOLD + "%");
        }
        if (box.getBoxState() != BoxState.LOADING) {
            throw new IllegalStateException("Box must be in LOADING state to add items");
        }
        if (box.getBoxWeight() + item.getItemWeight() > MAX_BOX_WEIGHT) {
            throw new IllegalStateException("Adding this item would exceed the 500g box weight limit");
        }

        item.setBox(box);
        box.setBoxWeight(box.getBoxWeight() + item.getItemWeight());

        if (box.getBoxWeight() > 0) {
            box.setBoxState(BoxState.LOADING);
        }

        itemRepository.save(item);
        return boxRepository.save(box);
    }

    @Transactional
    public BoxEntity addMultipleItems(String identifier, List<String> itemIds) {
        BoxEntity box = resolveBox(identifier);

        if (box.getBoxState() != BoxState.IDLE && box.getBoxState() != BoxState.LOADING) {
            throw new IllegalStateException("Box must be in IDLE or LOADING state to add items");
        }
        if (box.getBattery().getBatteryLevel() < LOW_BATTERY_THRESHOLD) {
            throw new IllegalStateException(
                    "Battery too low to begin loading. Charge above " + LOW_BATTERY_THRESHOLD + "%");
        }
        if (box.getBoxState() != BoxState.LOADING) {
            throw new IllegalStateException("Box must be in LOADING state to add items");
        }

        List<ItemEntity> items = itemIds.stream()
                .map(itemService::resolveItem)
                .toList();

        double totalIncomingWeight = items.stream()
                .mapToDouble(ItemEntity::getItemWeight)
                .sum();

        if (box.getBoxWeight() + totalIncomingWeight > MAX_BOX_WEIGHT) {
            throw new IllegalStateException(
                    String.format("Items total weight (%.2fg) would exceed box capacity. Available Box Weight: %.2fg",
                            totalIncomingWeight, MAX_BOX_WEIGHT - box.getBoxWeight()));
        }

        items.forEach(item -> {
            item.setBox(box);
            itemRepository.save(item);
        });

        box.setBoxWeight(box.getBoxWeight() + totalIncomingWeight);

        if (box.getBoxWeight() > 0) {
            box.setBoxState(BoxState.LOADING);
        }

        return boxRepository.save(box);
    }

    @Transactional
    public BoxEntity createAndAddItem(String identifier, String name, Double weight, String code) {
        ItemEntity item = itemService.createItem(name, weight, code);
        return addItem(identifier, String.valueOf(item.getItemId()));
    }

    @Transactional
    public BoxEntity createAndAddMultipleItems(String identifier, List<ItemRequest> itemRequests) {
        List<String> itemIds = itemRequests.stream()
                .map(req -> itemService.createItem(req.getName(), req.getWeight(), req.getCode()))
                .map(item -> String.valueOf(item.getItemId()))
                .toList();
        return addMultipleItems(identifier, itemIds);
    }

    @Transactional
    public BoxEntity removeItem(String identifier, String itemIdentifier) {
        BoxEntity box = resolveBox(identifier);
        ItemEntity item = itemService.resolveItem(itemIdentifier);

        if (box.getBoxState() != BoxState.LOADING) {
            throw new IllegalStateException("Items can only be removed while box is in LOADING state");
        }
        if (item.getBox() == null || !item.getBox().getBoxId().equals(box.getBoxId())) {
            throw new IllegalStateException("Item does not belong to this box");
        }

        item.setBox(null);
        box.setBoxWeight(box.getBoxWeight() - item.getItemWeight());

        if (box.getBoxWeight() < 500 && box.getBattery().getBatteryLevel() < LOW_BATTERY_THRESHOLD){
            updateBoxState(identifier, BoxState.LOADING);
        } else if (box.getBoxWeight() == 0){
            updateBoxState(identifier, BoxState.IDLE);
        }

        itemRepository.save(item);
        return boxRepository.save(box);
    }

    @Transactional
    public void deleteBox(String identifier) {
        BoxEntity box = resolveBox(identifier);

        if (box.getBoxState() != BoxState.IDLE) {
            throw new IllegalStateException("Only IDLE boxes can be deleted");
        }

        boxRepository.delete(box);
    }

    @Transactional
    public BatteryEntity chargeToFull(String identifier) {
        BoxEntity box = resolveBox(identifier);
        BatteryEntity battery = box.getBattery();
        battery.setBatteryLevel(100);
        return batteryRepository.save(battery);
    }
}
