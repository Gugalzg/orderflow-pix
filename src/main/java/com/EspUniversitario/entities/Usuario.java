package com.EspUniversitario.entities;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.fasterxml.jackson.annotation.JsonIgnore;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

@Entity
@Table(name = "TB_USUARIO")
public class Usuario implements Serializable {

	private static final long serialVersionUID = 1L;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long cod_usuario;
	private String nome;
	private String descEmail;
	private String descFone;
	private String descSenha;
	
	@JsonIgnore
	@OneToMany(mappedBy = "usuario")
	private List<Pedido> pedidos = new ArrayList<>();
	
	public Usuario() {
		
	}

	public Usuario(Long cod_usuario, String nome, String descEmail, String descFone, String descSenha) {
		super();
		this.cod_usuario = cod_usuario;
		this.nome = nome;
		this.descEmail = descEmail;
		this.descFone = descFone;
		this.descSenha = descSenha;
	}

	public Long getCod_usuario() {
		return cod_usuario;
	}

	public void setCod_usuario(Long cod_usuario) {
		this.cod_usuario = cod_usuario;
	}

	public String getNome() {
		return nome;
	}

	public void setNome(String nome) {
		this.nome = nome;
	}

    public String getDescEmail() {
		return descEmail;
	}

	public void setDescEmail(String descEmail) {
		this.descEmail = descEmail;
	}

	public String getDesc_fone() {
		return descFone;
	}

	public void setDesc_fone(String descFone) {
		this.descFone = descFone;
	}

    public String getDescSenha() {
		return descSenha;
	}

	public void setDescSenha(String descSenha) {
		this.descSenha = descSenha;
	}

	public List<Pedido> getPedidos() {
		return pedidos;
	}

	@Override
	public int hashCode() {
		return Objects.hash(cod_usuario);
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null)
			return false;
		if (getClass() != obj.getClass())
			return false;
		Usuario other = (Usuario) obj;
		return Objects.equals(cod_usuario, other.cod_usuario);
	}
	
}
