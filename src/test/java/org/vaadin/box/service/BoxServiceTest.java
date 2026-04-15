package org.vaadin.box.service;

import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.vaadin.box.entity.*;
import org.vaadin.box.repository.BatteryRepository;
import org.vaadin.box.repository.BoxRepository;
import org.vaadin.box.repository.ItemRepository;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BoxServiceTest {

    @Mock private BoxRepository boxRepository;
    @Mock private BatteryRepository batteryRepository;
    @Mock private ItemRepository itemRepository;
    @Mock private ItemService itemService;

    @InjectMocks
    private BoxService boxService;

    private BoxEntity box;
    private BatteryEntity battery;
    private ItemEntity item;

    @BeforeEach
    void setUp() {
        battery = new BatteryEntity();
        battery.setBatteryLevel(100);

        box = new BoxEntity();
        box.setBoxId(1L);
        box.setTxref("BOX-ABCD1234");
        box.setBoxWeight(0.0);
        box.setBoxState(BoxState.IDLE);
        box.setBattery(battery);

        item = new ItemEntity();
        item.setItemId(1L);
        item.setName("testitem");
        item.setItemWeight(50.0);
        item.setCode("TEST_001");
    }

    // ─── resolveBox ───────────────────────────────────────────────────────────

    @Test
    void resolveBox_byId_returnsBox() {
        when(boxRepository.findById(1L)).thenReturn(Optional.of(box));

        BoxEntity result = boxService.getBox("1");

        assertThat(result).isEqualTo(box);
    }

    @Test
    void resolveBox_byTxref_returnsBox() {
        when(boxRepository.findByTxref("BOX-ABCD1234")).thenReturn(Optional.of(box));

        BoxEntity result = boxService.getBox("BOX-ABCD1234");

        assertThat(result).isEqualTo(box);
    }

    @Test
    void resolveBox_notFound_throwsEntityNotFoundException() {
        when(boxRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> boxService.getBox("99"))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessage("Box not found");
    }

    // ─── getBatteryLevel ──────────────────────────────────────────────────────

    @Test
    void getBatteryLevel_returnsCorrectLevel() {
        when(boxRepository.findById(1L)).thenReturn(Optional.of(box));

        Integer level = boxService.getBatteryLevel("1");

        assertThat(level).isEqualTo(100);
    }

    // ─── chargeBattery ────────────────────────────────────────────────────────

    @Test
    void chargeBattery_validAmount_chargesCorrectly() {
        battery.setBatteryLevel(50);
        when(boxRepository.findById(1L)).thenReturn(Optional.of(box));
        when(batteryRepository.save(any())).thenReturn(battery);

        BatteryEntity result = boxService.chargeBattery("1", 30);

        assertThat(result.getBatteryLevel()).isEqualTo(80);
    }

    @Test
    void chargeBattery_wouldExceed100_capsAt100() {
        battery.setBatteryLevel(90);
        when(boxRepository.findById(1L)).thenReturn(Optional.of(box));
        when(batteryRepository.save(any())).thenReturn(battery);

        BatteryEntity result = boxService.chargeBattery("1", 30);

        assertThat(result.getBatteryLevel()).isEqualTo(100);
    }

    @Test
    void chargeBattery_zeroAmount_throwsIllegalArgumentException() {
        assertThatThrownBy(() -> boxService.chargeBattery("1", 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("positive");
    }

    @Test
    void chargeBattery_over100Amount_throwsIllegalArgumentException() {
        assertThatThrownBy(() -> boxService.chargeBattery("1", 101))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot exceed 100");
    }

    // ─── drainBattery ─────────────────────────────────────────────────────────

    @Test
    void drainBattery_validAmount_drainsCorrectly() {
        battery.setBatteryLevel(80);
        when(boxRepository.findById(1L)).thenReturn(Optional.of(box));
        when(batteryRepository.save(any())).thenReturn(battery);

        BatteryEntity result = boxService.drainBattery("1", 30);

        assertThat(result.getBatteryLevel()).isEqualTo(50);
    }

    @Test
    void drainBattery_exceedsCurrentLevel_throwsIllegalStateException() {
        battery.setBatteryLevel(20);
        when(boxRepository.findById(1L)).thenReturn(Optional.of(box));

        assertThatThrownBy(() -> boxService.drainBattery("1", 50))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("cannot drain more than battery level");
    }

    // ─── updateBoxState ───────────────────────────────────────────────────────

    @Test
    void updateBoxState_validTransition_updatesState() {
        when(boxRepository.findById(1L)).thenReturn(Optional.of(box));
        when(boxRepository.save(any())).thenReturn(box);

        BoxEntity result = boxService.updateBoxState("1", BoxState.LOADING);

        assertThat(result.getBoxState()).isEqualTo(BoxState.LOADING);
    }

    @Test
    void updateBoxState_invalidTransition_throwsIllegalStateException() {
        when(boxRepository.findById(1L)).thenReturn(Optional.of(box));

        assertThatThrownBy(() -> boxService.updateBoxState("1", BoxState.DELIVERED))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Cannot transition from IDLE to DELIVERED");
    }

    @Test
    void updateBoxState_toLOADING_lowBattery_throwsIllegalStateException() {
        battery.setBatteryLevel(10);
        when(boxRepository.findById(1L)).thenReturn(Optional.of(box));

        assertThatThrownBy(() -> boxService.updateBoxState("1", BoxState.LOADING))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Battery too low");
    }

    @Test
    void updateBoxState_toDELIVERED_drainsBattery() {
        box.setBoxState(BoxState.DELIVERING);
        battery.setBatteryLevel(80);
        when(boxRepository.findById(1L)).thenReturn(Optional.of(box));
        when(boxRepository.save(any())).thenReturn(box);

        boxService.updateBoxState("1", BoxState.DELIVERED);

        assertThat(battery.getBatteryLevel()).isEqualTo(50);
    }

    @Test
    void updateBoxState_toDELIVERED_insufficientBattery_throwsIllegalStateException() {
        box.setBoxState(BoxState.DELIVERING);
        battery.setBatteryLevel(20);
        when(boxRepository.findById(1L)).thenReturn(Optional.of(box));

        assertThatThrownBy(() -> boxService.updateBoxState("1", BoxState.DELIVERED))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Insufficient battery");
    }

    // ─── sealBox / unsealBox ──────────────────────────────────────────────────

    @Test
    void sealBox_loadingStateWithItems_sealsSuccessfully() {
        box.setBoxState(BoxState.LOADING);
        box.setBoxWeight(100.0);
        when(boxRepository.findById(1L)).thenReturn(Optional.of(box));
        when(boxRepository.save(any())).thenReturn(box);

        BoxEntity result = boxService.sealBox("1");

        assertThat(result.getBoxState()).isEqualTo(BoxState.LOADED);
    }

    @Test
    void sealBox_emptyBox_throwsIllegalStateException() {
        box.setBoxState(BoxState.LOADING);
        box.setBoxWeight(0.0);
        when(boxRepository.findById(1L)).thenReturn(Optional.of(box));

        assertThatThrownBy(() -> boxService.sealBox("1"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("empty box");
    }

    @Test
    void sealBox_wrongState_throwsIllegalStateException() {
        box.setBoxState(BoxState.IDLE);
        when(boxRepository.findById(1L)).thenReturn(Optional.of(box));

        assertThatThrownBy(() -> boxService.sealBox("1"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("LOADING state");
    }

    @Test
    void unsealBox_loadedState_unsealsSuccessfully() {
        box.setBoxState(BoxState.LOADED);
        when(boxRepository.findById(1L)).thenReturn(Optional.of(box));
        when(boxRepository.save(any())).thenReturn(box);

        BoxEntity result = boxService.unsealBox("1");

        assertThat(result.getBoxState()).isEqualTo(BoxState.LOADING);
    }

    // ─── addItem ──────────────────────────────────────────────────────────────

    @Test
    void addItem_validItem_addsSuccessfully() {
        box.setBoxState(BoxState.LOADING);
        when(boxRepository.findById(1L)).thenReturn(Optional.of(box));
        when(itemService.resolveItem("1")).thenReturn(item);
        when(boxRepository.save(any())).thenReturn(box);

        BoxEntity result = boxService.addItem("1", "1");

        assertThat(box.getBoxWeight()).isEqualTo(50.0);
        assertThat(item.getBox()).isEqualTo(box);
    }

    @Test
    void addItem_exceedsWeightLimit_throwsIllegalStateException() {
        box.setBoxState(BoxState.LOADING);
        box.setBoxWeight(480.0);
        when(boxRepository.findById(1L)).thenReturn(Optional.of(box));
        when(itemService.resolveItem("1")).thenReturn(item);

        assertThatThrownBy(() -> boxService.addItem("1", "1"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("500g");
    }

    @Test
    void addItem_wrongBoxState_throwsIllegalStateException() {
        box.setBoxState(BoxState.IDLE);
        when(boxRepository.findById(1L)).thenReturn(Optional.of(box));
        when(itemService.resolveItem("1")).thenReturn(item);

        assertThatThrownBy(() -> boxService.addItem("1", "1"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("LOADING state");
    }

    // ─── addMultipleItems ─────────────────────────────────────────────────────

    @Test
    void addMultipleItems_validItems_addsAllSuccessfully() {
        box.setBoxState(BoxState.LOADING);

        ItemEntity item2 = new ItemEntity();
        item2.setItemId(2L);
        item2.setItemWeight(30.0);

        when(boxRepository.findById(1L)).thenReturn(Optional.of(box));
        when(itemService.resolveItem("1")).thenReturn(item);
        when(itemService.resolveItem("2")).thenReturn(item2);
        when(boxRepository.save(any())).thenReturn(box);

        boxService.addMultipleItems("1", List.of("1", "2"));

        assertThat(box.getBoxWeight()).isEqualTo(80.0);
    }

    @Test
    void addMultipleItems_totalWeightExceedsLimit_throwsIllegalStateException() {
        box.setBoxState(BoxState.LOADING);
        box.setBoxWeight(400.0);

        ItemEntity item2 = new ItemEntity();
        item2.setItemWeight(150.0);

        when(boxRepository.findById(1L)).thenReturn(Optional.of(box));
        when(itemService.resolveItem("1")).thenReturn(item);   // 50g
        when(itemService.resolveItem("2")).thenReturn(item2);  // 150g

        assertThatThrownBy(() -> boxService.addMultipleItems("1", List.of("1", "2")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("exceed box capacity");
    }

    // ─── removeItem ───────────────────────────────────────────────────────────

    @Test
    void removeItem_validItem_removesSuccessfully() {
        box.setBoxState(BoxState.LOADING);
        box.setBoxWeight(50.0);
        item.setBox(box);

        when(boxRepository.findById(1L)).thenReturn(Optional.of(box));
        when(itemService.resolveItem("1")).thenReturn(item);
        when(boxRepository.save(any())).thenReturn(box);

        boxService.removeItem("1", "1");

        assertThat(box.getBoxWeight()).isEqualTo(0.0);
        assertThat(item.getBox()).isNull();
    }

    @Test
    void removeItem_itemBelongsToDifferentBox_throwsIllegalStateException() {
        box.setBoxState(BoxState.LOADING);

        BoxEntity otherBox = new BoxEntity();
        otherBox.setBoxId(99L);
        item.setBox(otherBox);

        when(boxRepository.findById(1L)).thenReturn(Optional.of(box));
        when(itemService.resolveItem("1")).thenReturn(item);

        assertThatThrownBy(() -> boxService.removeItem("1", "1"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("does not belong to this box");
    }

    // ─── deleteBox ────────────────────────────────────────────────────────────

    @Test
    void deleteBox_idleBox_deletesSuccessfully() {
        when(boxRepository.findById(1L)).thenReturn(Optional.of(box));

        boxService.deleteBox("1");

        verify(boxRepository).delete(box);
    }

    @Test
    void deleteBox_nonIdleBox_throwsIllegalStateException() {
        box.setBoxState(BoxState.LOADING);
        when(boxRepository.findById(1L)).thenReturn(Optional.of(box));

        assertThatThrownBy(() -> boxService.deleteBox("1"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("IDLE boxes");

        verify(boxRepository, never()).delete(any());
    }

    // ─── getAvailableBoxes ────────────────────────────────────────────────────

    @Test
    void getAvailableBoxes_returnsOnlyIdleBoxes() {
        BoxEntity loadingBox = new BoxEntity();
        loadingBox.setBoxState(BoxState.LOADING);

        when(boxRepository.findByBoxState(BoxState.IDLE)).thenReturn(List.of(box));

        List<BoxEntity> result = boxService.getAvailableBoxes();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getBoxState()).isEqualTo(BoxState.IDLE);
    }
}