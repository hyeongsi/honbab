-- 기존 VERIFIED 상태와 확인 시각은 그대로 유지한다. 근거가 없는 과거 건은 별도로 조회한다.
ALTER TABLE TB_SEC_AUDIT_DELIVERY
 ADD COLUMN receipt_reference VARCHAR(2048) NULL COMMENT '외부 저장 버전 참조',
 ADD COLUMN receipt_retention_at DATETIME(6) NULL COMMENT '외부 보존 만료 시각 UTC';
