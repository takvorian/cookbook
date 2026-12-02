package de.tiktak.cookbook.pantry;

import org.springframework.http.HttpStatus;

import de.tiktak.cookbook.common.CookbookException;

/** Grocy could not be reached or rejected a request. */
public class PantryUnavailableException extends CookbookException {

    PantryUnavailableException(Throwable cause) {
        super("error.pantry.unavailable");
        initCause(cause);
    }

    @Override
    public HttpStatus status() {
        return HttpStatus.SERVICE_UNAVAILABLE;
    }
}
