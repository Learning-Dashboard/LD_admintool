package com.upc.ld_admintool;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {"LD_API_KEY=test-ld-api-key", "DB_PASSWORD=test-db-password"})
class LdAdmintoolApplicationTests {

	@Test
	void contextLoads() {
	}

}
