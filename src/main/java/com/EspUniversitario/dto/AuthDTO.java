package com.EspUniversitario.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public class AuthDTO {
    private String descEmail;
    private String descSenha;

    public AuthDTO() {}

    @JsonProperty("desc_email")
    public String getDescEmail() { return descEmail; }

    @JsonProperty("desc_email")
    public void setDesc_email(String descEmail) { this.descEmail = descEmail; }

    @JsonProperty("desc_senha")
    public String getDescSenha() { return descSenha; }

    @JsonProperty("desc_senha")
    public void descSenha(String descSenha) { this.descSenha = descSenha; }
}