-- 수동 적용용 MySQL 8 마이그레이션: 최초 신청 조건 참조 추가
-- 사전 조건: 대상 스키마를 백업하고 TB_RCT_REVISION 및 TB_RCT_APPLICATION이 존재하며
-- INITIAL_REVISION_ID와 아래 제약이 아직 없는지 확인한다. 스키마별 1회만 실행한다.
-- 기존 신청의 최초 조건은 알 수 없으므로 NULL로 보존하며 확인된 근거 없이 채우지 않는다.
ALTER TABLE `TB_RCT_APPLICATION`
    ADD COLUMN `INITIAL_REVISION_ID` BIGINT UNSIGNED NULL
        COMMENT '신청 당시 확인한 최초 모집 조건 이력 식별자',
    ADD CONSTRAINT `fk_rct_application_initial_revision`
        FOREIGN KEY (`INITIAL_REVISION_ID`) REFERENCES `TB_RCT_REVISION` (`REVISION_ID`);
