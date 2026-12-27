-- 과거 생성 시각은 알 수 없으므로 NULL로 유지하고 자동 정리하지 않는다.
-- 키/요청 해시는 남겨 동일 요청의 재실행을 방지한다.
ALTER TABLE `TB_API_IDEMPOTENCY`
  MODIFY COLUMN `result_value` varchar(512) NULL COMMENT '처리 결과; NULL은 결과 정리됨',
  ADD COLUMN `created_at` datetime(6) NULL COMMENT '결과 생성 시각 UTC; 기존 기록은 미상';
