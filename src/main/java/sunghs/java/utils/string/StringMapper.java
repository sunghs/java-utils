package sunghs.java.utils.string;

import sunghs.java.utils.exception.JavaUtilsException;

import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 자리표시자를 한 번씩 치환하며, 치환값은 입력된 문자 그대로 삽입합니다.<br>
 * Substitutes placeholders once, treating replacement values as literal text.
 */
public class StringMapper {

    public static final String MAPPING_PREFIX = "${";
    public static final String MAPPING_SUFFIX = "}";
    public static final String EMPTY_STRING = "";
    public static final String MAPPING_PATTERN = "(\\$\\{)([a-zA-Z0-9]*)(})";

    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([^{}]*)}");
    private static final Pattern ALPHANUMERIC_PLACEHOLDER = Pattern.compile(MAPPING_PATTERN);

    /**
     * 중괄호를 제외한 모든 문자를 키에 사용할 수 있습니다.<br>
     * Supports keys containing any character except curly braces.
     */
    public static String doReplace(final String str, final Map<String, String> map) {
        return replace(PLACEHOLDER.matcher(JavaUtilsException.requireNonNull(str, "str")), map, 1);
    }

    /**
     * 공개된 영문·숫자 패턴과 일치하는 키를 지원합니다.<br>
     * Supports keys matching the public alphanumeric pattern.
     */
    public static String doReplaceWithRegEx(final String str, final Map<String, String> map) {
        return replace(ALPHANUMERIC_PLACEHOLDER.matcher(JavaUtilsException.requireNonNull(str, "str")), map, 2);
    }

    private static String replace(Matcher matcher, Map<String, String> map, int keyGroup) {
        JavaUtilsException.requireNonNull(map, "map");

        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            String value = Objects.toString(map.get(matcher.group(keyGroup)), EMPTY_STRING);
            matcher.appendReplacement(result, Matcher.quoteReplacement(value));
        }

        return matcher.appendTail(result)
            .toString();
    }
}
