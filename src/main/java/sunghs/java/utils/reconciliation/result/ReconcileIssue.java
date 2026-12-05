package sunghs.java.utils.reconciliation.result;

/**
 * 기계 판독용 오류 코드와 선택적인 원본 예외를 제공합니다.<br>
 * Exposes a machine-readable issue code and an optional cause.
 *
 * @param code 오류 코드<br>Issue code
 * @param cause 원본 예외 또는 {@code null}<br>Underlying cause or {@code null}
 */
public record ReconcileIssue(String code, Throwable cause) {

    @Override
    public String toString() {
        return "ReconcileIssue[code=" + code + "]";
    }
}
