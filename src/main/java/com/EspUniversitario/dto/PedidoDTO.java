package com.EspUniversitario.dto;

import java.util.List;

public class PedidoDTO {
	private Long cod_usuario;
	private Integer cod_mesa;
	private List<ItemDTO> itens;

	public PedidoDTO() {}

	public Long getCod_usuario() {
		return cod_usuario;
	}

	public void setCod_usuario(Long cod_usuario) {
		this.cod_usuario = cod_usuario;
	}

	public Integer getCod_mesa() {
		return cod_mesa;
	}

	public void setCod_mesa(Integer cod_mesa) {
		this.cod_mesa = cod_mesa;
	}

	public List<ItemDTO> getItens() {
		return itens;
	}

	public void setItens(List<ItemDTO> itens) {
		this.itens = itens;
	}

	public static class ItemDTO {
		private Long cod_produto;
		private Integer quantidade;

		public ItemDTO() {}

		public Long getCod_produto() {
			return cod_produto;
		}

		public void setCod_produto(Long cod_produto) {
			this.cod_produto = cod_produto;
		}

		public Integer getQuantidade() {
			return quantidade;
		}

		public void setQuantidade(Integer quantidade) {
			this.quantidade = quantidade;
		}
	}
}