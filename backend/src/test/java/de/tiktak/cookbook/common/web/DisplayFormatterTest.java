package de.tiktak.cookbook.common.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

class DisplayFormatterTest {

    private final DisplayFormatter format = new DisplayFormatter(ZoneId.of("Europe/Berlin"));

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void showsKitchenFractions() {
        assertThat(format.quantity(new BigDecimal("0.5"))).isEqualTo("½");
        assertThat(format.quantity(new BigDecimal("1.5"))).isEqualTo("1½");
        assertThat(format.quantity(new BigDecimal("0.333"))).isEqualTo("⅓");
        assertThat(format.quantity(null)).isEmpty();
    }

    @Test
    void usesTheDecimalSeparatorOfTheLocale() {
        LocaleContextHolder.setLocale(Locale.GERMAN);
        assertThat(format.quantity(new BigDecimal("0.2"))).isEqualTo("0,2");
        assertThat(format.formatForInput(new BigDecimal("1.5"))).isEqualTo("1,5");
        assertThat(format.quantity(new BigDecimal("2500"))).isEqualTo("2500");

        LocaleContextHolder.setLocale(Locale.ENGLISH);
        assertThat(format.quantity(new BigDecimal("0.2"))).isEqualTo("0.2");
    }

    @Test
    void formatsInstantsInTheConfiguredZone() {
        LocaleContextHolder.setLocale(Locale.GERMAN);

        assertThat(format.dateTime(Instant.parse("2026-11-28T17:30:00Z"))).contains("28.11.2026").contains("18:30");
    }
}
