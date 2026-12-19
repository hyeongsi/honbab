CREATE INDEX ix_idem_redaction_candidates ON TB_API_IDEMPOTENCY(created_at,id);
CREATE TABLE TB_API_IDEMPOTENCY_AUDIT (
 id BIGINT NOT NULL AUTO_INCREMENT COMMENT '감사 식별자',
 run_id VARCHAR(36) NOT NULL COMMENT '배치 실행 식별자',
 operator_id BIGINT NOT NULL COMMENT '실행 운영자 회원 식별자',
 event_type VARCHAR(24) NOT NULL COMMENT '감사 이벤트',
 record_id BIGINT NULL COMMENT '정리 대상 기록 식별자',
 cutoff_at DATETIME(6) NOT NULL COMMENT '적용 기준 UTC',
 created_at DATETIME(6) NOT NULL COMMENT '감사 발생 시각 UTC',
 item_count INT NULL COMMENT '처리 건수',
 PRIMARY KEY(id), KEY ix_idem_audit_run(run_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='멱등 결과 정리 감사';
