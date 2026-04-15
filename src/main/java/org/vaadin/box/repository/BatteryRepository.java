package org.vaadin.box.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.vaadin.box.entity.BatteryEntity;

@Repository
public interface BatteryRepository extends JpaRepository<BatteryEntity, Long> {
}