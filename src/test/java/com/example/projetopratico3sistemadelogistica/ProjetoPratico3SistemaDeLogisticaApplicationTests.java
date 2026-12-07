package com.example.projetopratico3sistemadelogistica;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "aws.sqs.enabled=false")
class ProjetoPratico3SistemaDeLogisticaApplicationTests {

    @Test
    void contextLoads() {
    }

}
