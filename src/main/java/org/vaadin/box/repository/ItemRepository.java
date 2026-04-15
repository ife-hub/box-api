package org.vaadin.box.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.vaadin.box.entity.ItemEntity;

import java.util.List;
import java.util.Optional;

@Repository
public interface ItemRepository extends JpaRepository<ItemEntity, Long> {
    Optional<ItemEntity> findByCode(String code);
    List<ItemEntity> findByBox_BoxId(Long boxId);
    List<ItemEntity> findAllByName(String name);
    Optional<ItemEntity> findByName(String name);
}