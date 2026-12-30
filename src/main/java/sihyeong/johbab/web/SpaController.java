package sihyeong.johbab.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class SpaController {
    @GetMapping({"/application-changes", "/application-detail", "/appointment-conflicts", "/appointment-detail",
        "/change-response", "/change-terms", "/chat", "/component-review", "/design-system",
        "/explore-region", "/matching", "/meeting-place", "/member-profile", "/my",
        "/offer-change-inbox", "/offers", "/profile-edit", "/proposal-write", "/recruitment",
        "/recruitment-actions", "/recruitment-manage", "/recruitment-write", "/region-management",
        "/report", "/report-target", "/screen-review", "/state-review", "/meal/{id}", "/conversation/{id}"})
    public String page(HttpServletRequest request) {
        return "forward:/index.html";
    }
}
