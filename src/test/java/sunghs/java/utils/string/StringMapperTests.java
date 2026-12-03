package sunghs.java.utils.string;

import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 두 자리표시자 처리 방식 모두 치환값을 그대로 삽입하는지 확인합니다.<br>
 * Verifies literal substitution using both placeholder matchers.
 */
class StringMapperTests {

    /**
     * 치환값은 그대로 삽입하고 매핑이 없는 키는 빈 문자열로 치환합니다.<br>
     * Values remain literal and unresolved keys are replaced with empty strings.
     */
    @Test
    void substitutesEachOriginalPlaceholderOnce() {
        var values = Map.of("value", "${other}$1\\", "other", "done");
        String input = "${value}|${unknown}|${value}|${other}|${incomplete";
        String expected = "${other}$1\\||${other}$1\\|done|${incomplete";
        assertEquals(expected, StringMapper.doReplace(input, values));
        assertEquals(expected, StringMapper.doReplaceWithRegEx(input, values));
    }

    /**
     * 정규식 방식은 문서에 명시된 키 패턴과 일치하는 자리표시자만 처리합니다.<br>
     * The regex variant matches only the documented key pattern.
     */
    @Test
    void distinguishesNonAlphanumericKeys() {
        var values = Map.of("item-id", "7");
        assertEquals("id=7", StringMapper.doReplace("id=${item-id}", values));
        assertEquals("id=${item-id}", StringMapper.doReplaceWithRegEx("id=${item-id}", values));
    }
}
