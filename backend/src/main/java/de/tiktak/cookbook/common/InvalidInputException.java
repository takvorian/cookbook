package de.tiktak.cookbook.common;

import org.springframework.http.HttpStatus;

public class InvalidInputException extends CookbookException {

    public InvalidInputException(String messageKey, Object... messageArguments) {
        super(messageKey, messageArguments);
    }

    @Override
    public HttpStatus status() {
        return HttpStatus.BAD_REQUEST;
    }
}
