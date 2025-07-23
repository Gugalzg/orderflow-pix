package com.EspUniversitario.entities;

import java.io.Serializable;
import java.util.Objects;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.EspUniversitario.entities.pk.Pedido_Item_PK;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "TB_PEDIDO_ITEM")
public class Pedido_Item implements Serializable{

	private static final long serialVersionUID = 1L;

	@EmbeddedId
	private Pedido_Item_PK cod_pedido_item = new Pedido_Item_PK();
	
	private Integer qt_quantidade;
	
	private Double vl_valor;
	
	public Pedido_Item() {
		
	}

	public Pedido_Item(Pedido pedido, Produto produto, Integer qt_quantidade, Double vl_valor) {
		super();
		cod_pedido_item.setPedido(pedido);
		cod_pedido_item.setProduto(produto);
		this.qt_quantidade = qt_quantidade;
		this.vl_valor = vl_valor;
	}


	@JsonIgnore
	public Pedido getPedido() {
		return cod_pedido_item.getPedido();
	}

	public void setPedido(Pedido pedido) {
		cod_pedido_item.setPedido(pedido);
	}
	
	public Produto getProduto() {
		return cod_pedido_item.getProduto();
	}
	
	public void setProduct(Produto produto) {
		cod_pedido_item.setProduto(produto);
	}

	public Integer getQt_quantidade() {
		return qt_quantidade;
	}

	public void setQt_quantidade(Integer qt_quantidade) {
		this.qt_quantidade = qt_quantidade;
	}

	public Double getVl_valor() {
		return vl_valor;
	}

	public void setVl_valor(Double vl_valor) {
		this.vl_valor = vl_valor;
	}
	
	public Double getSubTotal() {
		return vl_valor * qt_quantidade;
	}

	@Override
	public int hashCode() {
		return Objects.hash(cod_pedido_item);
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null)
			return false;
		if (getClass() != obj.getClass())
			return false;
		Pedido_Item other = (Pedido_Item) obj;
		return Objects.equals(cod_pedido_item, other.cod_pedido_item);
	}
	
	

}
