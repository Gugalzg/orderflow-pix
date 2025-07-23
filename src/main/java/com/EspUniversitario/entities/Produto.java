package com.EspUniversitario.entities;

import java.io.Serializable;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

@Entity
@Table(name = "TB_PRODUTO")
public class Produto implements Serializable {

	private static final long serialVersionUID = 1L;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long cod_produto;
	
	private String desc_produto;
	
	private Double vl_valor;
	
	@OneToMany(mappedBy = "cod_pedido_item.produto")
	private Set<Pedido_Item> pedido_item = new HashSet<>();
	
	public Produto() {
		
	}

	public Produto(Long cod_produto, String desc_produto, Double vl_valor) {
		super();
		this.cod_produto = cod_produto;
		this.desc_produto = desc_produto;
		this.vl_valor = vl_valor;
	}

	public Long getCod_produto() {
		return cod_produto;
	}

	public void setCod_produto(Long cod_produto) {
		this.cod_produto = cod_produto;
	}

	public String getDesc_produto() {
		return desc_produto;
	}

	public void setDesc_produto(String desc_produto) {
		this.desc_produto = desc_produto;
	}

	public Double getVl_valor() {
		return vl_valor;
	}

	public void setVl_valor(Double vl_valor) {
		this.vl_valor = vl_valor;
	}
	
	@JsonIgnore
	public Set<Pedido> getPedido(){
		Set<Pedido> set = new HashSet<>();
		for(Pedido_Item x : pedido_item) {
			set.add(x.getPedido());
		}
		return set;
	}

	@Override
	public int hashCode() {
		return Objects.hash(cod_produto);
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null)
			return false;
		if (getClass() != obj.getClass())
			return false;
		Produto other = (Produto) obj;
		return Objects.equals(cod_produto, other.cod_produto);
	}

}
