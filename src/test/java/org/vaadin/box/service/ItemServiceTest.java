package org.vaadin.box.service;

import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.vaadin.box.entity.BoxEntity;
import org.vaadin.box.entity.ItemEntity;
import org.vaadin.box.repository.ItemRepository;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ItemServiceTest {

    @Mock
    private ItemRepository itemRepository;

    @InjectMocks
    private ItemService itemService;

    private ItemEntity item;

    @BeforeEach
    void setUp() {
        item = new ItemEntity();
        item.setItemId(1L);
        item.setName("testitem");
        item.setItemWeight(50.0);
        item.setCode("TEST_001");
    }

    // ─── resolveItem ──────────────────────────────────────────────────────────

    @Test
    void resolveItem_byId_returnsItem() {
        when(itemRepository.findById(1L)).thenReturn(Optional.of(item));

        ItemEntity result = itemService.resolveItem("1");

        assertThat(result).isEqualTo(item);
    }

    @Test
    void resolveItem_byCode_returnsItem() {
        when(itemRepository.findByCode("TEST_001")).thenReturn(Optional.of(item));

        ItemEntity result = itemService.resolveItem("TEST_001");

        assertThat(result).isEqualTo(item);
    }

    @Test
    void resolveItem_byName_returnsItem() {
        when(itemRepository.findByName("testitem")).thenReturn(Optional.of(item));

        ItemEntity result = itemService.resolveItem("testitem");

        assertThat(result).isEqualTo(item);
    }

    @Test
    void resolveItem_notFound_throwsEntityNotFoundException() {
        when(itemRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> itemService.resolveItem("99"))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessage("Item not found");
    }

    // ─── createItem ───────────────────────────────────────────────────────────

    @Test
    void createItem_success_returnsItem() {
        when(itemRepository.findByCode("TEST_001")).thenReturn(Optional.empty());
        when(itemRepository.save(any(ItemEntity.class))).thenReturn(item);

        ItemEntity result = itemService.createItem("testitem", 50.0, "TEST_001");

        assertThat(result.getName()).isEqualTo("testitem");
        assertThat(result.getItemWeight()).isEqualTo(50.0);
        assertThat(result.getCode()).isEqualTo("TEST_001");
        verify(itemRepository).save(any(ItemEntity.class));
    }

    @Test
    void createItem_duplicateCode_throwsIllegalStateException() {
        when(itemRepository.findByCode("TEST_001")).thenReturn(Optional.of(item));

        assertThatThrownBy(() -> itemService.createItem("testitem", 50.0, "TEST_001"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("TEST_001");

        verify(itemRepository, never()).save(any());
    }

    // ─── updateItemWeight ─────────────────────────────────────────────────────

    @Test
    void updateItemWeight_itemInBox_exceedsLimit_throwsIllegalStateException() {
        BoxEntity box = new BoxEntity();
        box.setBoxWeight(480.0);
        item.setBox(box);

        when(itemRepository.findById(1L)).thenReturn(Optional.of(item));

        // current item weight is 50.0, box is at 480.0
        // new weight of 100.0 means diff is +50.0, pushing box to 530.0
        assertThatThrownBy(() -> itemService.updateItemWeight("1", 100.0))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("box weight limit");
    }

    @Test
    void updateItemWeight_itemInBox_withinLimit_updatesBoxWeight() {
        BoxEntity box = new BoxEntity();
        box.setBoxWeight(100.0);
        item.setBox(box);
        item.setItemWeight(50.0);

        when(itemRepository.findById(1L)).thenReturn(Optional.of(item));
        when(itemRepository.save(any())).thenReturn(item);

        itemService.updateItemWeight("1", 30.0);

        // box weight should decrease by 20 (50 - 30)
        assertThat(box.getBoxWeight()).isEqualTo(80.0);
    }

    @Test
    void updateItemWeight_itemNotInBox_updatesSuccessfully() {
        item.setBox(null);
        when(itemRepository.findById(1L)).thenReturn(Optional.of(item));
        when(itemRepository.save(any())).thenReturn(item);

        ItemEntity result = itemService.updateItemWeight("1", 75.0);

        assertThat(item.getItemWeight()).isEqualTo(75.0);
    }

    // ─── updateItemCode ───────────────────────────────────────────────────────

    @Test
    void updateItemCode_duplicateCode_throwsIllegalStateException() {
        ItemEntity other = new ItemEntity();
        other.setCode("TAKEN_001");

        when(itemRepository.findByCode("TAKEN_001")).thenReturn(Optional.of(other));

        assertThatThrownBy(() -> itemService.updateItemCode("1", "TAKEN_001"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("TAKEN_001");
    }

    // ─── deleteItem ───────────────────────────────────────────────────────────

    @Test
    void deleteItem_itemInBox_throwsIllegalStateException() {
        item.setBox(new BoxEntity());
        when(itemRepository.findById(1L)).thenReturn(Optional.of(item));

        assertThatThrownBy(() -> itemService.deleteItem("1"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("loaded in a box");

        verify(itemRepository, never()).delete(any());
    }

    @Test
    void deleteItem_itemNotInBox_deletesSuccessfully() {
        item.setBox(null);
        when(itemRepository.findById(1L)).thenReturn(Optional.of(item));

        itemService.deleteItem("1");

        verify(itemRepository).delete(item);
    }
}