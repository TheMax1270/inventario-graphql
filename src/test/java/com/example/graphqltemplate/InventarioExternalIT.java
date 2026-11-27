package com.example.graphqltemplate;

import com.example.graphqltemplate.dto.*;
import com.example.graphqltemplate.repository.*;
import com.example.graphqltemplate.service.InventarioService;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.graphql.ExecutionGraphQlService;
import org.springframework.graphql.test.tester.ExecutionGraphQlServiceTester;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import static org.junit.jupiter.api.Assertions.*;

// Solo mvn -Pintegration verify; requiere MySQL y Redis reales y una BD exclusiva de pruebas.
@SpringBootTest
class InventarioExternalIT {
 @Test void almacenesPaginadosIncluyenNuevaSedeYReutilizanExistente() {
  registrar(sede);registrar(sede);registrar(sede+1);
  var first=service.listarAlmacenes(0,1);var second=service.listarAlmacenes(1,1);
  assertEquals(2,first.totalElementos());assertEquals(2,first.totalPaginas());
  assertEquals(sede,first.contenido().getFirst().idSede());assertEquals(sede+1,second.contenido().getFirst().idSede());
 }
 @Autowired InventarioService service;
 @Autowired InventarioRepository inventarios;
 @Autowired ProductoRepository productos;
 @Autowired AlmacenRepository almacenes;
 @Autowired StringRedisTemplate redis;
 @Autowired CacheManager cache;
 @Autowired JdbcTemplate jdbc;
 @Autowired PlatformTransactionManager tx;
 @Autowired ExecutionGraphQlService graphql;
 final List<InventarioDto> creados=new ArrayList<>();
 long sede;
 @BeforeEach void setup() { sede=System.currentTimeMillis()*100+(long)(Math.random()*99); }
 InventarioDto registrar(long id) {
  var dto=service.registrar(new RegistroInventarioInput(new ProductoInput("Prueba integracion","Temporal",new BigDecimal("12.50"),"Pruebas"),new AlmacenInput(id,"Sede IT "+id,"Direccion IT"),5));
  creados.add(dto);return dto;
 }
 @AfterEach void cleanup() {
  new TransactionTemplate(tx).executeWithoutResult(s->{
   for(var d:creados) inventarios.deleteById(d.id());
   inventarios.flush();
   for(var d:creados) productos.deleteById(d.producto().id());
   productos.flush();
   creados.stream().map(d->d.almacen().idSede()).distinct().forEach(almacenes::deleteById);
  });
  cache.getCache("inventario").clear();
 }
 @Test void registroMysqlSeparacionPaginacionYCacheRedisReal() {
  registrar(sede);registrar(sede);registrar(sede+1);
  var page=service.consultar(sede,0,1);
  assertEquals(2,page.totalElementos());assertEquals(2,page.totalPaginas());assertEquals(1,page.contenido().size());
  assertEquals(1,service.consultar(sede+1,0,10).totalElementos());
  String key="inventario::"+sede+":0:1";
  assertEquals(Boolean.TRUE,redis.hasKey(key));
  Long ttl=redis.getExpire(key,TimeUnit.SECONDS);assertNotNull(ttl);assertTrue(ttl>0 && ttl<=300);
  registrar(sede);assertEquals(Boolean.FALSE,redis.hasKey(key));
  assertEquals(3,service.consultar(sede,0,1).totalElementos());
 }
 @Test void restriccionesRelacionalesExisten() {
  Integer unique=jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS WHERE CONSTRAINT_SCHEMA=DATABASE() AND TABLE_NAME='inventario' AND CONSTRAINT_NAME='uk_inventario_producto_almacen' AND CONSTRAINT_TYPE='UNIQUE'",Integer.class);
  Integer fk=jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS WHERE CONSTRAINT_SCHEMA=DATABASE() AND TABLE_NAME='inventario' AND CONSTRAINT_TYPE='FOREIGN KEY'",Integer.class);
  assertEquals(1,unique);assertEquals(2,fk);
 }
 @Test void graphqlConsultaInventarioPersistido() {
  registrar(sede);
  ExecutionGraphQlServiceTester.create(graphql).document("query($id:ID!){ inventarioPorSede(idSede:$id){ contenido { cantidad producto { precioUnitario } } } }")
   .variable("id",Long.toString(sede)).execute().path("inventarioPorSede.contenido[0].producto.precioUnitario").entity(String.class).isEqualTo("12.50");
 }
}
