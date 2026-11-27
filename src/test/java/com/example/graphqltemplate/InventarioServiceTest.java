package com.example.graphqltemplate;
import com.example.graphqltemplate.dto.*;
import com.example.graphqltemplate.entity.*;
import com.example.graphqltemplate.repository.*;
import com.example.graphqltemplate.service.*;
import com.example.graphqltemplate.exception.ValidacionException;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
@ExtendWith(MockitoExtension.class)
class InventarioServiceTest {
 @Test void listaAlmacenesConPaginacionYOrdenEstable() {
  var a=new Almacen();a.setIdSede(7L);a.setNombre("Sede 7");a.setDireccion("Direccion 7");
  var pageable=PageRequest.of(1,2,Sort.by("idSede").ascending());
  when(almacenes.findAll(pageable)).thenReturn(new PageImpl<>(List.of(a),pageable,3));
  var result=service.listarAlmacenes(1,2);
  assertEquals(1,result.pagina());assertEquals(2,result.tamanio());assertEquals(3,result.totalElementos());assertEquals(2,result.totalPaginas());
  assertEquals(new AlmacenDto(7L,"Sede 7","Direccion 7"),result.contenido().getFirst());
  verify(almacenes).findAll(pageable);verifyNoInteractions(productos,inventarios);
 }
 @Test void listaAlmacenesVacios() {
  var p=PageRequest.of(0,10,Sort.by("idSede").ascending());
  when(almacenes.findAll(p)).thenReturn(Page.empty(p));
  var result=service.listarAlmacenes(0,10);assertTrue(result.contenido().isEmpty());assertEquals(0,result.totalElementos());
 }
 @Test void rechazaPaginaInvalidaDeAlmacenes() {
  assertThrows(ValidacionException.class,()->service.listarAlmacenes(-1,10));verifyNoInteractions(almacenes);
 }
 @Test void rechazaTamanioInvalidoDeAlmacenes() {
  assertThrows(ValidacionException.class,()->service.listarAlmacenes(0,0));
  assertThrows(ValidacionException.class,()->service.listarAlmacenes(0,101));verifyNoInteractions(almacenes);
 }
 @Mock ProductoRepository productos; @Mock AlmacenRepository almacenes;
 @Mock InventarioRepository inventarios; @Mock ApplicationEventPublisher events;
 InventarioService service; InventarioConsultaService consultas;
 static RegistroInventarioInput input(long sede,int cantidad,BigDecimal precio) {
  return new RegistroInventarioInput(new ProductoInput("Producto","Descripcion",precio,"Categoria"),new AlmacenInput(sede,"Sede "+sede,"Direccion "+sede),cantidad);
 }
 @BeforeEach void setup() { consultas=new InventarioConsultaService(inventarios);service=new InventarioService(productos,almacenes,inventarios,consultas,events); }
 void writes() {
  when(productos.save(any())).thenAnswer(i->{Producto p=i.getArgument(0);p.setId(10L);return p;});
  when(inventarios.saveAndFlush(any())).thenAnswer(i->{Inventario v=i.getArgument(0);v.setId(20L);return v;});
 }
 @Test void registraProductoAlmacenEInventario() {
  writes();when(almacenes.save(any())).thenAnswer(i->i.getArgument(0));
  var dto=service.registrar(input(1,5,new BigDecimal("12.50")));
  assertEquals(20L,dto.id());assertEquals(5,dto.cantidad());assertEquals(1L,dto.almacen().idSede());
  assertEquals(new BigDecimal("12.50"),dto.producto().precioUnitario());
  verify(events).publishEvent(new InventarioRegistrado(20L));
 }
 @Test void reutilizaAlmacenCoherente() {
  writes();var a=new Almacen();a.setIdSede(1L);a.setNombre("Sede 1");a.setDireccion("Direccion 1");
  when(almacenes.findById(1L)).thenReturn(Optional.of(a));
  service.registrar(input(1,0,BigDecimal.ZERO));verify(almacenes,never()).save(any());
 }
 @Test void rechazaAlmacenIncoherente() {
  var a=new Almacen();a.setIdSede(1L);a.setNombre("Otra sede");a.setDireccion("Direccion 1");
  when(almacenes.findById(1L)).thenReturn(Optional.of(a));
  assertThrows(ValidacionException.class,()->service.registrar(input(1,1,BigDecimal.ONE)));
  verifyNoInteractions(productos,inventarios,events);
 }
 @Test void rechazaCantidadNegativa() { assertThrows(ValidacionException.class,()->service.registrar(input(1,-1,BigDecimal.ONE)));verifyNoInteractions(productos,almacenes,inventarios,events); }
 @Test void rechazaPrecioNegativo() { assertThrows(ValidacionException.class,()->service.registrar(input(1,1,new BigDecimal("-0.01"))));verifyNoInteractions(productos,almacenes,inventarios,events); }
 @Test void rechazaCamposObligatorios() { assertThrows(ValidacionException.class,()->service.registrar(new RegistroInventarioInput(null,null,null))); }
 @Test void rechazaCamposEnBlanco() { assertThrows(ValidacionException.class,()->service.registrar(new RegistroInventarioInput(new ProductoInput(" ","d",BigDecimal.ONE,"c"),new AlmacenInput(1L,"a","d"),1))); }
 @Test void rechazaSedeInvalida() { assertThrows(ValidacionException.class,()->service.registrar(input(0,1,BigDecimal.ONE))); }
 @Test void rechazaPrecioFueraDePrecision() {
  assertThrows(ValidacionException.class,()->service.registrar(input(1,1,new BigDecimal("0.001"))));
  assertThrows(ValidacionException.class,()->service.registrar(input(1,1,new BigDecimal("100000000000000000.00"))));
 }
 @Test void validaPaginacionAntesDeConsultar() {
  for(int[] pair:new int[][]{{-1,10},{0,0},{0,101}}) assertThrows(ValidacionException.class,()->service.consultar(1L,pair[0],pair[1]));
  assertThrows(ValidacionException.class,()->service.consultar(-1L,0,10));verifyNoInteractions(inventarios);
 }
 @Test void consultaPorSedeConOrdenEstableYPaginacion() {
  var pageable=PageRequest.of(1,2,Sort.by("id").ascending());
  when(inventarios.findByAlmacenIdSede(7L,pageable)).thenReturn(new PageImpl<>(List.of(),pageable,2));
  var r=service.consultar(7L,1,2);assertEquals(1,r.pagina());assertEquals(2,r.tamanio());assertEquals(2,r.totalElementos());assertEquals(1,r.totalPaginas());
  verify(inventarios).findByAlmacenIdSede(7L,pageable);
 }
 @Test void separaConsultasPorSede() {
  when(inventarios.findByAlmacenIdSede(anyLong(),any())).thenAnswer(i->new PageImpl<>(List.of(),i.getArgument(1),0));
  service.consultar(1L,0,10);service.consultar(2L,0,10);
  verify(inventarios).findByAlmacenIdSede(eq(1L),any());verify(inventarios).findByAlmacenIdSede(eq(2L),any());
 }
 @Test void noPublicaEventoSiFallaPersistencia() {
  when(almacenes.save(any())).thenAnswer(i->i.getArgument(0));when(productos.save(any())).thenThrow(new IllegalStateException("fallo simulado"));
  assertThrows(IllegalStateException.class,()->service.registrar(input(1,1,BigDecimal.ONE)));verifyNoInteractions(events);
 }
}
