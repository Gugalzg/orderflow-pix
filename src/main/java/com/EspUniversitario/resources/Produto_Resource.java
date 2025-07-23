package com.EspUniversitario.resources;

import java.util.List;

import com.EspUniversitario.dto.ProdutoDTO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.EspUniversitario.entities.Produto;
import com.EspUniversitario.services.Produto_Service;

import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping(value = "/produtos")
@Tag(name = "Produtos", description = "Operações relacionadas aos produtos")
public class Produto_Resource {

	@Autowired
	private Produto_Service service;
	
	@GetMapping
	public ResponseEntity<List<Produto>> findAll(){
		List<Produto> list = service.findAll();
		
		return ResponseEntity.ok().body(list);
	}

	@GetMapping(value = "/{id}")
	public ResponseEntity<Produto> findById(@PathVariable Long id){
		Produto obj = service.findById(id);
		return ResponseEntity.ok().body(obj);
 	}

	@PostMapping
	public ResponseEntity<Produto> createProduto(@RequestBody ProdutoDTO produtoDTO) {
		try {
			Produto produto = new Produto();
			produto.setDesc_produto(produtoDTO.getDesc_produto());
			produto.setVl_valor(produtoDTO.getVl_valor());

			Produto novoProduto = service.registerProduct(produto);
			return ResponseEntity.status(HttpStatus.CREATED).body(novoProduto);
		} catch (IllegalArgumentException e) {
			return ResponseEntity.badRequest().build();
		}
	}
}
