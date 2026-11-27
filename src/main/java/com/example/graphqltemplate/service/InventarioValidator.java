package com.example.graphqltemplate.service;
import com.example.graphqltemplate.dto.*;
import com.example.graphqltemplate.exception.ValidacionException;
public final class InventarioValidator {
 private InventarioValidator() {}
 public static void sede(Long id) { if(id==null || id<=0) fail("idSede debe ser positivo."); }
 public static void pagina(Long id,int page,int size) { sede(id); paginacion(page,size); }
 public static void paginacion(int page,int size) { if(page<0 || size<1 || size>100) fail("page debe ser >= 0 y size debe estar entre 1 y 100."); }
 public static void registro(RegistroInventarioInput i) {
  if(i==null || i.producto()==null || i.almacen()==null) fail("Producto y almacen son obligatorios.");
  var p=i.producto(); var a=i.almacen(); sede(a.idSede());
  texto(p.nombre(),"nombre producto",255);texto(p.descripcion(),"descripcion",2000);texto(p.categoria(),"categoria",255);
  texto(a.nombre(),"nombre almacen",255);texto(a.direccion(),"direccion",255);
  if(p.precioUnitario()==null || p.precioUnitario().signum()<0) fail("precioUnitario debe ser no negativo.");
  var precio=p.precioUnitario().stripTrailingZeros();
  if(precio.scale()>2 || precio.precision()-precio.scale()>17) fail("precioUnitario admite hasta 17 enteros y 2 decimales.");
  if(i.cantidadInicial()==null || i.cantidadInicial()<0) fail("cantidadInicial debe ser no negativa.");
 }
 private static void texto(String v,String campo,int max) { if(v==null || v.isBlank() || v.trim().length()>max) fail(campo+" es obligatorio y admite hasta "+max+" caracteres."); }
 private static void fail(String message) { throw new ValidacionException(message); }
}
