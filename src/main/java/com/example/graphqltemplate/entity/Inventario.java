package com.example.graphqltemplate.entity;
import jakarta.persistence.*;
import lombok.*;
@Entity @Table(name="inventario", uniqueConstraints=@UniqueConstraint(name="uk_inventario_producto_almacen", columnNames={"producto_id","almacen_id_sede"}))
@Getter @Setter @NoArgsConstructor
public class Inventario {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="producto_id", nullable=false, foreignKey=@ForeignKey(name="fk_inventario_producto")) private Producto producto;
 @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="almacen_id_sede", nullable=false, foreignKey=@ForeignKey(name="fk_inventario_almacen")) private Almacen almacen;
 @Column(nullable=false) private Integer cantidad;
}
