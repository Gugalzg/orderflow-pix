package com.EspUniversitario.services;

import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import com.EspUniversitario.entities.Usuario;
import com.EspUniversitario.entities.enums.TipoUsuario;
import com.EspUniversitario.repositories.Usuario_Repository;
import com.EspUniversitario.resources.exceptions.DatabaseException;
import com.EspUniversitario.services.exceptions.ResourceNotFoundException;

import jakarta.persistence.EntityNotFoundException;

@Service
public class Usuario_Service {

	@Autowired
	private Usuario_Repository repository;

	@Autowired
	private BCryptPasswordEncoder passwordEncoder;

	public List<Usuario> findAll(){
		return repository.findAll();
	}

	public Usuario findById(Long id) {
		Optional<Usuario> obj = repository.findById(id);
		return obj.orElseThrow(() -> new ResourceNotFoundException(id));
	
	}

	public Usuario insert(Usuario obj) {
		return repository.save(obj);
	}

	public void delete(Long id) {
		try {
			repository.deleteById(id);
		} catch (EmptyResultDataAccessException e) {
			throw new ResourceNotFoundException(id);
		} catch (DataIntegrityViolationException e) {
			throw new DatabaseException(e.getMessage());
		}
	}

	public Usuario update(Long id, Usuario obj) {
		try {
		Usuario entity = repository.getReferenceById(id);
		updateData(entity, obj);
		return repository.save(entity);
		}catch(EntityNotFoundException e) {
			throw new ResourceNotFoundException(id);
		}
	}

	private void updateData(Usuario entity, Usuario obj) {
		entity.setNome(obj.getNome());
		entity.setDescEmail(obj.getDescEmail());
		entity.setDesc_fone(obj.getDesc_fone());
		entity.setTipoUsuario(obj.getTipoUsuario());
	}

	public Usuario authenticate(String email, String senha) {
		Usuario usuario = repository.findByDescEmail(email);

		if (usuario != null && passwordEncoder.matches(senha, usuario.getDescSenha())) {
			return usuario;
		}

		throw new IllegalArgumentException("Email ou senha inválidos.");
	}
	
	public Usuario registerUser(Usuario usuario)  throws IllegalArgumentException {

		try {
			TipoUsuario.valueOf(usuario.getTipoUsuario()); // ✅ Valida se é 1 ou 2
		} catch (IllegalArgumentException e) {
			throw new IllegalArgumentException("Tipo de usuário inválido. Use 1 para Churrasqueiro ou 2 para Garçom.");
		}

		// Validar dados do usuário
        if (usuario.getNome() == null || usuario.getNome().trim().isEmpty()) {
            throw new IllegalArgumentException("Nome do usuário não pode ser vazio.");
        }
        if (usuario.getDescEmail() == null || !usuario.getDescEmail().matches("^[\\w-\\.]+@([\\w-]+\\.)+[\\w-]{2,4}$")) {
            throw new IllegalArgumentException("Email inválido.");
        }
        if (usuario.getDesc_fone() == null || usuario.getDesc_fone().trim().isEmpty()) {
            throw new IllegalArgumentException("Telefone não pode ser vazio.");
        }

		if (usuario.getDescSenha() == null || usuario.getDescSenha().trim().isEmpty()) {
			throw new IllegalArgumentException("Senha não pode ser vazia.");
		}

		if (usuario.getTipoUsuario() == null || (usuario.getTipoUsuario() != 1 && usuario.getTipoUsuario() != 2)) {
			throw new IllegalArgumentException("Tipo de usuário inválido. Use 1 para Churrasqueiro ou 2 para Garçom.");
		}

        // Tratar os dados
        usuario.setNome(usuario.getNome().trim());
        usuario.setDescEmail(usuario.getDescEmail().toLowerCase().trim());
        usuario.setDesc_fone(usuario.getDesc_fone().trim());
		usuario.setDescSenha(passwordEncoder.encode(usuario.getDescSenha()));
		usuario.setTipoUsuario(usuario.getTipoUsuario());

        // Salvar o usuário
        return repository.save(usuario);
		
	}
}
