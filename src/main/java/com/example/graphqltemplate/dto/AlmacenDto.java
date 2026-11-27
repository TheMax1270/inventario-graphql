package com.example.graphqltemplate.dto;
import java.io.Serializable;
public record AlmacenDto(Long idSede,String nombre,String direccion) implements Serializable {}
