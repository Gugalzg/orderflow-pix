package com.EspUniversitario.resources;

import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.EspUniversitario.dto.AuthDTO;
import com.EspUniversitario.entities.Usuario;
import com.EspUniversitario.services.Usuario_Service;

import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping(value = "/usuarios")
@Tag(name = "Usuarios", description = "Operações relacionadas aos usuários")
public class Usuario_Resources {

	@Autowired
	private Usuario_Service service;


	@PostMapping("/login")
	public ResponseEntity<?> login(@RequestBody AuthDTO authDTO) {
		try {
			Usuario usuario = service.authenticate(authDTO.getDescEmail(), authDTO.getDescSenha());

			// Retorno com informações de controle
			Map<String, Object> response = new HashMap<>();
			response.put("message", "Login realizado com sucesso");
			response.put("usuario", usuario.getNome());
			response.put("userId", usuario.getCod_usuario());

			// Permissões baseadas no tipo (sem expor o tipo)
			response.put("permissions", getPermissions(usuario.getTipoUsuario()));

			return ResponseEntity.ok().body(response);
		} catch (IllegalArgumentException e) {
			return ResponseEntity.badRequest().body("Erro: " + e.getMessage());
		}
	}

	@PostMapping("/register")
	public ResponseEntity<?> register(@RequestBody Usuario usuario) {
		try {
			Usuario novoUsuario = service.registerUser(usuario);
			return ResponseEntity.ok().body("Usuário registrado com sucesso: " + novoUsuario.getNome());
		} catch (IllegalArgumentException e) {
			return ResponseEntity.badRequest().body("Erro: " + e.getMessage());
		}
	}

	@GetMapping(value = "/{id}")
	public ResponseEntity<Usuario> findById(@PathVariable Long id) {
		Usuario obj = service.findById(id);
		return ResponseEntity.ok().body(obj);
	}

	@PostMapping
	public ResponseEntity<Usuario> insert(@RequestBody Usuario obj) {
		obj = service.insert(obj);
		URI uri = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
				.buildAndExpand(obj.getCod_usuario()).toUri();
		return ResponseEntity.created(uri).body(obj);
	}

	@DeleteMapping(value = "/{id}")
	public ResponseEntity<Void> delete(@PathVariable Long id) {
		service.delete(id);
		return ResponseEntity.noContent().build();
	}

	@PutMapping(value = "/{id}")
	public ResponseEntity<Usuario> update(@PathVariable Long id, @RequestBody Usuario obj) {
		obj = service.update(id, obj);
		return ResponseEntity.ok().body(obj);
	}

	@GetMapping
	public ResponseEntity<List<Usuario>> findAll() {
		List<Usuario> list = service.findAll();
		return ResponseEntity.ok().body(list);
	}

	private Map<String, Boolean> getPermissions(Integer tipoUsuario) {
		Map<String, Boolean> permissions = new HashMap<>();

		if (tipoUsuario == 1) { // Churrasqueiro
			permissions.put("canManageProducts", true);
			permissions.put("canUpdateOrderStatus", true);
			permissions.put("canCreateOrders", false);
		} else { // Garçom
			permissions.put("canManageProducts", false);
			permissions.put("canUpdateOrderStatus", false);
			permissions.put("canCreateOrders", true);
		}

		permissions.put("canViewOrders", true); // Ambos podem ver

		return permissions;
	}


}
