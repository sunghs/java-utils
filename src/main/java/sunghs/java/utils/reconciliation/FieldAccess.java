package sunghs.java.utils.reconciliation;

import java.lang.reflect.Array;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.RandomAccess;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * 공개 프로퍼티와 문자열 키로 접근 가능한 값을 읽습니다.<br>
 * Reads public properties and values addressed by string keys.
 */
final class FieldAccess {

    static final Object MISSING = new Object();

    private static final String NAME = "[\\p{L}_$][\\p{L}\\p{M}\\p{N}_$]*";
    private static final String INDEX = "\\[(0|[1-9][0-9]*)\\]";
    private static final Pattern PATH = Pattern.compile(NAME + "(?:(?:\\." + NAME + ")|" + INDEX + ")*");
    private static final Pattern TOKEN = Pattern.compile("(" + NAME + ")|" + INDEX);
    private static final Pattern PROPERTY = Pattern.compile(NAME);

    private static final ClassValue<Map<String, Accessor>> ACCESSORS = new ClassValue<>() {
        @Override
        protected Map<String, Accessor> computeValue(Class<?> type) {
            return accessors(type);
        }
    };

    private FieldAccess() {
    }

    static void validatePath(String path) {
        if (path == null || path.length() > 1024 || !PATH.matcher(path).matches()) {
            throw new IllegalArgumentException("Invalid reconciliation field path");
        }
        tokens(path);
    }

    static Object readPath(Object input, String path) {
        Object value = input;
        for (Object token : tokens(path)) {
            if (value == null || value == MISSING) {
                return MISSING;
            }
            value = token instanceof String name ? readProperty(value, name) : readIndex(value, (int) token);
        }
        return value;
    }

    static Object readProperty(Object input, String name) {
        if (input instanceof Map<?, ?> map) {
            return map.containsKey(name) ? map.get(name) : MISSING;
        }
        if (input == null || isScalar(input) || isSequence(input)) {
            return MISSING;
        }

        Accessor getter = ACCESSORS.get(input.getClass()).get(name);
        if (getter == null) {
            return MISSING;
        }
        try {
            return getter.read(input);
        } catch (InvocationTargetException exception) {
            if (exception.getCause() instanceof Error error) {
                throw error;
            }
            throw new IllegalArgumentException("Reconciliation getter failed", exception.getCause());
        } catch (ReflectiveOperationException exception) {
            throw new IllegalArgumentException("Reconciliation property is not accessible", exception);
        }
    }

    static Set<String> names(Object input) {
        var names = new TreeSet<String>();
        if (input instanceof Map<?, ?> map) {
            for (Object key : map.keySet()) {
                if (!(key instanceof String name)) {
                    throw new IllegalArgumentException("Structural comparison requires string Map keys");
                }
                names.add(name);
            }
        } else {
            names.addAll(ACCESSORS.get(input.getClass()).keySet());
        }
        return names;
    }

    static boolean isScalar(Object value) {
        Class<?> type = value.getClass();
        return value instanceof Enum<?> || type.getPackageName().startsWith("java.")
            || type.getPackageName().startsWith("javax.");
    }

    static boolean isSequence(Object value) {
        return value instanceof Collection<?> || value != null && value.getClass().isArray();
    }

    static List<?> sequence(Object value) {
        if (value instanceof List<?> list && list instanceof RandomAccess) {
            return list;
        }
        if (value instanceof Collection<?> collection) {
            return new ArrayList<>(collection);
        }

        int size = Array.getLength(value);
        var elements = new ArrayList<>(size);
        for (int index = 0; index < size; index++) {
            elements.add(Array.get(value, index));
        }
        return elements;
    }

    static String childPath(String parent, String name) {
        if (PROPERTY.matcher(name).matches()) {
            return parent.isEmpty() ? name : parent + "." + name;
        }
        return parent + "[\"" + name.replace("\\", "\\\\").replace("\"", "\\\"") + "\"]";
    }

    private static List<Object> tokens(String path) {
        var tokens = new ArrayList<>();
        var matcher = TOKEN.matcher(path);
        while (matcher.find()) {
            if (matcher.group(1) != null) {
                tokens.add(matcher.group(1));
            } else {
                tokens.add(Integer.parseInt(matcher.group(2)));
            }
        }
        return tokens;
    }

    private static Object readIndex(Object input, int index) {
        if (input instanceof List<?> list && index < list.size()) {
            return list.get(index);
        }
        if (input.getClass().isArray() && index < Array.getLength(input)) {
            return Array.get(input, index);
        }
        return MISSING;
    }

    private static Map<String, Accessor> accessors(Class<?> type) {
        var result = new TreeMap<String, Accessor>();
        for (Method method : java.util.Arrays.stream(type.getMethods())
                .sorted(Comparator.comparing(Method::toGenericString))
                .toList()) {
            if (Modifier.isStatic(method.getModifiers()) || method.getDeclaringClass() == Object.class
                || method.isBridge() || method.isSynthetic() || method.getParameterCount() != 0
                || method.getReturnType() == void.class) {
                continue;
            }

            String name = method.getName();
            if (name.startsWith("get") && name.length() > 3) {
                result.putIfAbsent(decapitalize(name.substring(3)), method::invoke);
            } else if (name.startsWith("is") && name.length() > 2 && method.getReturnType() == boolean.class) {
                result.put(decapitalize(name.substring(2)), method::invoke);
            }
        }

        if (type.isRecord()) {
            for (var component : type.getRecordComponents()) {
                result.put(component.getName(), component.getAccessor()::invoke);
            }
        }
        for (var field : type.getFields()) {
            if (!Modifier.isStatic(field.getModifiers()) && !field.isSynthetic()) {
                try {
                    result.putIfAbsent(field.getName(), type.getField(field.getName())::get);
                } catch (NoSuchFieldException exception) {
                    throw new IllegalStateException(exception);
                }
            }
        }
        return Map.copyOf(result);
    }

    private static String decapitalize(String name) {
        if (name.length() > 1 && Character.isUpperCase(name.charAt(0)) && Character.isUpperCase(name.charAt(1))) {
            return name;
        }
        return Character.toLowerCase(name.charAt(0)) + name.substring(1);
    }

    @FunctionalInterface
    private interface Accessor {
        Object read(Object input) throws ReflectiveOperationException;
    }
}
