package sunghs.java.utils.validation;

import sunghs.java.utils.exception.JavaUtilsException;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * 지정한 키를 기준으로 리스트의 중복을 제거합니다.<br>
 * Deduplicates a list by a selected key.
 */
public class DeduplicationUtils {

    /**
     * 키마다 처음 나온 항목을 입력 순서대로 유지합니다. null도 유효한 키입니다.<br>
     * Keeps the first element for each key in input order. Null is a valid key.
     */
    public static <T> List<T> deduplication(final List<T> list, Function<? super T, ?> key) {
        JavaUtilsException.requireNonNull(list, "list");
        JavaUtilsException.requireNonNull(key, "key");

        Set<Object> seen = new HashSet<>();
        List<T> distinct = new ArrayList<>();
        for (T item : list) {
            if (seen.add(key.apply(item))) {
                distinct.add(item);
            }
        }

        return distinct;
    }
}
