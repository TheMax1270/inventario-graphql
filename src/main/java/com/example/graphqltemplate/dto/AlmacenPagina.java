package com.example.graphqltemplate.dto;

import java.util.List;

public record AlmacenPagina(List<AlmacenDto> contenido, int pagina, int tamanio,
                            long totalElementos, int totalPaginas) {
    public AlmacenPagina { contenido = List.copyOf(contenido); }
}
