package com.EspUniversitario.resources;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.EspUniversitario.dto.PedidoDTO;
import com.EspUniversitario.entities.Pedido;
import com.EspUniversitario.services.Pedido_Service;

import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping(value = "/pedidos")
@Tag(name = "Pedidos", description = "Operações relacionadas aos pedidos")
public class Pedido_Resource {

    @Autowired
    private Pedido_Service service;

    @GetMapping
    public ResponseEntity<List<Pedido>> findAll(){
        List<Pedido> list = service.findAll();
        return ResponseEntity.ok().body(list);
    }

    @GetMapping(value = "/{id}")
    public ResponseEntity<Pedido> findById(@PathVariable Long id){
        Pedido obj = service.findById(id);
        return ResponseEntity.ok().body(obj);
    }

    @PostMapping
    public ResponseEntity<?> createPedido(@RequestBody PedidoDTO pedidoDTO) {
        try {
            System.out.println("Recebido usuário: " + pedidoDTO.getCod_usuario());

            if (pedidoDTO.getItens() != null) {
                System.out.println("Quantidade de itens: " + pedidoDTO.getItens().size());
            } else {
                System.out.println("Lista de itens está null");
            }

            Pedido pedido = service.createPedido(pedidoDTO);
            return ResponseEntity.status(HttpStatus.CREATED).body(pedido);
        } catch (IllegalArgumentException e) {
            System.err.println("Erro de validação: " + e.getMessage());
            return ResponseEntity.badRequest().body("Erro: " + e.getMessage());
        } catch (Exception e) {
            System.err.println("Erro interno: " + e.getMessage());
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Erro interno do servidor");
        }
    }
}