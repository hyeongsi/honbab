package sihyeong.johbab.web;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Set;

/** 공개하는 SPA 주소는 명시적으로 관리한다. API와 웹소켓은 기존 보안 체인을 거친다. */
public final class WebRoutes {
    private static final Set<String> PAGES = Set.of(
        "/", "/index.html", "/application-changes", "/application-detail",
        "/appointment-conflicts", "/appointment-detail", "/change-response", "/change-terms",
        "/chat", "/component-review", "/design-system", "/explore-region", "/matching",
        "/meeting-place", "/member-profile", "/my", "/offer-change-inbox", "/offers",
        "/profile-edit", "/proposal-write", "/recruitment", "/recruitment-actions",
        "/recruitment-manage", "/recruitment-write", "/region-management", "/report",
        "/report-target", "/screen-review", "/state-review"
    );
    private WebRoutes() { }

    public static boolean isPage(String path) {
        return PAGES.contains(path) || path.matches("^/(meal|conversation)/[^/.]+/?$");
    }

    public static boolean isPublicRequest(HttpServletRequest request) {
        if (!"GET".equals(request.getMethod()) && !"HEAD".equals(request.getMethod())) return false;
        String path = request.getServletPath();
        if (path.contains("..") || path.contains("\\")) return false;
        return isPage(path) || path.equals("/favicon.ico") || path.equals("/deployment-build.json")
            || path.startsWith("/_expo/") || path.startsWith("/assets/");
    }
}
