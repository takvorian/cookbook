package de.tiktak.cookbook.common;

import org.springframework.http.HttpStatus;

public class NotFoundException extends CookbookException {

    public NotFoundException(String messageKey, Object... messageArguments) {
        super(messageKey, messageArguments);
    }

    @Override
    public HttpStatus status() {
        return HttpStatus.NOT_FOUND;
    }
}
