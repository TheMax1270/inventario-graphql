package com.example.graphqltemplate.entity;
import jakarta.persistence.*;
import lombok.*;
@Entity @Table(name="almacen") @Getter @Setter @NoArgsConstructor
public class Almacen {
 @Id private Long idSede;
 @Column(nullable=false) private String nombre;
 @Column(nullable=false) private String direccion;
}
