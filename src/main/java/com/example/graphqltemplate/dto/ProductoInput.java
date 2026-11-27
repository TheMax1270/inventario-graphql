package com.example.graphqltemplate.dto;
import java.math.BigDecimal;
public record ProductoInput(String nombre,String descripcion,BigDecimal precioUnitario,String categoria) {}
