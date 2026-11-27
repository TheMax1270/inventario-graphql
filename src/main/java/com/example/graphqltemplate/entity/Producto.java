package com.example.graphqltemplate.entity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import lombok.*;
@Entity @Table(name="producto") @Getter @Setter @NoArgsConstructor
public class Producto {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false) private String nombre;
 @Column(nullable=false, length=2000) private String descripcion;
 @Column(nullable=false, precision=19, scale=2) private BigDecimal precioUnitario;
 @Column(nullable=false) private String categoria;
}
