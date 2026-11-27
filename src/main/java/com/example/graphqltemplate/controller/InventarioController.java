package com.example.graphqltemplate.controller;
import com.example.graphqltemplate.dto.*;
import com.example.graphqltemplate.service.InventarioService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.graphql.data.method.annotation.*;
@Controller @RequiredArgsConstructor
public class InventarioController {
 private final InventarioService service;
 @QueryMapping public AlmacenPagina almacenes(@Argument int page,@Argument int size) { return service.listarAlmacenes(page,size); }
 @QueryMapping public InventarioPagina inventarioPorSede(@Argument Long idSede,@Argument int page,@Argument int size) { return service.consultar(idSede,page,size); }
 @MutationMapping public InventarioDto registrarProductoInventario(@Argument RegistroInventarioInput input) { return service.registrar(input); }
}
