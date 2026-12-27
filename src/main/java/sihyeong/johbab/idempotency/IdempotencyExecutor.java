package sihyeong.johbab.idempotency;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.function.Function;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.common.response.code.CommonErrorCode;
import sihyeong.johbab.recruitment.infrastructure.RecruitmentMemberRepository;
import sihyeong.johbab.safety.RecruitmentAccessPolicy;
@Service
public class IdempotencyExecutor {
    private final IdempotencyRepository records;
    private final RecruitmentMemberRepository members;
    private final RecruitmentAccessPolicy access;
    public IdempotencyExecutor(IdempotencyRepository records,RecruitmentMemberRepository members,RecruitmentAccessPolicy access){this.records=records;this.members=members;this.access=access;}
    @Transactional(propagation=Propagation.MANDATORY)
    public <T> T execute(long actor,String operation,String key,String request,Supplier<T> action,Function<T,String> encode,Function<String,T> decode) {
        if(key==null || key.isBlank() || key.length()>128) throw new BizException(CommonErrorCode.BAD_REQUEST);
        members.findLocked(actor).orElseThrow(()->new BizException(CommonErrorCode.UNAUTHORIZED));
        access.requireActive(actor);
        var keyHash=hash(key);var requestHash=hash(request);
        var existing=records.findByMemberIdAndOperationAndKeyHash(actor,operation,keyHash);
        if(existing.isPresent()) {
            if(!existing.get().getRequestHash().equals(requestHash)) throw new BizException(CommonErrorCode.IDEMPOTENCY_KEY_REUSED);
            if(existing.get().getResultValue()==null) throw new BizException(CommonErrorCode.IDEMPOTENCY_RESULT_REDACTED);
            return decode.apply(existing.get().getResultValue());
        }
        T result=action.get();
        records.save(new IdempotencyRecord(actor,operation,keyHash,requestHash,encode.apply(result)));
        return result;
    }
    /** Absence is not proof of non-execution: another transaction may be in progress. */
    @Transactional(propagation=Propagation.MANDATORY)
    public java.util.Optional<String> lookup(long actor,String operation,String key,String request) {
        if(key==null || key.isBlank() || key.length()>128) throw new BizException(CommonErrorCode.BAD_REQUEST);
        var record=records.findByMemberIdAndOperationAndKeyHash(actor,operation,hash(key));
        if(record.isPresent() && !record.get().getRequestHash().equals(hash(request))) throw new BizException(CommonErrorCode.IDEMPOTENCY_KEY_REUSED);
        return record.map(IdempotencyRecord::getResultValue);
    }
    public static String fingerprint(Object... fields) {
        var out=new StringBuilder();
        for(Object field:fields) { if(field==null) out.append("-1:"); else {var value=field.toString();out.append(value.length()).append(':').append(value);} }
        return out.toString();
    }
    private static String hash(String input) {
        try {return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8)));}
        catch(NoSuchAlgorithmException ex){throw new IllegalStateException(ex);}
    }
}
