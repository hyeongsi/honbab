package sihyeong.johbab.common.domain;

import lombok.Getter;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.common.response.code.CommonErrorCode;

import java.time.LocalDateTime;
import java.util.Objects;

@Getter
public class TimeRange {

    private final LocalDateTime startTime;
    private final LocalDateTime endTime;

    public TimeRange(LocalDateTime startTime, LocalDateTime endTime) {
        this.startTime = Objects.requireNonNull(startTime, "날짜 및 시간 값이 존재하지 않습니다.");
        this.endTime = Objects.requireNonNull(endTime, "날짜 및 시간 값이 존재하지 않습니다.");

        if (!endTime.isAfter(startTime)) {
            throw new IllegalArgumentException("종료 시각은 시작 시각보다 뒤여야 합니다.");
        }
    }

    public boolean overlaps(TimeRange other) {
        return this.startTime.isBefore(other.endTime) && other.startTime.isBefore(this.endTime);
    }

}
