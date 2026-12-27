package sihyeong.johbab.appointment;

import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;

@EnabledIfEnvironmentVariable(named="HONBAB_TEST_MYSQL_MIGRATION_URL",matches=".+")
@SpringBootTest(properties={"spring.datasource.url=${HONBAB_TEST_MYSQL_MIGRATION_URL}","spring.datasource.username=root","spring.datasource.password=","spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver","spring.jpa.hibernate.ddl-auto=validate","spring.jpa.properties.hibernate.jdbc.time_zone=UTC"})
class OfferAppointmentChangeMigrationTest extends OfferAppointmentChangeServiceTest {}
