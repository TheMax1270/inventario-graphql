package com.example.graphqltemplate.service;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.*;
@Component @RequiredArgsConstructor
public class InventarioCacheInvalidator {
 private final CacheManager cacheManager;
 @TransactionalEventListener(phase=TransactionPhase.AFTER_COMMIT)
 public void invalidar(InventarioRegistrado evento) {
  var cache=cacheManager.getCache("inventario");
  if(cache!=null) cache.clear();
 }
}
