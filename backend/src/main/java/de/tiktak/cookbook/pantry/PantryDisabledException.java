package de.tiktak.cookbook.pantry;

import org.springframework.http.HttpStatus;

import de.tiktak.cookbook.common.CookbookException;

/** A pantry feature is used although no Grocy connection is configured. */
public class PantryDisabledException extends CookbookException {

    PantryDisabledException() {
        super("error.pantry.disabled");
    }

    @Override
    public HttpStatus status() {
        return HttpStatus.NOT_FOUND;
    }
}
