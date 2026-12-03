package sunghs.java.utils.validation;

import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 호출자가 지정한 키를 기준으로 입력 순서를 유지하며 중복을 제거하는지 확인합니다.<br>
 * Verifies stable deduplication by a caller-provided key.
 */
class DeduplicationUtilsTest {

    /**
     * null 키를 포함해 키마다 처음 나온 항목을 유지합니다.<br>
     * The first item for each key wins, including a null key.
     */
    @Test
    void preservesFirstValuesAndInputOrder() {
        /**
         * 중복 제거 테스트에 사용하는 키와 값입니다.<br>
         * Holds a key and value for the deduplication test.
         */
        record Item(String key, int value) {}
        var first = new Item("b", 1);
        var unnamed = new Item(null, 2);
        var last = new Item("a", 3);
        var items = List.of(first, unnamed, new Item("b", 4), last, new Item(null, 5));
        assertEquals(List.of(first, unnamed, last), DeduplicationUtils.deduplication(items, Item::key));
    }

    /**
     * 빈 입력은 빈 결과를 반환합니다.<br>
     * An empty input produces an empty result.
     */
    @Test
    void acceptsEmptyInput() {
        assertEquals(List.of(), DeduplicationUtils.deduplication(List.<String>of(), String::length));
    }
}
