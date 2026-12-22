package sihyeong.johbab;

import static org.junit.jupiter.api.Assertions.*;

import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import sihyeong.johbab.area.domain.entity.Area;
import sihyeong.johbab.appointment.domain.entity.Appointment;
import sihyeong.johbab.recruitment.domain.entity.Recruitment;
import sihyeong.johbab.member.domain.entity.Member;
import sihyeong.johbab.member.domain.entity.MemberArea;

@SpringBootTest(properties = {
        "spring.config.import=optional:classpath:config/database-dev.properties",
        "spring.datasource.url=jdbc:h2:mem:jpa_mapping;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.jdbc.time_zone=UTC"
})
@Transactional
class JpaMappingTest {
    @Autowired EntityManager entityManager;

    @Test
    void persistsAndLoadsRelationshipsAndAuditFields() {
        Area area = Area.builder().createdById("system:area-import")
                .externalAreaCode("1111000000").name("동네").build();
        Member member = Member.builder().createdById("member:1").nickname("별명").build();
        entityManager.persist(area);
        entityManager.persist(member);
        MemberArea membership = MemberArea.builder().createdById("member:1")
                .member(member).area(area).primaryArea(true)
                .areaVerifiedAt(LocalDateTime.of(2026, 12, 13, 0, 0)).build();
        entityManager.persist(membership);
        entityManager.flush();
        Long id = membership.getId();
        entityManager.clear();

        MemberArea loaded = entityManager.find(MemberArea.class, id);
        assertEquals("동네", loaded.getArea().getName());
        assertEquals("별명", loaded.getMember().getNickname());
        assertEquals("member:1", loaded.getCreatedById());
        assertEquals(loaded.getCreatedById(), loaded.getUpdatedById());
        assertEquals(loaded.getCreatedAt(), loaded.getUpdatedAt());
    }


    @Test
    void appointmentCanReferenceOnlyRecruitment() {
        Area area = Area.builder().createdById("system:import")
                .externalAreaCode("1111000002").name("동네").build();
        Member member = Member.builder().createdById("member:1").nickname("별명").build();
        entityManager.persist(area);
        entityManager.persist(member);
        Recruitment recruitment = Recruitment.builder().createdById("member:1")
                .author(member).area(area).title("점심").participantCapacity(2)
                .status(Recruitment.Status.OPEN).build();
        entityManager.persist(recruitment);
        Appointment appointment = Appointment.builder().createdById("member:1")
                .recruitment(recruitment).mealStart(LocalDateTime.of(2026, 12, 13, 12, 0))
                .mealEnd(LocalDateTime.of(2026, 12, 13, 13, 0)).food("한식")
                .status(Appointment.Status.CONFIRMED).build();
        entityManager.persist(appointment);
        entityManager.flush();
        entityManager.clear();
        Appointment loaded = entityManager.find(Appointment.class, appointment.getId());
        assertNotNull(loaded.getRecruitment());
        assertNull(loaded.getOffer());
    }

    @Test
    void createsAllPhysicalTablesWithUppercaseNames() {
        var names = entityManager.createNativeQuery("SELECT TABLE_NAME FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA = 'PUBLIC'").getResultList();
        assertEquals(java.util.Set.of("TB_MBR_MEMBER", "TB_GEO_AREA", "TB_MBR_AREA",
                "TB_RCT_RECRUITMENT", "TB_RCT_REVISION", "TB_RCT_APPLICATION",
                "TB_MCH_OFFER", "TB_APM_APPOINTMENT", "TB_APM_MEMBER",
                "TB_RCT_CHANGE_PROPOSAL", "TB_RCT_CHANGE_RESPONSE", "TB_CHT_MESSAGE", "TB_CM_STORED_FILE", "TB_SEC_IDENTITY", "TB_API_IDEMPOTENCY", "TB_API_IDEMPOTENCY_AUDIT", "TB_SEC_AUDIT_DELIVERY", "TB_SEC_AUDIT_ALERT", "TB_SAF_BLOCK", "TB_SAF_RESTRICTION", "TB_SAF_RECOVERY_ALERT", "TB_NTF_INBOX", "TB_APM_OFFER_CHANGE"),
                new java.util.HashSet<>(names));
    }

    @Test
    void createsSeparateNamedBusinessChecks() {
        @SuppressWarnings("unchecked")
        java.util.List<String> names = entityManager.createNativeQuery(
                "SELECT CONSTRAINT_NAME FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS "
                        + "WHERE CONSTRAINT_SCHEMA = 'PUBLIC' AND CONSTRAINT_TYPE = 'CHECK'")
                .getResultList();
        java.util.Set<String> normalized = names.stream()
                .map(name -> name.toLowerCase(java.util.Locale.ROOT))
                .collect(java.util.stream.Collectors.toSet());
        assertTrue(normalized.containsAll(java.util.Set.of(
                "ck_appointment_meal_time", "ck_appointment_source", "ck_appointment_member_time",
                "ck_offer_distinct_members", "ck_offer_meal_time", "ck_recruitment_capacity",
                "ck_revision_number", "ck_revision_meal_time", "ck_proposal_meal_time")));
    }

    @Test
    void createsCommentsForEveryTableAndColumn() {
        Number missingTables = (Number) entityManager.createNativeQuery(
                "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES "
                        + "WHERE TABLE_SCHEMA = 'PUBLIC' AND (REMARKS IS NULL OR TRIM(REMARKS) = '')")
                .getSingleResult();
        Number missingColumns = (Number) entityManager.createNativeQuery(
                "SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS "
                        + "WHERE TABLE_SCHEMA = 'PUBLIC' AND (REMARKS IS NULL OR TRIM(REMARKS) = '')")
                .getSingleResult();
        assertEquals(0L, missingTables.longValue());
        assertEquals(0L, missingColumns.longValue());
        String comment = (String) entityManager.createNativeQuery(
                "SELECT REMARKS FROM INFORMATION_SCHEMA.COLUMNS "
                        + "WHERE TABLE_SCHEMA = 'PUBLIC' AND TABLE_NAME = 'TB_MBR_MEMBER' "
                        + "AND COLUMN_NAME = 'CREATED_BY_ID'").getSingleResult();
        assertEquals("생성 행위자 식별자", comment);
    }

    @Test
    void mapsAllDesignedEntities() {
        assertEquals(23, entityManager.getMetamodel().getEntities().size());
    }

    @Test
    void storedFileConstraintsRejectInvalidSizeAndDuplicateStorageKey() {
        var session = entityManager.unwrap(org.hibernate.Session.class);
        session.doWork(connection -> {
            String sql = "INSERT INTO \"TB_CM_STORED_FILE\" "
                    + "(\"ORIGINAL_NM\", \"STORAGE_KEY_ID\", \"STORAGE_TYPE_CD\", "
                    + "\"CONTENT_TYPE_VAL\", \"EXTENSION_VAL\", \"FILE_SIZE_VAL\", \"PURPOSE_CN\", \"STATUS_CD\", "
                    + "\"CREATED_BY_ID\", \"CREATED_AT_DTM\", \"UPDATED_BY_ID\", \"UPDATED_AT_DTM\") "
                    + "VALUES ('sample.jpg', ?, ?, 'image/jpeg', 'jpg', ?, 'PROFILE', 'ACTIVE', "
                    + "'system:test', CURRENT_TIMESTAMP, 'system:test', CURRENT_TIMESTAMP)";
            try (var statement = connection.prepareStatement(sql)) {
                statement.setString(1, "key-1");
                statement.setString(2, "LOCAL");
                statement.setLong(3, 10);
                assertEquals(1, statement.executeUpdate());
                statement.setString(1, "key-2");
                statement.setLong(3, 0);
                var sizeError = assertThrows(java.sql.SQLException.class, statement::executeUpdate);
                assertTrue(sizeError.getMessage().toLowerCase(java.util.Locale.ROOT).contains("ck_tb_cm_stored_file_file_size"));
                statement.setString(1, "key-1");
                statement.setLong(3, 10);
                assertThrows(java.sql.SQLException.class, statement::executeUpdate);
                statement.setString(2, "S3");
                assertEquals(1, statement.executeUpdate());
            }
        });

    }

    @Test
    void refusesToPersistWithoutAnActor() {
        Area area = Area.builder().externalAreaCode("1111000001").name("동네").build();
        assertThrows(IllegalArgumentException.class, () -> entityManager.persist(area));
    }
}
