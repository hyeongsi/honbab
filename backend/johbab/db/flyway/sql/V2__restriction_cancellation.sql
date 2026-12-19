-- MySQL 8 수동 마이그레이션: 이용 제한의 약속 취소 추적
-- 사전 조건: TB_SAF_RESTRICTION와 effects_pending 열이 있으며 아래 세 열이 없어야 한다.
-- 백업 후 한 번만 적용한다. 과거 미완료 작업은 정보가 부족하므로 자동 재시도하지 않고 검토 상태로 둔다.
ALTER TABLE `TB_SAF_RESTRICTION`
    ADD COLUMN `cancellation_status` VARCHAR(20) NULL COMMENT '약속 취소 처리 상태',
    ADD COLUMN `cancellation_failures` INT NOT NULL DEFAULT 0 COMMENT '약속 취소 실패 횟수',
    ADD COLUMN `cancellation_next_at` DATETIME(6) NULL COMMENT '약속 취소 다음 시도 시각';
UPDATE `TB_SAF_RESTRICTION`
SET `cancellation_status` = 'REVIEW'
WHERE `effects_pending` = TRUE AND `cancellation_status` IS NULL;
