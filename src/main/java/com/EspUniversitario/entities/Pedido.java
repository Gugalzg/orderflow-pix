package com.EspUniversitario.entities;

import java.io.Serializable;
import java.time.Instant;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

import com.EspUniversitario.entities.enums.Pedido_Situacao;
import com.fasterxml.jackson.annotation.JsonFormat;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

@Entity
@Table(name = "TB_PEDIDO")
public class Pedido implements Serializable{

	private static final long serialVersionUID = 1L;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long cod_pedido;
	
	@JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "GMT")
	private Instant dt_criacao;
	
	private Integer pedido_situacao;

	private Integer cod_mesa;
	
	@ManyToOne
	@JoinColumn(name = "cod_usuario")
	private Usuario usuario;
	
	@OneToMany(mappedBy = "cod_pedido_item.pedido")
	private Set<Pedido_Item> pedido_item = new HashSet<>();

	public Pedido() {

	}

    public Pedido(Long cod_pedido, Instant dt_criacao, Pedido_Situacao pedido_situacao, Usuario usuario, Integer cod_mesa) {
	  super();
	  this.cod_pedido = cod_pedido;
	  this.dt_criacao = dt_criacao;
	  setPedidoSituacao(pedido_situacao);
      this.usuario = usuario;
	  this.cod_mesa = cod_mesa;
    }

	public Long getCod_pedido() {
		return cod_pedido;
	}

	public void setCod_pedido(Long cod_pedido) {
		this.cod_pedido = cod_pedido;
	}

	public Instant getDt_criacao() {
		return dt_criacao;
	}

	public void setDt_criacao(Instant dt_criacao) {
		this.dt_criacao = dt_criacao;
	}

	public Pedido_Situacao getPedidoSituacao() {
		return Pedido_Situacao.valueOf(pedido_situacao);
	}

	public void setPedidoSituacao(Pedido_Situacao pedido_situacao) {
		this.pedido_situacao = pedido_situacao.getCode();
	}

	public Usuario getUsuario() {
		return usuario;
	}

	public void setUsuario(Usuario usuario) {
		this.usuario = usuario;
	}

	public Set<Pedido_Item> getPedido_item() {
		return pedido_item;
	}

	public void setPedido_item(Set<Pedido_Item> pedido_item) {
		this.pedido_item = pedido_item;
	}

	public Integer getCod_mesa() {
		return cod_mesa;
	}

	public void setCod_mesa(Integer cod_mesa) {
		this.cod_mesa = cod_mesa;
	}
    
	public Double getTotal() {
		double sum = 0.0;
		for(Pedido_Item x : pedido_item) {
			sum += x.getSubTotal();
		}
	return sum;
	}

	@Override
	public int hashCode() {
		return Objects.hash(cod_pedido);
	}

	
	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null)
			return false;
		if (getClass() != obj.getClass())
			return false;
		Pedido other = (Pedido) obj;
		return Objects.equals(cod_pedido, other.cod_pedido);
	}
    

	
}
