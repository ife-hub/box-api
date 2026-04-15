package org.vaadin.box.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.vaadin.box.entity.CameraEntity;

import java.util.List;

@Repository
public interface CameraRepository extends JpaRepository<CameraEntity, Long> {
    List<CameraEntity> findByBox_BoxId(Long boxId);
}