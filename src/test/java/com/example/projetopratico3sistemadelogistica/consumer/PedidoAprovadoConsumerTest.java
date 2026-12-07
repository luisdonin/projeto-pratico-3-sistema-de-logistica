package com.example.projetopratico3sistemadelogistica.consumer;

import com.example.projetopratico3sistemadelogistica.model.PedidoAprovado;
import com.example.projetopratico3sistemadelogistica.service.LogisticaService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.DeleteMessageRequest;
import software.amazon.awssdk.services.sqs.model.Message;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class PedidoAprovadoConsumerTest {

    private SqsClient sqsClient;
    private LogisticaService logisticaService;
    private PedidoAprovadoConsumer consumer;

    @BeforeEach
    void setUp() {
        sqsClient = mock(SqsClient.class);
        logisticaService = mock(LogisticaService.class);
        consumer = new PedidoAprovadoConsumer(sqsClient, new ObjectMapper(), logisticaService,
                "pedidos-aprovados", 20, 10, false);
    }

    @Test
    void processaPedidoEDeletaMensagemAposRegistrarSaida() throws Exception {
        Message message = mensagem("""
                {"produto":"Teclado","quantidade":2,"codigo":"PED-123"}
                """);

        consumer.processar(message, "queue-url");

        var inOrder = inOrder(logisticaService, sqsClient);
        inOrder.verify(logisticaService).registrarSaida(new PedidoAprovado("Teclado", 2, "PED-123"));
        inOrder.verify(sqsClient).deleteMessage(any(DeleteMessageRequest.class));
    }

    @Test
    void naoDeletaMensagemComJsonInvalido() {
        Message message = mensagem("{json-invalido");

        consumer.processar(message, "queue-url");

        verifyNoInteractions(logisticaService);
        verify(sqsClient, never()).deleteMessage(any(DeleteMessageRequest.class));
    }

    @Test
    void naoDeletaMensagemQuandoRegistroFalha() {
        Message message = mensagem("""
                {"produto":"Teclado","quantidade":2,"codigo":"PED-123"}
                """);
        doThrow(new IllegalStateException("falha no registro"))
                .when(logisticaService).registrarSaida(any(PedidoAprovado.class));

        consumer.processar(message, "queue-url");

        verify(sqsClient, never()).deleteMessage(any(DeleteMessageRequest.class));
    }

    private Message mensagem(String body) {
        return Message.builder()
                .body(body)
                .messageId("message-1")
                .receiptHandle("receipt-1")
                .build();
    }
}