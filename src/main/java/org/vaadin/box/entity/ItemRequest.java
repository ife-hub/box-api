package org.vaadin.box.entity;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ItemRequest {
    public String name;
    public Double weight;
    public String code;
}