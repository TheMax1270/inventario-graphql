package com.example.graphqltemplate.service;
import com.example.graphqltemplate.dto.*;
import com.example.graphqltemplate.repository.InventarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.*;
@Service @RequiredArgsConstructor
public class InventarioConsultaService {
 private final InventarioRepository inventarios;
 @Cacheable(cacheNames="inventario",key="#idSede + ':' + #page + ':' + #size")
 @Transactional(readOnly=true)
 public InventarioPagina consultar(Long idSede,int page,int size) {
  var p=inventarios.findByAlmacenIdSede(idSede,PageRequest.of(page,size,Sort.by("id").ascending()));
  return new InventarioPagina(p.getContent().stream().map(InventarioDto::from).toList(),p.getNumber(),p.getSize(),p.getTotalElements(),p.getTotalPages());
 }
}
