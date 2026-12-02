package de.tiktak.cookbook.pantry;

import org.springframework.http.HttpStatus;

import de.tiktak.cookbook.common.CookbookException;

/** The recipe was booked as cooked a short while ago; booking it again needs confirmation. */
public class RecentlyCookedException extends CookbookException {

    RecentlyCookedException(long minutesAgo) {
        super("error.pantry.recentlyCooked", minutesAgo);
    }

    @Override
    public HttpStatus status() {
        return HttpStatus.CONFLICT;
    }
}
