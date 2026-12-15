package com.campuseats.controller;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
public class CustomErrorController implements ErrorController {

    @RequestMapping("/error")
    public String handleError(HttpServletRequest request, Model model) {
        Object statusObj = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        int status = statusObj != null ? Integer.parseInt(statusObj.toString()) : 500;
        model.addAttribute("status", status);
        model.addAttribute("path", request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI));
        if (status == 403) {
            model.addAttribute("error", "Access Denied");
            model.addAttribute("message", "You do not have permission to access this resource.");
            return "error/403";
        }
        if (status == 404) {
            model.addAttribute("error", "Page Not Found");
            model.addAttribute("message", "The page you requested could not be found.");
            return "error/404";
        }
        model.addAttribute("error", "Unexpected Error");
        model.addAttribute("message", "Something went wrong while processing your request.");
        return "error/500";
    }

    @GetMapping("/error/403")
    public String error403(Model model) {
        model.addAttribute("status", 403);
        model.addAttribute("error", "Access Denied");
        model.addAttribute("message", "You do not have permission to view this page.");
        return "error/403";
    }

    @GetMapping("/error/404")
    public String error404(Model model) {
        model.addAttribute("status", 404);
        model.addAttribute("error", "Not Found");
        model.addAttribute("message", "The requested resource was not found.");
        return "error/404";
    }

    @GetMapping("/error/500")
    public String error500(Model model) {
        model.addAttribute("status", 500);
        model.addAttribute("error", "Server Error");
        model.addAttribute("message", "An unexpected server error occurred.");
        return "error/500";
    }
}
