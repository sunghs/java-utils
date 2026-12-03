package sunghs.java.utils.exception;

import java.io.Serial;
import java.text.MessageFormat;
import java.util.Locale;
import java.util.ResourceBundle;

/**
 * 고정 오류 코드와 리소스에서 읽은 메시지를 제공하는 라이브러리 예외의 상위 타입입니다.<br>
 * Base type for library exceptions with a stable code and a resource-backed message.
 */
public abstract class JavaUtilsException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final ResourceBundle MESSAGES =
        ResourceBundle.getBundle("sunghs.java.utils.exception.messages", Locale.ROOT);

    private final String code;

    protected JavaUtilsException(String code, Throwable cause, Object... arguments) {
        super(message(code, arguments), cause);
        this.code = code;
    }

    public final String getCode() {
        return code;
    }

    public static String message(String code, Object... arguments) {
        return new MessageFormat(MESSAGES.getString(code), Locale.ROOT).format(arguments);
    }

    public static <T> T requireNonNull(T value, String parameter) {
        if (value == null) {
            throw new MissingArgumentException(parameter);
        }
        return value;
    }
}
