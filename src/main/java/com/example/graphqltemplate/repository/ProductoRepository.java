package com.example.graphqltemplate.repository;
import com.example.graphqltemplate.entity.Producto;
import org.springframework.data.jpa.repository.JpaRepository;
public interface ProductoRepository extends JpaRepository<Producto,Long> {}
