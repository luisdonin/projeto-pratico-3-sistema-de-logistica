package com.example.projetopratico3sistemadelogistica.consumer;

import java.util.concurrent.atomic.AtomicBoolean;

import com.example.projetopratico3sistemadelogistica.model.PedidoAprovado;
import com.example.projetopratico3sistemadelogistica.service.LogisticaService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.DeleteMessageRequest;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.ReceiveMessageRequest;

@Component
public class PedidoAprovadoConsumer implements SmartLifecycle {

    private static final Logger logger = LoggerFactory.getLogger(PedidoAprovadoConsumer.class);
    private static final long RETRY_DELAY_MILLIS = 1_000;

    private final SqsClient sqsClient;
    private final ObjectMapper objectMapper;
    private final LogisticaService logisticaService;
    private final String queueName;
    private final int waitTimeSeconds;
    private final int maxNumberOfMessages;
    private final boolean enabled;
    private final AtomicBoolean running = new AtomicBoolean();
    private volatile Thread consumerThread;

    public PedidoAprovadoConsumer(SqsClient sqsClient,
                                  ObjectMapper objectMapper,
                                  LogisticaService logisticaService,
                                  @Value("${aws.sqs.queue-name}") String queueName,
                                  @Value("${aws.sqs.wait-time-seconds:20}") int waitTimeSeconds,
                                  @Value("${aws.sqs.max-number-of-messages:10}") int maxNumberOfMessages,
                                  @Value("${aws.sqs.enabled:true}") boolean enabled) {
        this.sqsClient = sqsClient;
        this.objectMapper = objectMapper;
        this.logisticaService = logisticaService;
        this.queueName = queueName;
        this.waitTimeSeconds = waitTimeSeconds;
        this.maxNumberOfMessages = maxNumberOfMessages;
        this.enabled = enabled;
    }

    @Override
    public void start() {
        if (enabled && running.compareAndSet(false, true)) {
            consumerThread = new Thread(this::consumir, "sqs-pedidos-aprovados");
            consumerThread.start();
        }
    }

    private void consumir() {
        String queueUrl = null;
        while (running.get()) {
            try {
                if (queueUrl == null) {
                    queueUrl = sqsClient.getQueueUrl(request -> request.queueName(queueName)).queueUrl();
                }

                String resolvedQueueUrl = queueUrl;
                ReceiveMessageRequest request = ReceiveMessageRequest.builder()
                        .queueUrl(resolvedQueueUrl)
                        .waitTimeSeconds(waitTimeSeconds)
                        .maxNumberOfMessages(maxNumberOfMessages)
                        .build();

                for (Message message : sqsClient.receiveMessage(request).messages()) {
                    if (!running.get()) {
                        break;
                    }
                    processar(message, resolvedQueueUrl);
                }
            } catch (RuntimeException exception) {
                logger.error("Falha ao consumir a fila SQS '{}'; nova tentativa em {} ms",
                        queueName, RETRY_DELAY_MILLIS, exception);
                queueUrl = null;
                aguardarNovaTentativa();
            }
        }
    }

    void processar(Message message, String queueUrl) {
        try {
            PedidoAprovado pedido = objectMapper.readValue(message.body(), PedidoAprovado.class);
            logisticaService.registrarSaida(pedido);
            sqsClient.deleteMessage(DeleteMessageRequest.builder()
                    .queueUrl(queueUrl)
                    .receiptHandle(message.receiptHandle())
                    .build());
        } catch (Exception exception) {
            logger.error("Falha ao processar mensagem '{}' da fila '{}'; mensagem não será removida",
                    message.messageId(), queueName, exception);
        }
    }

    private void aguardarNovaTentativa() {
        try {
            Thread.sleep(RETRY_DELAY_MILLIS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            running.set(false);
        }
    }

    @Override
    public void stop() {
        running.set(false);
        Thread thread = consumerThread;
        if (thread != null) {
            thread.interrupt();
            try {
                thread.join(25_000);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
            consumerThread = null;
        }
    }

    @Override
    public void stop(Runnable callback) {
        stop();
        callback.run();
    }

    @Override
    public boolean isRunning() {
        return running.get();
    }

    @Override
    public boolean isAutoStartup() {
        return true;
    }
}