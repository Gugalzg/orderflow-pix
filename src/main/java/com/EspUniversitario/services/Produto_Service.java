package com.EspUniversitario.services;

import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;


import com.EspUniversitario.entities.Produto;
import com.EspUniversitario.repositories.Produto_Repository;

@Service
public class Produto_Service {

	@Autowired
	private Produto_Repository repository;
	
	public List<Produto> findAll() {
		return repository.findAll();
	}

	public Produto findById(Long id) {
	    Optional<Produto> obj = repository.findById(id);
	    
	    if (obj.isPresent()) {
	        return obj.get();
	    } else {
	        throw new IllegalArgumentException("Produto não encontrado para o ID: " + id);
	    }
	}
		
	public Produto registerProduct(Produto produto)  throws IllegalArgumentException {
	        // Validar dados do usuário
	        if (produto.getDesc_produto() == null || produto.getDesc_produto().trim().isEmpty()) {
	            throw new IllegalArgumentException("Nome do produto não pode ser vazio.");
	        }
	        if (produto.getVl_valor() == null || produto.getVl_valor() <= 0) {
	            throw new IllegalArgumentException("Preço não pode ser vazio ou zero.");
	        }

	        // Tratar os dados
	        produto.setDesc_produto(produto.getDesc_produto().trim());
	        produto.setVl_valor(produto.getVl_valor());

	        // Se você estiver usando senhas, você deve hash a senha aqui
	        // Por exemplo: user.setPassword(passwordEncoder.encode(user.getPassword()));

	        // Salvar o usuário
	        return repository.save(produto);
			
		}	
		
}
