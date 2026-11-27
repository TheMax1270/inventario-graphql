package com.example.graphqltemplate.dto;
import java.io.Serializable;
import java.util.List;
public record InventarioPagina(List<InventarioDto> contenido,int pagina,int tamanio,long totalElementos,int totalPaginas) implements Serializable {
 public InventarioPagina { contenido=List.copyOf(contenido); }
}
