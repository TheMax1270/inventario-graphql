package com.example.graphqltemplate.repository;
import com.example.graphqltemplate.entity.Inventario;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
public interface InventarioRepository extends JpaRepository<Inventario,Long> {
 @EntityGraph(attributePaths={"producto","almacen"})
 Page<Inventario> findByAlmacenIdSede(Long idSede, Pageable pageable);
}
