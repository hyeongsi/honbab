
/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `TB_API_IDEMPOTENCY` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '식별자',
  `member_id` bigint NOT NULL COMMENT '회원 식별자',
  `operation` varchar(48) NOT NULL COMMENT '작업 종류',
  `key_hash` varchar(64) NOT NULL COMMENT '키 해시',
  `request_hash` varchar(64) NOT NULL COMMENT '요청 해시',
  `result_value` varchar(512) NOT NULL COMMENT '처리 결과',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_idem_actor_operation_key` (`member_id`,`operation`,`key_hash`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='멱등 요청 결과';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `TB_APM_APPOINTMENT` (
  `APPOINTMENT_ID` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '약속 식별자',
  `CREATED_AT_DTM` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성 일시',
  `MEAL_END_DTM` datetime(6) NOT NULL COMMENT '식사 종료 일시',
  `MEAL_START_DTM` datetime(6) NOT NULL COMMENT '식사 시작 일시',
  `OFFER_ID` bigint unsigned DEFAULT NULL COMMENT '식사 제안 식별자',
  `RECRUITMENT_ID` bigint unsigned DEFAULT NULL COMMENT '모집 식별자',
  `UPDATED_AT_DTM` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '최종 수정 일시',
  `APPOINTMENT_STATUS_CD` varchar(20) NOT NULL COMMENT '약속 상태 코드',
  `CREATED_BY_ID` varchar(100) NOT NULL COMMENT '생성 행위자 식별자',
  `UPDATED_BY_ID` varchar(100) NOT NULL COMMENT '최종 수정 행위자 식별자',
  `FOOD_NM` varchar(200) NOT NULL COMMENT '식사 음식명',
  PRIMARY KEY (`APPOINTMENT_ID`),
  UNIQUE KEY `UKksv4dmgxowf1gmtbx5rudktky` (`OFFER_ID`),
  UNIQUE KEY `UK3k316bm2ik4o49esfxiduwmrr` (`RECRUITMENT_ID`),
  CONSTRAINT `FK7nm4e451vsqdjsjd34wwwumg2` FOREIGN KEY (`RECRUITMENT_ID`) REFERENCES `TB_RCT_RECRUITMENT` (`RECRUITMENT_ID`),
  CONSTRAINT `FKh12g18nj72k1kpr66a9or25cj` FOREIGN KEY (`OFFER_ID`) REFERENCES `TB_MCH_OFFER` (`OFFER_ID`),
  CONSTRAINT `ck_appointment_meal_time` CHECK ((`MEAL_END_DTM` > `MEAL_START_DTM`)),
  CONSTRAINT `ck_appointment_source` CHECK ((((`RECRUITMENT_ID` is null) and (`OFFER_ID` is not null)) or ((`RECRUITMENT_ID` is not null) and (`OFFER_ID` is null)))),
  CONSTRAINT `TB_APM_APPOINTMENT_chk_1` CHECK ((`APPOINTMENT_STATUS_CD` in (_utf8mb4'CONFIRMED',_utf8mb4'CANCELLED')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='식사 약속';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `TB_APM_MEMBER` (
  `APPOINTMENT_ID` bigint unsigned NOT NULL COMMENT '약속 식별자',
  `APPOINTMENT_MEMBER_ID` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '약속 참여 이력 식별자',
  `CREATED_AT_DTM` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성 일시',
  `JOINED_AT_DTM` datetime(6) NOT NULL COMMENT '약속 참여 확정 일시',
  `LEFT_AT_DTM` datetime(6) DEFAULT NULL COMMENT '약속 참여 취소 일시',
  `MEMBER_ID` bigint unsigned NOT NULL COMMENT '회원 식별자',
  `REPORT_BASIS_MEAL_START_DTM` datetime(6) DEFAULT NULL COMMENT '참여 취소 당시 신고 기준 식사 시작 일시',
  `UPDATED_AT_DTM` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '최종 수정 일시',
  `CREATED_BY_ID` varchar(100) NOT NULL COMMENT '생성 행위자 식별자',
  `UPDATED_BY_ID` varchar(100) NOT NULL COMMENT '최종 수정 행위자 식별자',
  PRIMARY KEY (`APPOINTMENT_MEMBER_ID`),
  KEY `ix_apm_member_1` (`APPOINTMENT_ID`,`LEFT_AT_DTM`),
  KEY `ix_apm_member_2` (`MEMBER_ID`,`LEFT_AT_DTM`,`APPOINTMENT_ID`),
  CONSTRAINT `FKbcffhenyxeqphcxe4i0txexgs` FOREIGN KEY (`MEMBER_ID`) REFERENCES `TB_MBR_MEMBER` (`MEMBER_ID`),
  CONSTRAINT `FKq1evo0efmta0f1qpmygcmffcr` FOREIGN KEY (`APPOINTMENT_ID`) REFERENCES `TB_APM_APPOINTMENT` (`APPOINTMENT_ID`),
  CONSTRAINT `ck_appointment_member_time` CHECK (((`LEFT_AT_DTM` is null) or (`LEFT_AT_DTM` >= `JOINED_AT_DTM`)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='약속 참여 이력';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `TB_CHT_MESSAGE` (
  `APPOINTMENT_ID` bigint unsigned NOT NULL COMMENT '약속 식별자',
  `CREATED_AT_DTM` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성 일시',
  `MESSAGE_ID` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '채팅 메시지 식별자',
  `SENDER_MEMBER_ID` bigint unsigned NOT NULL COMMENT '발신자 회원 식별자',
  `UPDATED_AT_DTM` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '최종 수정 일시',
  `CREATED_BY_ID` varchar(100) NOT NULL COMMENT '생성 행위자 식별자',
  `UPDATED_BY_ID` varchar(100) NOT NULL COMMENT '최종 수정 행위자 식별자',
  `MESSAGE_CN` text NOT NULL COMMENT '채팅 메시지 내용',
  PRIMARY KEY (`MESSAGE_ID`),
  KEY `ix_cht_message_1` (`APPOINTMENT_ID`,`CREATED_AT_DTM`,`MESSAGE_ID`),
  KEY `ix_cht_message_2` (`SENDER_MEMBER_ID`),
  CONSTRAINT `FK7qo85l9lgrek5jeq0rlc5l6o9` FOREIGN KEY (`SENDER_MEMBER_ID`) REFERENCES `TB_MBR_MEMBER` (`MEMBER_ID`),
  CONSTRAINT `FKolavpudvurcx3qwfkpou5pr7p` FOREIGN KEY (`APPOINTMENT_ID`) REFERENCES `TB_APM_APPOINTMENT` (`APPOINTMENT_ID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='약속 채팅 메시지';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `TB_CM_STORED_FILE` (
  `CREATED_AT_DTM` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성 일시',
  `FILE_ID` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '파일 식별자',
  `FILE_SIZE_VAL` bigint unsigned NOT NULL COMMENT '파일 크기(Byte)',
  `UPDATED_AT_DTM` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '최종 수정 일시',
  `EXTENSION_VAL` varchar(20) NOT NULL COMMENT '파일 확장자',
  `STATUS_CD` varchar(20) NOT NULL COMMENT '파일 관리 상태',
  `STORAGE_TYPE_CD` varchar(20) NOT NULL COMMENT '저장소 타입 (Local, S3 등)',
  `PURPOSE_CN` varchar(30) NOT NULL COMMENT '파일 사용 목적',
  `CONTENT_TYPE_VAL` varchar(100) NOT NULL COMMENT '서버에서 확인한 MIME Type',
  `CREATED_BY_ID` varchar(100) NOT NULL COMMENT '생성 행위자 식별자',
  `UPDATED_BY_ID` varchar(100) NOT NULL COMMENT '최종 수정 행위자 식별자',
  `ORIGINAL_NM` varchar(255) NOT NULL COMMENT '사용자 원본 파일명',
  `STORAGE_KEY_ID` varchar(255) NOT NULL COMMENT '실제 저장소 식별 키',
  PRIMARY KEY (`FILE_ID`),
  UNIQUE KEY `uk_stored_file_storage_1` (`STORAGE_TYPE_CD`,`STORAGE_KEY_ID`),
  CONSTRAINT `ck_tb_cm_stored_file_file_size` CHECK ((`FILE_SIZE_VAL` > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='저장 파일 메타데이터';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `TB_GEO_AREA` (
  `AREA_ID` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '행정 지역 식별자',
  `CREATED_AT_DTM` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성 일시',
  `UPDATED_AT_DTM` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '최종 수정 일시',
  `EXTERNAL_AREA_CD` varchar(32) NOT NULL COMMENT '외부 행정구역 코드',
  `AREA_NM` varchar(100) NOT NULL COMMENT '행정 지역명',
  `CREATED_BY_ID` varchar(100) NOT NULL COMMENT '생성 행위자 식별자',
  `UPDATED_BY_ID` varchar(100) NOT NULL COMMENT '최종 수정 행위자 식별자',
  PRIMARY KEY (`AREA_ID`),
  UNIQUE KEY `uk_geo_area_1` (`EXTERNAL_AREA_CD`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='행정 지역';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `TB_MBR_AREA` (
  `PRIMARY_AREA_YN` bit(1) NOT NULL DEFAULT b'0' COMMENT '주 활동 지역 여부',
  `AREA_ID` bigint unsigned NOT NULL COMMENT '행정 지역 식별자',
  `AREA_VERIFIED_AT_DTM` datetime(6) DEFAULT NULL COMMENT '지역 마지막 확인 성공 일시',
  `CREATED_AT_DTM` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성 일시',
  `MEMBER_AREA_ID` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '회원 등록 지역 식별자',
  `MEMBER_ID` bigint unsigned NOT NULL COMMENT '회원 식별자',
  `UPDATED_AT_DTM` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '최종 수정 일시',
  `CREATED_BY_ID` varchar(100) NOT NULL COMMENT '생성 행위자 식별자',
  `UPDATED_BY_ID` varchar(100) NOT NULL COMMENT '최종 수정 행위자 식별자',
  PRIMARY KEY (`MEMBER_AREA_ID`),
  UNIQUE KEY `uk_mbr_area_1` (`MEMBER_ID`,`AREA_ID`),
  KEY `ix_mbr_area_1` (`AREA_ID`),
  CONSTRAINT `FKbm2a5tyhd25uek64r86y6i9t2` FOREIGN KEY (`AREA_ID`) REFERENCES `TB_GEO_AREA` (`AREA_ID`),
  CONSTRAINT `FKoxh1coh28l92mib30mk2wbbu5` FOREIGN KEY (`MEMBER_ID`) REFERENCES `TB_MBR_MEMBER` (`MEMBER_ID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='회원 등록 지역';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `TB_MBR_MEMBER` (
  `DISCOVERY_ENABLED_YN` bit(1) NOT NULL DEFAULT b'0' COMMENT '사람 찾기 노출 여부',
  `CREATED_AT_DTM` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성 일시',
  `MEMBER_ID` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '회원 식별자',
  `UPDATED_AT_DTM` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '최종 수정 일시',
  `NICKNAME_NM` varchar(50) NOT NULL COMMENT '회원 닉네임',
  `CREATED_BY_ID` varchar(100) NOT NULL COMMENT '생성 행위자 식별자',
  `UPDATED_BY_ID` varchar(100) NOT NULL COMMENT '최종 수정 행위자 식별자',
  `PROFILE_PHOTO_REFERENCE_VAL` varchar(512) DEFAULT NULL COMMENT '프로필 사진 참조',
  `INTRODUCTION_CN` varchar(1000) DEFAULT NULL COMMENT '회원 소개',
  PRIMARY KEY (`MEMBER_ID`),
  KEY `ix_mbr_member_1` (`DISCOVERY_ENABLED_YN`,`MEMBER_ID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='회원 프로필';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `TB_MCH_OFFER` (
  `AREA_ID` bigint unsigned NOT NULL COMMENT '행정 지역 식별자',
  `CREATED_AT_DTM` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성 일시',
  `ENDED_BY_MEMBER_ID` bigint unsigned DEFAULT NULL COMMENT '종료 조치 회원 식별자',
  `MEAL_END_DTM` datetime(6) NOT NULL COMMENT '식사 종료 일시',
  `MEAL_START_DTM` datetime(6) NOT NULL COMMENT '식사 시작 일시',
  `OFFER_ID` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '식사 제안 식별자',
  `PROCESSED_AT_DTM` datetime(6) DEFAULT NULL COMMENT '응답 또는 처리 일시',
  `RECIPIENT_MEMBER_ID` bigint unsigned NOT NULL COMMENT '수신자 회원 식별자',
  `SENDER_MEMBER_ID` bigint unsigned NOT NULL COMMENT '발신자 회원 식별자',
  `UPDATED_AT_DTM` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '최종 수정 일시',
  `OFFER_STATUS_CD` varchar(20) NOT NULL COMMENT '식사 제안 상태 코드',
  `CREATED_BY_ID` varchar(100) NOT NULL COMMENT '생성 행위자 식별자',
  `UPDATED_BY_ID` varchar(100) NOT NULL COMMENT '최종 수정 행위자 식별자',
  `FOOD_NM` varchar(200) NOT NULL COMMENT '식사 음식명',
  `MEETING_PLACE_CN` varchar(500) NOT NULL COMMENT '만남 장소',
  PRIMARY KEY (`OFFER_ID`),
  KEY `ix_mch_offer_1` (`SENDER_MEMBER_ID`,`RECIPIENT_MEMBER_ID`,`OFFER_STATUS_CD`),
  KEY `ix_mch_offer_2` (`RECIPIENT_MEMBER_ID`,`OFFER_STATUS_CD`,`CREATED_AT_DTM`),
  KEY `ix_mch_offer_3` (`AREA_ID`),
  KEY `ix_mch_offer_4` (`OFFER_STATUS_CD`,`MEAL_START_DTM`),
  CONSTRAINT `FK79y3cvb797aygp95qf5e0yr07` FOREIGN KEY (`SENDER_MEMBER_ID`) REFERENCES `TB_MBR_MEMBER` (`MEMBER_ID`),
  CONSTRAINT `FKcbqt1lvmsf4fe8oa4r5grwlaj` FOREIGN KEY (`AREA_ID`) REFERENCES `TB_GEO_AREA` (`AREA_ID`),
  CONSTRAINT `FKspgbe4uki8sleuvdu3wghn5x9` FOREIGN KEY (`RECIPIENT_MEMBER_ID`) REFERENCES `TB_MBR_MEMBER` (`MEMBER_ID`),
  CONSTRAINT `ck_offer_distinct_members` CHECK ((`SENDER_MEMBER_ID` <> `RECIPIENT_MEMBER_ID`)),
  CONSTRAINT `ck_offer_meal_time` CHECK ((`MEAL_END_DTM` > `MEAL_START_DTM`)),
  CONSTRAINT `TB_MCH_OFFER_chk_1` CHECK ((`OFFER_STATUS_CD` in (_utf8mb4'PENDING',_utf8mb4'ACCEPTED',_utf8mb4'REJECTED',_utf8mb4'CANCELLED',_utf8mb4'EXPIRED',_utf8mb4'ENDED_BLOCK',_utf8mb4'ENDED_RESTRICTION')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='개인 간 식사 제안';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `TB_RCT_APPLICATION` (
  `APPLICANT_MEMBER_ID` bigint unsigned NOT NULL COMMENT '신청자 회원 식별자',
  `APPLICATION_ID` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '모집 신청 식별자',
  `CONFIRMED_REVISION_ID` bigint unsigned NOT NULL COMMENT '신청자가 마지막으로 확인한 모집 조건 이력 식별자',
  `CREATED_AT_DTM` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성 일시',
  `ENDED_AT_DTM` datetime(6) DEFAULT NULL COMMENT '신청 종료 시각',
  `ENDED_BY_MEMBER_ID` bigint unsigned DEFAULT NULL COMMENT '종료 조치 회원 식별자',
  `ENDED_MEAL_END_DTM` datetime(6) DEFAULT NULL COMMENT '종료 당시 식사 종료 시각',
  `ENDED_MEAL_START_DTM` datetime(6) DEFAULT NULL COMMENT '종료 당시 식사 시작 시각',
  `INITIAL_REVISION_ID` bigint unsigned DEFAULT NULL COMMENT '신청 당시 확인한 최초 모집 조건 이력 식별자',
  `RECRUITMENT_ID` bigint unsigned NOT NULL COMMENT '모집 식별자',
  `UPDATED_AT_DTM` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '최종 수정 일시',
  `APPLICATION_STATUS_CD` varchar(24) NOT NULL COMMENT '모집 신청 상태 코드',
  `CREATED_BY_ID` varchar(100) NOT NULL COMMENT '생성 행위자 식별자',
  `UPDATED_BY_ID` varchar(100) NOT NULL COMMENT '최종 수정 행위자 식별자',
  `APPLICATION_NOTE_CN` varchar(1000) DEFAULT NULL COMMENT '신청 메모',
  PRIMARY KEY (`APPLICATION_ID`),
  KEY `ix_rct_application_1` (`RECRUITMENT_ID`,`APPLICATION_STATUS_CD`,`CREATED_AT_DTM`),
  KEY `ix_rct_application_2` (`APPLICANT_MEMBER_ID`,`APPLICATION_STATUS_CD`),
  KEY `ix_rct_application_3` (`CONFIRMED_REVISION_ID`),
  KEY `FKmqecbvsitp4mt1xobcw7qgxi1` (`INITIAL_REVISION_ID`),
  CONSTRAINT `FK3gjiw3ooqjt4wttj7ufypa55g` FOREIGN KEY (`APPLICANT_MEMBER_ID`) REFERENCES `TB_MBR_MEMBER` (`MEMBER_ID`),
  CONSTRAINT `FK5thj2crkjdn6duc42e1elihvu` FOREIGN KEY (`RECRUITMENT_ID`) REFERENCES `TB_RCT_RECRUITMENT` (`RECRUITMENT_ID`),
  CONSTRAINT `FK629eu58x4tjoqiq6ickqp2ydc` FOREIGN KEY (`CONFIRMED_REVISION_ID`) REFERENCES `TB_RCT_REVISION` (`REVISION_ID`),
  CONSTRAINT `FKmqecbvsitp4mt1xobcw7qgxi1` FOREIGN KEY (`INITIAL_REVISION_ID`) REFERENCES `TB_RCT_REVISION` (`REVISION_ID`),
  CONSTRAINT `TB_RCT_APPLICATION_chk_1` CHECK ((`APPLICATION_STATUS_CD` in (_utf8mb4'PENDING',_utf8mb4'APPROVED',_utf8mb4'REJECTED',_utf8mb4'CANCELLED',_utf8mb4'FULL',_utf8mb4'EXPIRED',_utf8mb4'ENDED_BLOCK',_utf8mb4'ENDED_RESTRICTION')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='모집 참여 신청';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `TB_RCT_CHANGE_PROPOSAL` (
  `BASE_REVISION_ID` bigint unsigned NOT NULL COMMENT '변경 제안의 기준 모집 조건 이력 식별자',
  `CREATED_AT_DTM` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성 일시',
  `MEAL_END_DTM` datetime(6) NOT NULL COMMENT '식사 종료 일시',
  `MEAL_START_DTM` datetime(6) NOT NULL COMMENT '식사 시작 일시',
  `PROPOSAL_ID` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '모집 조건 변경 제안 식별자',
  `RECRUITMENT_ID` bigint unsigned NOT NULL COMMENT '모집 식별자',
  `RESPONSE_DEADLINE_DTM` datetime(6) NOT NULL COMMENT '조건 변경 응답 마감 일시',
  `UPDATED_AT_DTM` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '최종 수정 일시',
  `PROPOSAL_STATUS_CD` varchar(20) NOT NULL COMMENT '조건 변경 제안 상태 코드',
  `CREATED_BY_ID` varchar(100) NOT NULL COMMENT '생성 행위자 식별자',
  `UPDATED_BY_ID` varchar(100) NOT NULL COMMENT '최종 수정 행위자 식별자',
  `FOOD_NM` varchar(200) NOT NULL COMMENT '식사 음식명',
  PRIMARY KEY (`PROPOSAL_ID`),
  KEY `ix_rct_change_proposal_1` (`RECRUITMENT_ID`,`PROPOSAL_STATUS_CD`),
  KEY `ix_rct_change_proposal_2` (`PROPOSAL_STATUS_CD`,`RESPONSE_DEADLINE_DTM`),
  KEY `ix_rct_change_proposal_3` (`BASE_REVISION_ID`),
  CONSTRAINT `FK19fyf2kxpbhwqmkg0ui5s8htt` FOREIGN KEY (`BASE_REVISION_ID`) REFERENCES `TB_RCT_REVISION` (`REVISION_ID`),
  CONSTRAINT `FKkpun19ndafbjv5csqdibp2fq8` FOREIGN KEY (`RECRUITMENT_ID`) REFERENCES `TB_RCT_RECRUITMENT` (`RECRUITMENT_ID`),
  CONSTRAINT `ck_proposal_meal_time` CHECK ((`MEAL_END_DTM` > `MEAL_START_DTM`)),
  CONSTRAINT `TB_RCT_CHANGE_PROPOSAL_chk_1` CHECK ((`PROPOSAL_STATUS_CD` in (_utf8mb4'PENDING',_utf8mb4'APPLIED',_utf8mb4'WITHDRAWN',_utf8mb4'ENDED')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='모집 조건 변경 제안';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `TB_RCT_CHANGE_RESPONSE` (
  `APPOINTMENT_MEMBER_ID` bigint unsigned NOT NULL COMMENT '약속 참여 이력 식별자',
  `CREATED_AT_DTM` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성 일시',
  `PROCESSED_AT_DTM` datetime(6) DEFAULT NULL COMMENT '응답 또는 처리 일시',
  `PROPOSAL_ID` bigint unsigned NOT NULL COMMENT '모집 조건 변경 제안 식별자',
  `RESPONSE_ID` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '조건 변경 응답 식별자',
  `UPDATED_AT_DTM` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '최종 수정 일시',
  `RESPONSE_STATUS_CD` varchar(20) NOT NULL COMMENT '조건 변경 응답 상태 코드',
  `CREATED_BY_ID` varchar(100) NOT NULL COMMENT '생성 행위자 식별자',
  `UPDATED_BY_ID` varchar(100) NOT NULL COMMENT '최종 수정 행위자 식별자',
  PRIMARY KEY (`RESPONSE_ID`),
  UNIQUE KEY `uk_rct_change_response_1` (`PROPOSAL_ID`,`APPOINTMENT_MEMBER_ID`),
  KEY `ix_rct_change_response_1` (`APPOINTMENT_MEMBER_ID`),
  CONSTRAINT `FK6f9l9oaor1rga5tuqpdxr706k` FOREIGN KEY (`APPOINTMENT_MEMBER_ID`) REFERENCES `TB_APM_MEMBER` (`APPOINTMENT_MEMBER_ID`),
  CONSTRAINT `FKfnlva8addpy9qx93iuejoarmq` FOREIGN KEY (`PROPOSAL_ID`) REFERENCES `TB_RCT_CHANGE_PROPOSAL` (`PROPOSAL_ID`),
  CONSTRAINT `TB_RCT_CHANGE_RESPONSE_chk_1` CHECK ((`RESPONSE_STATUS_CD` in (_utf8mb4'PENDING',_utf8mb4'AGREED',_utf8mb4'REJECTED',_utf8mb4'EXPIRED')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='모집 조건 변경 응답';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `TB_RCT_RECRUITMENT` (
  `PARTICIPANT_CAPACITY_CNT` tinyint unsigned NOT NULL COMMENT '작성자를 포함한 모집 총정원',
  `AREA_ID` bigint unsigned NOT NULL COMMENT '행정 지역 식별자',
  `AUTHOR_MEMBER_ID` bigint unsigned NOT NULL COMMENT '모집 작성자 회원 식별자',
  `CREATED_AT_DTM` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성 일시',
  `RECRUITMENT_ID` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '모집 식별자',
  `UPDATED_AT_DTM` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '최종 수정 일시',
  `RECRUITMENT_STATUS_CD` varchar(20) NOT NULL COMMENT '모집 상태 코드',
  `CREATED_BY_ID` varchar(100) NOT NULL COMMENT '생성 행위자 식별자',
  `UPDATED_BY_ID` varchar(100) NOT NULL COMMENT '최종 수정 행위자 식별자',
  `RECRUITMENT_TITLE_NM` varchar(200) NOT NULL COMMENT '모집 제목',
  `MEETING_PLACE_CN` varchar(500) DEFAULT NULL COMMENT '만남 장소',
  `CANCELLATION_REASON_CN` varchar(1000) DEFAULT NULL COMMENT '모집 전체 취소 사유',
  `RECRUITMENT_DESCRIPTION_CN` text COMMENT '모집 설명',
  PRIMARY KEY (`RECRUITMENT_ID`),
  KEY `ix_rct_recruitment_1` (`AREA_ID`,`RECRUITMENT_STATUS_CD`,`RECRUITMENT_ID`),
  KEY `ix_rct_recruitment_2` (`AUTHOR_MEMBER_ID`,`RECRUITMENT_ID`),
  CONSTRAINT `FK2bysfmsp93e47evfcwg5yn8qd` FOREIGN KEY (`AUTHOR_MEMBER_ID`) REFERENCES `TB_MBR_MEMBER` (`MEMBER_ID`),
  CONSTRAINT `FKj3t5e89irr9kvem5yb9calyaq` FOREIGN KEY (`AREA_ID`) REFERENCES `TB_GEO_AREA` (`AREA_ID`),
  CONSTRAINT `ck_recruitment_capacity` CHECK ((`PARTICIPANT_CAPACITY_CNT` between 2 and 4)),
  CONSTRAINT `TB_RCT_RECRUITMENT_chk_1` CHECK ((`RECRUITMENT_STATUS_CD` in (_utf8mb4'OPEN',_utf8mb4'CLOSED',_utf8mb4'CANCELLED')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='식사 동행 모집';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `TB_RCT_REVISION` (
  `REVISION_NO` int unsigned NOT NULL COMMENT '모집 조건 이력 순번',
  `CREATED_AT_DTM` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성 일시',
  `MEAL_END_DTM` datetime(6) NOT NULL COMMENT '식사 종료 일시',
  `MEAL_START_DTM` datetime(6) NOT NULL COMMENT '식사 시작 일시',
  `RECRUITMENT_ID` bigint unsigned NOT NULL COMMENT '모집 식별자',
  `REVISION_ID` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '모집 조건 이력 식별자',
  `UPDATED_AT_DTM` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '최종 수정 일시',
  `CREATED_BY_ID` varchar(100) NOT NULL COMMENT '생성 행위자 식별자',
  `UPDATED_BY_ID` varchar(100) NOT NULL COMMENT '최종 수정 행위자 식별자',
  `FOOD_NM` varchar(200) NOT NULL COMMENT '식사 음식명',
  PRIMARY KEY (`REVISION_ID`),
  UNIQUE KEY `uk_rct_revision_1` (`RECRUITMENT_ID`,`REVISION_NO`),
  CONSTRAINT `FKgkji8jv7l1vwau1p6db4bll3n` FOREIGN KEY (`RECRUITMENT_ID`) REFERENCES `TB_RCT_RECRUITMENT` (`RECRUITMENT_ID`),
  CONSTRAINT `ck_revision_meal_time` CHECK ((`MEAL_END_DTM` > `MEAL_START_DTM`)),
  CONSTRAINT `ck_revision_number` CHECK ((`REVISION_NO` > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='모집 식사 조건 이력';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `TB_SAF_BLOCK` (
  `active` bit(1) NOT NULL COMMENT '차단 활성 상태',
  `blocked_id` bigint unsigned NOT NULL COMMENT '차단된 회원',
  `blocker_id` bigint unsigned NOT NULL COMMENT '차단한 회원',
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '식별자',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_saf_block_pair` (`blocker_id`,`blocked_id`),
  KEY `FKimkp0anfk6q9rl9h64m8k94os` (`blocked_id`),
  CONSTRAINT `FKd6v4pudqal8y97nw3apcyagev` FOREIGN KEY (`blocker_id`) REFERENCES `TB_MBR_MEMBER` (`MEMBER_ID`),
  CONSTRAINT `FKimkp0anfk6q9rl9h64m8k94os` FOREIGN KEY (`blocked_id`) REFERENCES `TB_MBR_MEMBER` (`MEMBER_ID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='회원 차단 현재 상태';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `TB_SAF_RECOVERY_ALERT` (
  `attempt_count` int NOT NULL COMMENT '발송 시도 횟수',
  `claimed_at` datetime(6) DEFAULT NULL COMMENT '발송 작업 시작 시각',
  `created_at` datetime(6) NOT NULL COMMENT '알림 생성 일시',
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '운영 알림 식별자',
  `next_attempt_at` datetime(6) DEFAULT NULL COMMENT '다음 발송 시각',
  `restriction_id` bigint NOT NULL COMMENT '이용 제한 식별자',
  `delivery_status` enum('ACCEPTED','FAILED','RETRY','SENDING','UNKNOWN','WAITING_CONFIGURATION') NOT NULL COMMENT '전달 상태',
  `kind` enum('FINAL_FAILURE','INITIAL_FAILURE') NOT NULL COMMENT '운영 알림 종류',
  PRIMARY KEY (`id`),
  KEY `ix_saf_recovery_alert_restriction` (`restriction_id`,`id`),
  CONSTRAINT `FKgtadd695nq2g1gfdvrbm8ach8` FOREIGN KEY (`restriction_id`) REFERENCES `TB_SAF_RESTRICTION` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='이용 제한 후속 처리 실패 운영 알림';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `TB_SAF_RESTRICTION` (
  `active` bit(1) NOT NULL COMMENT '제한 활성 상태',
  `cancellation_failures` int NOT NULL DEFAULT '0' COMMENT '약속 취소 실패 횟수',
  `effects_pending` bit(1) NOT NULL DEFAULT b'0' COMMENT '후속 조치 미완료 여부',
  `cancellation_next_at` datetime(6) DEFAULT NULL COMMENT '약속 취소 다음 시도 시각',
  `expires_at` datetime(6) DEFAULT NULL COMMENT '제한 만료 시각',
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '식별자',
  `member_id` bigint unsigned NOT NULL COMMENT '제한 대상 회원',
  `operator_member_id` bigint unsigned DEFAULT NULL COMMENT '제한 조치 운영자',
  `released_at` datetime(6) DEFAULT NULL COMMENT '제한 해제 시각',
  `released_by_member_id` bigint unsigned DEFAULT NULL COMMENT '해제 조치 운영자',
  `starts_at` datetime(6) DEFAULT NULL COMMENT '제한 시작 시각',
  `cancellation_status` enum('APPEAL_REVIEW','COMPLETE','PENDING','REVIEW') DEFAULT NULL COMMENT '약속 취소 처리 상태',
  PRIMARY KEY (`id`),
  KEY `FKp3ea7p3pgmpovxcqj4fmiudsb` (`member_id`),
  CONSTRAINT `FKp3ea7p3pgmpovxcqj4fmiudsb` FOREIGN KEY (`member_id`) REFERENCES `TB_MBR_MEMBER` (`MEMBER_ID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='회원 이용 제한';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `TB_SEC_IDENTITY` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '식별자',
  `member_id` bigint unsigned NOT NULL COMMENT '회원',
  `issuer` varchar(384) NOT NULL COMMENT '발급자',
  `subject` varchar(255) NOT NULL COMMENT '주체',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_identity_issuer_subject` (`issuer`,`subject`),
  KEY `FK764eyldj4ql6irohos8q91k56` (`member_id`),
  CONSTRAINT `FK764eyldj4ql6irohos8q91k56` FOREIGN KEY (`member_id`) REFERENCES `TB_MBR_MEMBER` (`MEMBER_ID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='외부 인증 회원 연결';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

