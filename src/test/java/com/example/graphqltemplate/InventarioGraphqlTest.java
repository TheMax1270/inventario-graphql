package com.example.graphqltemplate;
import com.example.graphqltemplate.controller.InventarioController;
import com.example.graphqltemplate.config.GraphqlScalarConfig;
import com.example.graphqltemplate.dto.*;
import com.example.graphqltemplate.exception.*;
import com.example.graphqltemplate.service.InventarioService;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.graphql.GraphQlTest;
import org.springframework.context.annotation.Import;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
@GraphQlTest(InventarioController.class)
@Import({GraphqlScalarConfig.class,GraphqlExceptionResolver.class})
class InventarioGraphqlTest {
 @Test void consultaAlmacenesConDefaults() {
  when(service.listarAlmacenes(0,10)).thenReturn(new AlmacenPagina(List.of(new AlmacenDto(7L,"Sede 7","Direccion 7")),0,10,1,1));
  graphql.document("{ almacenes { contenido { idSede nombre direccion } pagina tamanio totalElementos totalPaginas } }").execute()
   .path("almacenes.contenido[0].idSede").entity(String.class).isEqualTo("7")
   .path("almacenes.contenido[0].direccion").entity(String.class).isEqualTo("Direccion 7")
   .path("almacenes.tamanio").entity(Integer.class).isEqualTo(10);
 }
 @Test void consultaSegundaPaginaDeAlmacenes() {
  when(service.listarAlmacenes(1,2)).thenReturn(new AlmacenPagina(List.of(),1,2,2,1));
  graphql.document("{ almacenes(page:1,size:2) { pagina tamanio contenido { idSede } } }").execute()
   .path("almacenes.pagina").entity(Integer.class).isEqualTo(1);
  verify(service).listarAlmacenes(1,2);
 }
 @Test void errorControladoEnPaginacionDeAlmacenes() {
  when(service.listarAlmacenes(0,101)).thenThrow(new ValidacionException("size debe ser <= 100"));
  graphql.document("{ almacenes(size:101) { pagina } }").execute().errors()
   .satisfy(errors->assertEquals(org.springframework.graphql.execution.ErrorType.BAD_REQUEST,errors.getFirst().getErrorType()));
 }
 @Autowired GraphQlTester graphql;
 @MockitoBean InventarioService service;
 @Test void queryPaginadaConDefaults() {
  when(service.consultar(1L,0,10)).thenReturn(new InventarioPagina(List.of(),0,10,0,0));
  graphql.document("{ inventarioPorSede(idSede: 1) { pagina tamanio totalElementos contenido { id } } }").execute()
   .path("inventarioPorSede.pagina").entity(Integer.class).isEqualTo(0)
   .path("inventarioPorSede.tamanio").entity(Integer.class).isEqualTo(10)
   .path("inventarioPorSede.totalElementos").entity(String.class).isEqualTo("0");
 }
 @Test void mutationConDecimalExacto() {
  var dto=new InventarioDto(1L,new ProductoDto(2L,"Producto","Descripcion",new BigDecimal("123.45"),"Categoria"),new AlmacenDto(1L,"Sede 1","Direccion 1"),5);
  when(service.registrar(any())).thenReturn(dto);
  graphql.document("mutation { registrarProductoInventario(input:{producto:{nombre:\"Producto\",descripcion:\"Descripcion\",precioUnitario:\"123.45\",categoria:\"Categoria\"},almacen:{idSede:1,nombre:\"Sede 1\",direccion:\"Direccion 1\"},cantidadInicial:5}) { id cantidad producto { precioUnitario } almacen { idSede } } }")
   .execute().path("registrarProductoInventario.producto.precioUnitario").entity(String.class).isEqualTo("123.45");
  var captor=org.mockito.ArgumentCaptor.forClass(RegistroInventarioInput.class);verify(service).registrar(captor.capture());assertEquals(new BigDecimal("123.45"),captor.getValue().producto().precioUnitario());
 }
 @Test void validacionSeExponeComoBadRequest() {
  when(service.consultar(1L,-1,10)).thenThrow(new ValidacionException("page debe ser >= 0"));
  graphql.document("{ inventarioPorSede(idSede:1,page:-1) { pagina } }").execute().errors()
   .satisfy(errors->{assertEquals(1,errors.size());assertEquals(org.springframework.graphql.execution.ErrorType.BAD_REQUEST,errors.get(0).getErrorType());assertTrue(errors.get(0).getMessage().contains("page"));});
 }
 @Test void rechazaInputIncompletoAntesDeServicio() {
  graphql.document("mutation { registrarProductoInventario(input:{cantidadInicial:1}) { id } }").execute().errors().satisfy(errors->assertFalse(errors.isEmpty()));verifyNoInteractions(service);
 }
 @Test void idNoNumericoDevuelveErrorControlado() {
  graphql.document("{ inventarioPorSede(idSede:\"abc\") { pagina } }").execute().errors()
   .satisfy(errors->{assertEquals(1,errors.size());assertEquals(org.springframework.graphql.execution.ErrorType.BAD_REQUEST,errors.get(0).getErrorType());});
  verifyNoInteractions(service);
 }
 @Test void decimalInvalidoSeRechazaAntesDelServicio() {
  graphql.document("mutation { registrarProductoInventario(input:{producto:{nombre:\"P\",descripcion:\"D\",precioUnitario:\"no-decimal\",categoria:\"C\"},almacen:{idSede:1,nombre:\"A\",direccion:\"D\"},cantidadInicial:1}) { id } }")
   .execute().errors().satisfy(errors->assertFalse(errors.isEmpty()));
  verifyNoInteractions(service);
 }
}
