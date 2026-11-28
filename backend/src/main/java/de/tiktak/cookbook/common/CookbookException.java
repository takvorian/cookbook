package de.tiktak.cookbook.common;

import org.springframework.http.HttpStatus;

/**
 * Base class for expected business errors. The message is a key of the
 * {@code messages*.properties} bundles so that clients get a localised text.
 */
public abstract class CookbookException extends RuntimeException {

    private final transient Object[] messageArguments;

    protected CookbookException(String messageKey, Object... messageArguments) {
        super(messageKey);
        this.messageArguments = messageArguments.clone();
    }

    public String messageKey() {
        return getMessage();
    }

    public Object[] messageArguments() {
        return messageArguments.clone();
    }

    public abstract HttpStatus status();
}
