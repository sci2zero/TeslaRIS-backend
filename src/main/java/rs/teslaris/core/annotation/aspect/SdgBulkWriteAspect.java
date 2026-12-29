package rs.teslaris.core.annotation.aspect;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import rs.teslaris.core.sdg.SdgAutoUpdateScope;

@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SdgBulkWriteAspect {

    @Around("@annotation(rs.teslaris.core.annotation.SdgBulkWrite)")
    public Object runInBulkWriteScope(ProceedingJoinPoint joinPoint) throws Throwable {
        return SdgAutoUpdateScope.callChecked(joinPoint::proceed);
    }
}
