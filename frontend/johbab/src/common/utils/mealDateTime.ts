export type MealTimes = { startDate: string; startTime: string; endDate: string; endTime: string };

// 날짜의 자동 보정을 허용하지 않고 기기의 현지 시각으로 해석합니다.
export function parseLocalDateTime(date: string, time: string): number | null {
  const dateParts = /^(\d{4})-(\d{2})-(\d{2})$/.exec(date);
  const timeParts = /^(\d{2}):(\d{2})$/.exec(time);
  if (!dateParts || !timeParts) return null;
  const year = Number(dateParts[1]), month = Number(dateParts[2]), day = Number(dateParts[3]);
  const hour = Number(timeParts[1]), minute = Number(timeParts[2]);
  const parsed = new Date(year, month - 1, day, hour, minute);
  if (parsed.getFullYear() !== year || parsed.getMonth() !== month - 1 || parsed.getDate() !== day || parsed.getHours() !== hour || parsed.getMinutes() !== minute) return null;
  return parsed.getTime();
}

export function suggestEndTime(date: string, time: string): Pick<MealTimes, 'endDate' | 'endTime'> | null {
  const timestamp = parseLocalDateTime(date, time);
  if (timestamp === null) return null;
  const end = new Date(timestamp + 60 * 60 * 1000);
  const pad = (value: number) => String(value).padStart(2, '0');
  return { endDate: `${end.getFullYear()}-${pad(end.getMonth() + 1)}-${pad(end.getDate())}`, endTime: `${pad(end.getHours())}:${pad(end.getMinutes())}` };
}

export function isFutureMealPeriod(fields: MealTimes, now = Date.now()): boolean {
  const start = parseLocalDateTime(fields.startDate, fields.startTime);
  const end = parseLocalDateTime(fields.endDate, fields.endTime);
  return start !== null && end !== null && start > now && end > start;
}

// 끝나는 시각과 다음 시작 시각이 같으면 겹치지 않습니다.
export function mealPeriodsOverlap(aStart: number, aEnd: number, bStart: number, bEnd: number): boolean {
  if (![aStart, aEnd, bStart, bEnd].every(Number.isFinite) || aEnd <= aStart || bEnd <= bStart) throw new RangeError('올바른 시간 구간이 필요합니다.');
  return aStart < bEnd && bStart < aEnd;
}
