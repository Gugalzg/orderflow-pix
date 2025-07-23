# Espetinho Universitário 🍢📱

Este projeto é uma **API desenvolvida em Java** para um aplicativo de pedidos de espetinhos. O foco é otimizar o atendimento em estabelecimentos de espetinhos, conectando garçons e churrasqueiros de forma rápida e eficiente.

## 📱 Visão Geral

O aplicativo é dividido em duas partes principais:

- **Garçom**: realiza o pedido no aplicativo e envia para a cozinha.
- **Churrasqueiro**: recebe o pedido em tempo real e prepara os espetinhos conforme solicitado.

A API Java serve como **backend** para esse sistema, gerenciando pedidos, usuários, autenticação e fluxo de comunicação entre garçom e churrasqueiro.

## 🧩 Funcionalidades da API

- Cadastro e autenticação de usuários (garçom e churrasqueiro)
- Criação e gerenciamento de pedidos
- Atualização de status dos pedidos (ex: "Recebido", "Em preparo", "Pronto")
- Listagem de pedidos por status ou por usuário
- Integração com o app mobile (via endpoints REST)

## 🛠️ Tecnologias Utilizadas

- **Java 21**
- **Spring Boot**
- **Spring Data JPA**
- **Banco de dados**: PostgreSQL ou MySQL (configurável)
- **Swagger** para documentação da API
- **JWT** para autenticação
- **Lombok** para simplificação do código

## 🚀 Como Rodar o Projeto

1. Clone o repositório:
   ```bash
   git clone https://github.com/Gugalzg/Espetinho-Universitario.git
   cd Espetinho-Universitario
