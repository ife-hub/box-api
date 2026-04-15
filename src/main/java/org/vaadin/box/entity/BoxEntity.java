package org.vaadin.box.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonManagedReference;
import jakarta.persistence.*;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Entity
@Getter
@Setter
public class BoxEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long boxId;

    @Column(length = 20, nullable = false, unique = true)
    private String txref;

    @OneToOne(cascade = CascadeType.ALL)
    @JoinColumn(name = "batteryId")
    @JsonManagedReference
    private BatteryEntity battery;

    @Column(nullable = false)
    @Max(value = 500, message = "Box Weight cannot exceed 500 grams")
    @Min(value = 0, message = "Box weight cannot be lower than 0 grams")
    private Double boxWeight;

    @OneToMany(mappedBy = "box", cascade = CascadeType.ALL)
    @JsonManagedReference
    private List<CameraEntity> cameras;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BoxState boxState;

    @OneToMany(mappedBy = "box", cascade = CascadeType.ALL)
    @JsonManagedReference
    private List<ItemEntity> items;
}
