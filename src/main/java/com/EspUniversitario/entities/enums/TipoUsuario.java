package com.EspUniversitario.entities.enums;

public enum TipoUsuario {
    CHURRASQUEIRO(1, "Churrasqueiro"),
    GARCOM(2, "Garçom");

    private Integer codigo;
    private String descricao;

    private TipoUsuario(Integer codigo, String descricao) {
        this.codigo = codigo;
        this.descricao = descricao;
    }

    public Integer getCodigo() { return codigo; }
    public String getDescricao() { return descricao; }

    public static TipoUsuario valueOf(Integer codigo) {
        for (TipoUsuario value : TipoUsuario.values()) {
            if (value.getCodigo().equals(codigo)) {
                return value;
            }
        }
        throw new IllegalArgumentException("Código de tipo de usuário inválido");
    }
}