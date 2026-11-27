package com.example.graphqltemplate;
import com.example.graphqltemplate.service.*;
import com.example.graphqltemplate.repository.InventarioRepository;
import java.util.List;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.*;
import org.springframework.context.annotation.*;
import org.springframework.data.domain.PageImpl;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.*;
import org.springframework.transaction.support.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
@SpringJUnitConfig(CacheTransactionTest.Config.class)
class CacheTransactionTest {
 @Configuration @EnableCaching static class Config {
  @Bean CacheManager cacheManager() { return new ConcurrentMapCacheManager("inventario"); }
  @Bean InventarioRepository repository() { return mock(InventarioRepository.class); }
  @Bean InventarioConsultaService consultas(InventarioRepository r) { return new InventarioConsultaService(r); }
  @Bean InventarioCacheInvalidator invalidator(CacheManager m) { return new InventarioCacheInvalidator(m); }
  @Bean org.springframework.transaction.event.TransactionalEventListenerFactory eventFactory() { return new org.springframework.transaction.event.TransactionalEventListenerFactory(); }
  @Bean PlatformTransactionManager tx() { return new AbstractPlatformTransactionManager() {
   @Override protected Object doGetTransaction() { return new Object(); }
   @Override protected void doBegin(Object t,TransactionDefinition d) {}
   @Override protected void doCommit(DefaultTransactionStatus s) {}
   @Override protected void doRollback(DefaultTransactionStatus s) {}
  }; }
 }
 @Autowired CacheManager cache; @Autowired InventarioConsultaService consultas;
 @Autowired InventarioRepository repository; @Autowired ApplicationEventPublisher events;
 @Autowired PlatformTransactionManager tx;
 @BeforeEach void setup() {
  cache.getCache("inventario").clear();reset(repository);
  when(repository.findByAlmacenIdSede(anyLong(),any())).thenAnswer(i->new PageImpl<>(List.of(),i.getArgument(1),0));
 }
 @Test void cacheDistingueSedePaginaYTamanio() {
  consultas.consultar(1L,0,10);consultas.consultar(1L,0,10);
  consultas.consultar(2L,0,10);consultas.consultar(1L,1,10);consultas.consultar(1L,0,20);
  verify(repository,times(4)).findByAlmacenIdSede(anyLong(),any());
 }
 @Test void invalidaSoloDespuesDelCommit() {
  consultas.consultar(1L,0,10);
  new TransactionTemplate(tx).executeWithoutResult(s->{
   events.publishEvent(new InventarioRegistrado(10L));
   assertNotNull(cache.getCache("inventario").get("1:0:10"));
  });
  assertNull(cache.getCache("inventario").get("1:0:10"));
  consultas.consultar(1L,0,10);verify(repository,times(2)).findByAlmacenIdSede(anyLong(),any());
 }
 @Test void rollbackConservaCache() {
  consultas.consultar(1L,0,10);
  new TransactionTemplate(tx).executeWithoutResult(s->{events.publishEvent(new InventarioRegistrado(10L));s.setRollbackOnly();});
  assertNotNull(cache.getCache("inventario").get("1:0:10"));
 }
 @Test void dtoPuedeSerializarseParaRedis() throws Exception {
  var dto=consultas.consultar(1L,0,10);var bytes=new java.io.ByteArrayOutputStream();
  try(var stream=new java.io.ObjectOutputStream(bytes)) { stream.writeObject(dto); }
  try(var stream=new java.io.ObjectInputStream(new java.io.ByteArrayInputStream(bytes.toByteArray()))) { assertEquals(dto,stream.readObject()); }
 }
}
