package com.example.graphqltemplate.service;
import com.example.graphqltemplate.dto.*;
import com.example.graphqltemplate.entity.*;
import com.example.graphqltemplate.repository.*;
import com.example.graphqltemplate.exception.ValidacionException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.context.ApplicationEventPublisher;
@Service @RequiredArgsConstructor
public class InventarioService {
 private final ProductoRepository productos;
 private final AlmacenRepository almacenes;
 private final InventarioRepository inventarios;
 private final InventarioConsultaService consultas;
 private final ApplicationEventPublisher events;
 @Transactional(readOnly=true)
 public AlmacenPagina listarAlmacenes(int page,int size) {
  InventarioValidator.paginacion(page,size);
  var resultado=almacenes.findAll(org.springframework.data.domain.PageRequest.of(page,size,org.springframework.data.domain.Sort.by("idSede").ascending()));
  return new AlmacenPagina(resultado.getContent().stream()
    .map(a->new AlmacenDto(a.getIdSede(),a.getNombre(),a.getDireccion())).toList(),
    resultado.getNumber(),resultado.getSize(),resultado.getTotalElements(),resultado.getTotalPages());
 }
 public InventarioPagina consultar(Long idSede,int page,int size) {
  InventarioValidator.pagina(idSede,page,size);
  return consultas.consultar(idSede,page,size);
 }
 @Transactional
 public InventarioDto registrar(RegistroInventarioInput input) {
  InventarioValidator.registro(input);
  var a=input.almacen();var p=input.producto();
  var almacen=almacenes.findById(a.idSede()).orElseGet(()->{
   var nuevo=new Almacen();nuevo.setIdSede(a.idSede());nuevo.setNombre(a.nombre().trim());nuevo.setDireccion(a.direccion().trim());
   return almacenes.save(nuevo);
  });
  if(!almacen.getNombre().equals(a.nombre().trim()) || !almacen.getDireccion().equals(a.direccion().trim()))
   throw new ValidacionException("La sede existente tiene nombre o direccion diferentes.");
  var producto=new Producto();producto.setNombre(p.nombre().trim());producto.setDescripcion(p.descripcion().trim());producto.setPrecioUnitario(p.precioUnitario());producto.setCategoria(p.categoria().trim());
  producto=productos.save(producto);
  var inventario=new Inventario();inventario.setProducto(producto);inventario.setAlmacen(almacen);inventario.setCantidad(input.cantidadInicial());
  inventario=inventarios.saveAndFlush(inventario);
  events.publishEvent(new InventarioRegistrado(inventario.getId()));
  return InventarioDto.from(inventario);
 }
}
