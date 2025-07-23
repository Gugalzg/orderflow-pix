package com.EspUniversitario.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import com.EspUniversitario.entities.Produto;

public interface Produto_Repository extends JpaRepository<Produto, Long> {

}
