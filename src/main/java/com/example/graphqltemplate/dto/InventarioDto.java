package com.example.graphqltemplate.dto;
import java.io.Serializable;
import com.example.graphqltemplate.entity.Inventario;
public record InventarioDto(Long id,ProductoDto producto,AlmacenDto almacen,Integer cantidad) implements Serializable {
 public static InventarioDto from(Inventario i) {
  var p=i.getProducto(); var a=i.getAlmacen();
  return new InventarioDto(i.getId(),new ProductoDto(p.getId(),p.getNombre(),p.getDescripcion(),p.getPrecioUnitario(),p.getCategoria()),new AlmacenDto(a.getIdSede(),a.getNombre(),a.getDireccion()),i.getCantidad());
 }
}
