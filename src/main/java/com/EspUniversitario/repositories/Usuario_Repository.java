package com.EspUniversitario.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import com.EspUniversitario.entities.Usuario;

public interface Usuario_Repository extends JpaRepository<Usuario, Long> {
    Usuario findByDescEmail(String descEmail);
}
