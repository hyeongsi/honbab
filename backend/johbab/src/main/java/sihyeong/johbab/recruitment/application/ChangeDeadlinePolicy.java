package sihyeong.johbab.recruitment.application;
import java.time.LocalDateTime;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.common.response.code.CommonErrorCode;
public final class ChangeDeadlinePolicy {
    private ChangeDeadlinePolicy(){}
    public static LocalDateTime deadline(LocalDateTime oldStart,LocalDateTime newStart,LocalDateTime newEnd,LocalDateTime requested,LocalDateTime now) {
        if(oldStart==null || newStart==null || newEnd==null || now==null || !newStart.isAfter(now) || !newEnd.isAfter(newStart))
            throw new BizException(CommonErrorCode.BAD_REQUEST);
        var first=oldStart.isBefore(newStart)?oldStart:newStart;
        if(first.isAfter(now)) {
            if(requested!=null && !requested.equals(first)) throw new BizException(CommonErrorCode.BAD_REQUEST);
            return first;
        }
        if(requested==null || !requested.isAfter(now) || requested.isAfter(newStart)) throw new BizException(CommonErrorCode.BAD_REQUEST);
        return requested;
    }
    public static LocalDateTime reminder(LocalDateTime oldStart,LocalDateTime deadline,LocalDateTime now) {
        var earlier=oldStart.isBefore(deadline)?oldStart:deadline;
        var planned=earlier.minusMinutes(10);
        return planned.isAfter(now)?planned:now;
    }
}
