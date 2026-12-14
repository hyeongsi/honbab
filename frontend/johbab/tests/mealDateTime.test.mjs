import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { isFutureMealPeriod, mealPeriodsOverlap, parseLocalDateTime, suggestEndTime } from '../src/common/utils/mealDateTime.ts';

describe('식사 시간 입력', () => {
  it('존재하지 않는 날짜, 시간과 형식 오류를 거부한다', () => {
    assert.equal(parseLocalDateTime('2027-02-30', '12:00'), null);
    assert.equal(parseLocalDateTime('2027-01-01', '25:00'), null);
    assert.equal(parseLocalDateTime('2027-1-1', '12:00'), null);
  });
  it('시작 후 한 시간의 종료일이 다음 날이면 날짜도 변경한다', () => {
    assert.deepEqual(suggestEndTime('2027-01-01', '23:30'), { endDate: '2027-01-02', endTime: '00:30' });
  });
  it('미래의 시작과 그보다 늦은 종료만 허용한다', () => {
    const start = parseLocalDateTime('2027-01-01', '12:00');
    assert.notEqual(start, null);
    const valid = { startDate: '2027-01-01', startTime: '12:00', endDate: '2027-01-01', endTime: '13:00' };
    assert.equal(isFutureMealPeriod(valid, start - 1), true);
    assert.equal(isFutureMealPeriod(valid, start), false);
    assert.equal(isFutureMealPeriod({ ...valid, endTime: '12:00' }, start - 1), false);
  });
});


describe('확정 약속 시간 겹침', () => {
  it('끝과 시작이 같은 약속은 겹치지 않는다', () => {
    assert.equal(mealPeriodsOverlap(0, 60, 60, 120), false);
  });
  it('일부가 겹치거나 완전히 포함되면 충돌한다', () => {
    assert.equal(mealPeriodsOverlap(0, 60, 59, 120), true);
    assert.equal(mealPeriodsOverlap(0, 120, 30, 60), true);
  });
  it('길이가 없거나 역순인 구간은 거부한다', () => {
    assert.throws(() => mealPeriodsOverlap(0, 0, 1, 2), RangeError);
    assert.throws(() => mealPeriodsOverlap(0, 1, 2, 1), RangeError);
  });
});
