package sihyeong.johbab;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("dev")
@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=none")
class DataSourceConfigurationTest {
    @Value("${spring.datasource.password}")
    private String password;

    @Test
    void loadsPasswordFromImportedPropertiesUnderDevProfile() {
        assertEquals("test-password", password);
    }
}
