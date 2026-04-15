package org.vaadin.box.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.vaadin.box.entity.BoxEntity;
import org.vaadin.box.entity.BoxState;

import java.util.List;
import java.util.Optional;

@Repository
public interface BoxRepository extends JpaRepository<BoxEntity, Long> {
    Optional<BoxEntity> findByTxref(String txref);
    List<BoxEntity> findByBoxState(BoxState boxState);
}