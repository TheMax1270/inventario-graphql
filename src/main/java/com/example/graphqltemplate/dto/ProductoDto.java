package com.example.graphqltemplate.dto;
import java.io.Serializable;
import java.math.BigDecimal;
public record ProductoDto(Long id,String nombre,String descripcion,BigDecimal precioUnitario,String categoria) implements Serializable {}
