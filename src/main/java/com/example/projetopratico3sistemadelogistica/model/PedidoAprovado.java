package com.example.projetopratico3sistemadelogistica.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PedidoAprovado(String produto, int quantidade, String codigo) {

    public PedidoAprovado {
        if (produto == null || produto.isBlank()) {
            throw new IllegalArgumentException("O produto é obrigatório");
        }
        if (quantidade <= 0) {
            throw new IllegalArgumentException("A quantidade deve ser maior que zero");
        }
        if (codigo == null || codigo.isBlank()) {
            throw new IllegalArgumentException("O código é obrigatório");
        }
    }
}