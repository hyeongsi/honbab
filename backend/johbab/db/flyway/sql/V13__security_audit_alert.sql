CREATE TABLE TB_SEC_AUDIT_ALERT (
 alert_key VARCHAR(32) NOT NULL COMMENT '알림 종류',
 status VARCHAR(16) NOT NULL COMMENT '전송 상태',
 claim_token VARCHAR(36) NULL COMMENT '전송 시도 식별자',
 claimed_at DATETIME(6) NULL COMMENT '전송 시작 시각 UTC',
 next_attempt_at DATETIME(6) NULL COMMENT '다음 시도 시각 UTC',
 updated_at DATETIME(6) NOT NULL COMMENT '상태 갱신 시각 UTC',
 PRIMARY KEY(alert_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='보안 감사 전달 장애 알림 상태';
INSERT INTO TB_SEC_AUDIT_ALERT(alert_key,status,updated_at) VALUES ('DELIVERY','IDLE',UTC_TIMESTAMP(6));
