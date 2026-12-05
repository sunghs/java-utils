package sunghs.java.utils.exception;

import java.io.Serial;
import sunghs.java.utils.reconciliation.result.ReconcileResult;

/**
 * 정합성 검증이 중단된 원인과 가능한 부분 결과를 전달합니다.<br>
 * Reports an interrupted reconciliation run and its partial result when available.
 */
public final class ReconciliationExecutionException extends JavaUtilsException {
    @Serial
    private static final long serialVersionUID = 1L;

    private final transient ReconcileResult partialResult;

    public ReconciliationExecutionException(String code, Throwable cause) {
        this(code, cause, null);
    }

    public ReconciliationExecutionException(String code, Throwable cause, ReconcileResult partialResult) {
        super(code, cause);
        this.partialResult = partialResult;
    }

    public ReconcileResult getPartialResult() {
        return partialResult;
    }
}
