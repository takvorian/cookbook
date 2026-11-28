package de.tiktak.cookbook.importing;

import org.springframework.http.HttpStatus;

import de.tiktak.cookbook.common.CookbookException;

public class ImportFailedException extends CookbookException {

    public ImportFailedException(String messageKey, Object... messageArguments) {
        super(messageKey, messageArguments);
    }

    @Override
    public HttpStatus status() {
        return HttpStatus.UNPROCESSABLE_CONTENT;
    }
}
