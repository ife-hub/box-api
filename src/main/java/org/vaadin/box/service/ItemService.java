package org.vaadin.box.service;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.vaadin.box.entity.ItemEntity;
import org.vaadin.box.repository.ItemRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ItemService {

    private final ItemRepository itemRepository;

    public ItemEntity resolveItem(String identifier) {
        try {
            Long id = Long.parseLong(identifier);
            return itemRepository.findById(id)
                    .orElseThrow(() -> new EntityNotFoundException("Item not found"));
        } catch (NumberFormatException e) {
            if (identifier.matches("^[A-Z0-9_]+$")) {
                return itemRepository.findByCode(identifier)
                        .orElseThrow(() -> new EntityNotFoundException("Item not found"));
            }
            return itemRepository.findByName(identifier)
                    .orElseThrow(() -> new EntityNotFoundException("Item not found with name: " + identifier));
        }
    }

    @Transactional
    public ItemEntity createItem(String name, Double weight, String code) {
        if (itemRepository.findByCode(code).isPresent()) {
            throw new IllegalStateException("Item with code " + code + " already exists");
        }

        ItemEntity item = new ItemEntity();
        item.setName(name);
        item.setItemWeight(weight);
        item.setCode(code);
        return itemRepository.save(item);
    }

    public List<ItemEntity> getAllItems() {
        return itemRepository.findAll();
    }

    public ItemEntity getItem(String identifier) {
        return resolveItem(identifier);
    }

    public List<ItemEntity> getItemsByName(String name) {
        return itemRepository.findAllByName(name);
    }

    @Transactional
    public ItemEntity updateItemName(String identifier, String newName) {
        ItemEntity item = resolveItem(identifier);
        item.setName(newName);
        return itemRepository.save(item);
    }

    @Transactional
    public ItemEntity updateItemWeight(String identifier, Double newWeight) {
        ItemEntity item = resolveItem(identifier);

        if (item.getBox() != null) {
            double boxWeight = item.getBox().getBoxWeight();
            double weightDiff = newWeight - item.getItemWeight();
            if (boxWeight + weightDiff > 500.0) {
                throw new IllegalStateException(
                        "Updating this item's weight would exceed the box weight limit");
            }
            item.getBox().setBoxWeight(boxWeight + weightDiff);
        }

        item.setItemWeight(newWeight);
        return itemRepository.save(item);
    }

    @Transactional
    public ItemEntity updateItemCode(String identifier, String newCode) {
        if (itemRepository.findByCode(newCode).isPresent()) {
            throw new IllegalStateException("Item with code " + newCode + " already exists");
        }
        ItemEntity item = resolveItem(identifier);
        item.setCode(newCode);
        return itemRepository.save(item);
    }

    @Transactional
    public void deleteItem(String identifier) {
        ItemEntity item = resolveItem(identifier);

        if (item.getBox() != null) {
            throw new IllegalStateException(
                    "Cannot delete an item that is currently loaded in a box. Remove it first.");
        }

        itemRepository.delete(item);
    }

}
