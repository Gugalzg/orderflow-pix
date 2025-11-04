package com.EspUniversitario.services;

import org.springframework.stereotype.Service;
import com.EspUniversitario.entities.Usuario;

@Service
public class AuthorizationService {

    // Churrasqueiro pode gerenciar cardápio/produtos
    public boolean canManageProducts(Usuario usuario) {
        return usuario.getTipoUsuario() == 1;
    }

    // Garçom pode criar pedidos
    public boolean canCreateOrders(Usuario usuario) {
        return usuario.getTipoUsuario() == 2;
    }

    // Churrasqueiro pode atualizar status dos pedidos (preparando, pronto)
    public boolean canUpdateOrderStatus(Usuario usuario) {
        return usuario.getTipoUsuario() == 1;
    }

    // Ambos podem visualizar pedidos
    public boolean canViewOrders(Usuario usuario) {
        return usuario.getTipoUsuario() == 1 || usuario.getTipoUsuario() == 2;
    }

    // Verificar se é churrasqueiro
    public boolean isChurrasqueiro(Usuario usuario) {
        return usuario.getTipoUsuario() == 1;
    }

    // Verificar se é garçom
    public boolean isGarcom(Usuario usuario) {
        return usuario.getTipoUsuario() == 2;
    }
}