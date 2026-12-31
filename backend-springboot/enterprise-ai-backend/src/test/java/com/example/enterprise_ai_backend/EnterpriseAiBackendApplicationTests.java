package com.example.enterprise_ai_backend;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@TestPropertySource(properties = {
	"app.seed.enabled=false"
})
class EnterpriseAiBackendApplicationTests {

	@Test
	void contextLoads() {
	}

}
