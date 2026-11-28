package de.tiktak.cookbook.common.web;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

import de.tiktak.cookbook.common.CookbookException;

/**
 * Shows business errors of the web interface as a localised error page. REST
 * controllers are handled first by {@code ApiExceptionHandler}.
 */
@ControllerAdvice(annotations = Controller.class)
@Order(Ordered.LOWEST_PRECEDENCE)
class WebExceptionHandler {

    @ExceptionHandler(CookbookException.class)
    String handle(CookbookException exception, Model model, HttpServletResponse response) {
        response.setStatus(exception.status().value());
        model.addAttribute("messageKey", exception.messageKey());
        model.addAttribute("messageArguments", exception.messageArguments());
        model.addAttribute("status", exception.status().value());
        return "error/business";
    }
}
