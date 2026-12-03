package com.medicare.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Turns business-rule errors into a friendly toast message on the previous page. */
@ControllerAdvice(basePackages = "com.medicare.controller")
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public String handleBusiness(BusinessException ex, HttpServletRequest request, RedirectAttributes ra) {
        ra.addFlashAttribute("error", ex.getMessage());
        String referer = request.getHeader("Referer");
        if (referer != null && referer.contains(request.getServerName())) {
            return "redirect:" + referer;
        }
        return "redirect:/dashboard";
    }
}
