package com.EspUniversitario.dto;

public class ProdutoDTO {
    private String desc_produto;
    private Double vl_valor;

    public ProdutoDTO() {}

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
}