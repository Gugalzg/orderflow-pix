package com.EspUniversitario.services;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.EspUniversitario.dto.PedidoDTO;
import com.EspUniversitario.entities.Pedido;
import com.EspUniversitario.entities.Pedido_Item;
import com.EspUniversitario.entities.Produto;
import com.EspUniversitario.entities.Usuario;
import com.EspUniversitario.entities.enums.Pedido_Situacao;
import com.EspUniversitario.repositories.Pedido_Item_Repository;
import com.EspUniversitario.repositories.Pedido_Repository;

import jakarta.transaction.Transactional;

@Service
public class Pedido_Service {

	@Autowired
	private Pedido_Repository repository;
	
	@Autowired
	private Produto_Service produtoService;
	
	@Autowired
	private Usuario_Service usuarioService;
	
	@Autowired
	private Pedido_Item_Repository pedidoItemRepository;
	
	public List<Pedido> findAll(){
		return repository.findAll();
	}

	public Pedido findById(Long id) {
		Optional<Pedido> obj = repository.findById(id);
		return obj.get();			
	}

	@Transactional
	public Pedido createPedido(PedidoDTO pedidoDTO) {
	    // Validar dados de entrada
	    if (pedidoDTO.getCod_usuario() == null) {
	        throw new IllegalArgumentException("Código do usuário é obrigatório");
	    }
	    
	    if (pedidoDTO.getItens() == null || pedidoDTO.getItens().isEmpty()) {
	        throw new IllegalArgumentException("Pedido deve conter pelo menos um item");
	    }
	    // Buscar usuário
	    Usuario usuario = usuarioService.findById(pedidoDTO.getCod_usuario());
	    
	    // Criar pedido
	    Pedido pedido = new Pedido();
	    pedido.setDt_criacao(Instant.now());
	    pedido.setPedidoSituacao(Pedido_Situacao.AGUARDANDO_PAGAMENTO);
	    pedido.setUsuario(usuario);
		pedido.setCod_mesa(pedidoDTO.getCod_mesa());
	    
	    // Salvar pedido primeiro
	    pedido = repository.save(pedido);
	    
	    // Adicionar itens ao pedido
	    for (PedidoDTO.ItemDTO itemDTO : pedidoDTO.getItens()) {
	        if (itemDTO.getCod_produto() == null || itemDTO.getQuantidade() == null || itemDTO.getQuantidade() <= 0) {
	            throw new IllegalArgumentException("Produto e quantidade são obrigatórios e quantidade deve ser maior que zero");
	        }
			// Buscar produto
	        Produto produto = produtoService.findById(itemDTO.getCod_produto());

			if (produto == null) {
	            throw new IllegalArgumentException("Produto com ID " + itemDTO.getCod_produto() + " não encontrado");
	        }

	        Pedido_Item pedidoItem = new Pedido_Item(
	            pedido,
	            produto,
	            itemDTO.getQuantidade(),
	            produto.getVl_valor()
	        );
	        
	        pedidoItemRepository.save(pedidoItem);
	    }
		return repository.findById(pedido.getCod_pedido()).orElse(pedido);
	}
}

