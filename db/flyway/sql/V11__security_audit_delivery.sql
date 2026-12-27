CREATE TABLE TB_SEC_AUDIT_DELIVERY (
 id BIGINT NOT NULL AUTO_INCREMENT COMMENT '전달 식별자',
 event_id VARCHAR(36) NOT NULL COMMENT '외부 멱등 이벤트 식별자',
 source_audit_id BIGINT NULL COMMENT '원본 감사 식별자',
 category VARCHAR(32) NOT NULL COMMENT '이벤트 분류',
 payload VARCHAR(1500) NOT NULL COMMENT '최소 감사 이벤트',
 created_at DATETIME(6) NOT NULL COMMENT '생성 시각 UTC',
 status VARCHAR(16) NOT NULL COMMENT '전달 상태',
 claim_token VARCHAR(36) NULL COMMENT '전송 시도 식별자',
 claimed_at DATETIME(6) NULL COMMENT '전송 시작 시각',
 next_attempt_at DATETIME(6) NULL COMMENT '다음 검사 시각',
 verified_at DATETIME(6) NULL COMMENT '외부 불변 저장 확인 시각',
 PRIMARY KEY(id), UNIQUE KEY uk_sec_audit_delivery_event(event_id), UNIQUE KEY uk_sec_audit_delivery_source(source_audit_id), KEY ix_sec_audit_delivery_due(status,next_attempt_at,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='보안 감사 외부 전달 대기';
CREATE TRIGGER tr_sec_delivery_no_delete BEFORE DELETE ON TB_SEC_AUDIT_DELIVERY FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='security delivery events are append only';
DELIMITER $
CREATE TRIGGER tr_sec_delivery_payload_immutable BEFORE UPDATE ON TB_SEC_AUDIT_DELIVERY FOR EACH ROW
BEGIN
 IF NOT (OLD.event_id <=> NEW.event_id AND OLD.source_audit_id <=> NEW.source_audit_id AND OLD.category <=> NEW.category AND OLD.payload <=> NEW.payload AND OLD.created_at <=> NEW.created_at) THEN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='security delivery payload is immutable';
 END IF;
END$
DELIMITER ;
