package sunghs.java.utils.reconciliation.datasource;

/**
 * 한 번 순회하는 입력 커서이며, 비교 엔진이 열려 있는 커서를 닫습니다.<br>
 * A forward-only input cursor that the comparison engine closes after opening it.
 *
 * @param <T> 입력 행 타입<br>
 *     input row type
 */
public interface ReconcileCursor<T> extends AutoCloseable {

    /**
     * 읽을 행이 남아 있는지 확인합니다.<br>
     * Checks whether a row remains to be read.
     *
     * @return 다음 행이 있으면 true<br>
     *     true if another row is available
     * @throws Exception 입력을 읽을 수 없는 경우<br>
     *     if the input cannot be read
     */
    boolean hasNext() throws Exception;

    /**
     * 다음 행을 읽습니다. null 행은 엔진에서 유효하지 않은 키로 처리합니다.<br>
     * Reads the next row. The engine handles null rows as invalid keys.
     *
     * @return 다음 행<br>
     *     next row
     * @throws Exception 입력을 읽을 수 없거나 남은 행이 없는 경우<br>
     *     if the input cannot be read or no rows remain
     */
    T next() throws Exception;

    /**
     * 커서가 소유한 리소스를 닫습니다.<br>
     * Closes the resources owned by this cursor.
     *
     * @throws Exception 리소스 종료에 실패한 경우<br>
     *     if a resource cannot be closed
     */
    @Override
    default void close() throws Exception {
    }
}
