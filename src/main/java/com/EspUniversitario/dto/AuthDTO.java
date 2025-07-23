package com.EspUniversitario.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public class AuthDTO {
    private String descEmail;
    private String descSenha;

    public AuthDTO() {}

    public String getDescEmail() { return descEmail; }

    public void setDesc_email(String descEmail) { this.descEmail = descEmail; }

    public String getDescSenha() { return descSenha; }

    public void descSenha(String descSenha) { this.descSenha = descSenha; }
}