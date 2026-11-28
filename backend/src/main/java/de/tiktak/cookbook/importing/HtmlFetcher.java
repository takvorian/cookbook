package de.tiktak.cookbook.importing;

/** Loads the HTML of a web page. Separated from the importer so tests need no network. */
public interface HtmlFetcher {

    String fetch(String url);
}
