package com.example.projetopratico3sistemadelogistica.service;

import com.example.projetopratico3sistemadelogistica.model.PedidoAprovado;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class LogisticaService {

    private static final Logger logger = LoggerFactory.getLogger(LogisticaService.class);

    public void registrarSaida(PedidoAprovado pedido) {
        logger.info("Saída confirmada - produto={}, quantidade={}, código={}",
                pedido.produto(), pedido.quantidade(), pedido.codigo());
    }
}