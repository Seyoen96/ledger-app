package com.ledger.ledger_backend

import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import

@Import(TestcontainersConfiguration::class)
@SpringBootTest
class LedgerBackendApplicationTests {

    @Test
    fun contextLoads() {
    }
}