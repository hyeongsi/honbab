-- 확정된 실패 알림 요청을 후속 취소 상태와 함께 보존한다. 이메일 주소와 사용자 상세는 보관하지 않는다.
CREATE TABLE `TB_SAF_RECOVERY_ALERT` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '운영 알림 식별자',
  `restriction_id` BIGINT NOT NULL COMMENT '이용 제한 식별자',
  `kind` VARCHAR(30) NOT NULL COMMENT '운영 알림 종류',
  `delivery_status` VARCHAR(30) NOT NULL COMMENT '전달 상태',
  `created_at` DATETIME(6) NOT NULL COMMENT '알림 생성 일시',
  PRIMARY KEY (`id`),
  KEY `ix_saf_recovery_alert_restriction` (`restriction_id`,`id`),
  CONSTRAINT `fk_saf_recovery_alert_restriction` FOREIGN KEY (`restriction_id`) REFERENCES `TB_SAF_RESTRICTION` (`id`)
) COMMENT='이용 제한 후속 처리 실패 운영 알림';
